package main

import (
	"bytes"
	"compress/gzip"
	"crypto/rand"
	"crypto/rsa"
	"encoding/base64"
	"encoding/binary"
	"errors"
	"io"
	"math/big"
)

var le = binary.LittleEndian
var malformed = errors.New("invalid message")

type wire []byte

func (w wire) n(k, v uint64) wire { return binary.AppendUvarint(binary.AppendUvarint(w, k*8), v) }
func (w wire) f(k, v uint64) wire { return le.AppendUint64(binary.AppendUvarint(w, k*8+1), v) }
func (w wire) b(k uint64, v []byte) wire {
	return append(binary.AppendUvarint(binary.AppendUvarint(w, k*8+2), uint64(len(v))), v...)
}
func (w wire) s(k uint64, v string) wire { return w.b(k, []byte(v)) }

type fields struct {
	n              map[int]uint64
	b              map[int][]byte
	items, methods [][]byte
}

func parse(p []byte) (fields, error) {
	a := fields{n: map[int]uint64{}, b: map[int][]byte{}}
	for i := 0; len(p) > 0; i++ {
		tag, j := binary.Uvarint(p)
		if tag < 8 || tag > 0xffffffff || j <= 0 || i >= 100000 {
			return a, malformed
		}
		p = p[j:]
		k := int(tag >> 3)
		switch tag & 7 {
		case 0:
			v, j := binary.Uvarint(p)
			if j <= 0 {
				return a, malformed
			}
			a.n[k] = v
			p = p[j:]
		case 1:
			if len(p) < 8 {
				return a, malformed
			}
			a.n[k] = le.Uint64(p)
			p = p[8:]
		case 5:
			if len(p) < 4 {
				return a, malformed
			}
			a.n[k] = uint64(le.Uint32(p))
			p = p[4:]
		case 2:
			v, j := binary.Uvarint(p)
			if j <= 0 || v > uint64(len(p)-j) {
				return a, malformed
			}
			p = p[j:]
			a.b[k] = p[:v]
			if k == 2 {
				a.items = append(a.items, p[:v])
			}
			if k == 4 {
				a.methods = append(a.methods, p[:v])
			}
			p = p[v:]
		default:
			return a, malformed
		}
	}
	return a, nil
}
func frame(t uint32, h, p wire) []byte {
	return append(append(le.AppendUint32(le.AppendUint32(nil, t|0x80000000), uint32(len(h))), h...), p...)
}
func decode(p []byte, multi bool, handle func(uint32, fields, fields) error) error {
	if len(p) < 8 || len(p) > 16<<20 {
		return malformed
	}
	t := le.Uint32(p)
	if t>>31 == 0 {
		return nil
	}
	t &= 0x7fffffff
	l := int(le.Uint32(p[4:]))
	if l > len(p)-8 {
		return malformed
	}
	switch t {
	case 1, 147, 751, 757, 766, 9600:
	default:
		return nil
	}
	h, e := parse(p[8 : 8+l])
	if e != nil {
		return e
	}
	a, e := parse(p[8+l:])
	if e != nil {
		return e
	}
	if t != 1 {
		return handle(t, h, a)
	}
	if multi {
		return malformed
	}
	data := a.b[2]
	if size := a.n[1]; size > 0 {
		if size > 16<<20 {
			return malformed
		}
		z, e := gzip.NewReader(bytes.NewReader(data))
		if e != nil {
			return e
		}
		defer z.Close()
		data, e = io.ReadAll(io.LimitReader(z, int64(size)+1))
		if e != nil || uint64(len(data)) != size {
			return malformed
		}
	}
	for i := 0; len(data) > 0; i++ {
		if len(data) < 4 || i > 4096 {
			return malformed
		}
		n := int(le.Uint32(data))
		data = data[4:]
		if n > len(data) {
			return malformed
		}
		if e = decode(data[:n], true, handle); e != nil {
			return e
		}
		data = data[n:]
	}
	return nil
}
func credentials(user string, password []byte, key fields, keep uint64) (wire, error) {
	defer clear(password)
	if len(key.b[1]) > 1024 || string(key.b[2]) == "" || key.n[3] == 0 {
		return nil, malformed
	}
	mod, ok := new(big.Int).SetString(string(key.b[1]), 16)
	exp, good := new(big.Int).SetString(string(key.b[2]), 16)
	if !ok || !good || mod.Sign() != 1 || mod.BitLen() < 2048 || !exp.IsInt64() || exp.Int64() != 65537 {
		return nil, malformed
	}
	enc, e := rsa.EncryptPKCS1v15(rand.Reader, &rsa.PublicKey{N: mod, E: 65537}, password)
	if e != nil {
		return nil, e
	}
	return wire{}.s(2, user).s(3, base64.StdEncoding.EncodeToString(enc)).n(4, key.n[3]).n(5, keep).n(6, 1).n(7, keep).s(8, "Client").b(9, wire{}.s(1, "ReqaL Windows").n(2, 1).n(3, 16)), nil
}
