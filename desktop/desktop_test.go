package main

import (
	"bytes"
	"compress/gzip"
	"crypto/rand"
	"crypto/rsa"
	"encoding/json"
	"github.com/gorilla/websocket"
	"net/http"
	"net/http/httptest"
	"strings"
	"testing"
	"time"
)

func TestFrames(t *testing.T) {
	p := frame(147, wire{}.f(11, 7), wire{}.n(1, 42).s(2, "Türkçe"))
	raw := append(le.AppendUint32(nil, uint32(len(p))), p...)
	var b bytes.Buffer
	z := gzip.NewWriter(&b)
	z.Write(raw)
	z.Close()
	n := 0
	check := func(id uint32, h, a fields) error {
		n++
		if id != 147 || h.n[11] != 7 || a.n[1] != 42 || string(a.b[2]) != "Türkçe" {
			t.Fatal("wire")
		}
		return nil
	}
	if decode(frame(1, nil, wire{}.n(1, uint64(len(raw))).b(2, b.Bytes())), false, check) != nil || n != 1 {
		t.Fatal("multi")
	}
	for _, v := range [][]byte{nil, p[:7], frame(1, nil, wire{}.n(1, 1<<25)), frame(751, nil, wire{10, 120})} {
		if decode(v, false, check) == nil {
			t.Fatal("accepted invalid frame")
		}
	}
}
func TestSession(t *testing.T) {
	dir = t.TempDir()
	s := session{auth: login{ID: 123, Ticket: "synthetic"}, view: view{Ready: true, Account: "sample", Totals: map[uint64]uint64{}, Favorites: map[uint64]bool{}}, jobs: map[uint64]string{2: library}}
	if s.process(event{p: frame(147, wire{}.f(11, 2), wire{}.b(2, wire{}.n(1, 9).s(2, "A")).b(2, wire{}.n(1, 7).s(2, "B").n(4, 120)))}) != nil || len(s.Games) != 2 || s.Games[0].ID != 7 {
		t.Fatal("list")
	}
	s.action(command{Action: "favorite", ID: 7})
	if !s.Favorites[7] {
		t.Fatal("favorite")
	}
	s.action(command{Action: "play", ID: 8})
	if s.Wanted != 0 {
		t.Fatal("unowned")
	}
	s.Wanted = 7
	s.beat = time.Now().Add(time.Hour)
	s.query = s.beat
	s.syncAt = s.beat
	for _, id := range []uint64{124, 123} {
		s.process(event{p: frame(766, nil, wire{}.b(2, wire{}.f(1, id).n(2, 1).n(3, 7)))})
		s.tick(time.Now())
		if s.Match != (id == 123) {
			t.Fatal("presence")
		}
	}
	s.tick(time.Now().Add(91 * time.Second))
	if s.Match || s.Totals[7] != 1 {
		t.Fatal("stale")
	}
	s.process(event{p: frame(9600, nil, wire{}.n(2, 1))})
	if !s.Blocked {
		t.Fatal("conflict")
	}
	s.lost()
	if s.next.IsZero() || s.Wanted != 7 {
		t.Fatal("retry")
	}
	s.action(command{Action: "stop"})
	if s.Wanted != 0 {
		t.Fatal("stop")
	}
	b, _ := json.Marshal(s.view)
	if bytes.Contains(b, []byte("synthetic")) {
		t.Fatal("secret")
	}
	s.action(command{Action: "logout"})
	if s.auth.ID != 0 || s.Wanted != 0 || s.Games != nil || !s.next.IsZero() {
		t.Fatal("logout")
	}
}
func TestOrigin(t *testing.T) {
	ch := make(chan *websocket.Conn, 1)
	srv := httptest.NewUnstartedServer(nil)
	srv.Config.Handler = serve(srv.Listener.Addr().String(), "abc", ch)
	srv.Start()
	defer srv.Close()
	for _, v := range []string{"http://example.org", srv.URL} {
		w, _, e := websocket.DefaultDialer.Dial("ws"+strings.TrimPrefix(srv.URL, "http")+"/ui", http.Header{"Origin": {v}})
		if v != srv.URL {
			if e == nil {
				t.Fatal("external origin")
			}
			continue
		}
		if e != nil {
			t.Fatal(e)
		}
		defer w.Close()
		w.WriteMessage(1, []byte("wrong"))
		w.SetReadDeadline(time.Now().Add(time.Second))
		if _, _, e := w.ReadMessage(); e == nil || len(ch) > 0 {
			t.Fatal("invalid token")
		}
	}
	if allowed.MatchString("attacker.steamserver.net.invalid:443") || !allowed.MatchString("cm1.steamserver.net:443") {
		t.Fatal("endpoint")
	}
}

// Exercise sign-in through stop against an in-memory test account and a loopback peer.
func TestDesktopProtocol(t *testing.T) {
	dir = t.TempDir()
	peer := make(chan *websocket.Conn, 1)
	srv := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		u := websocket.Upgrader{}
		c, e := u.Upgrade(w, r, nil)
		if e == nil {
			peer <- c
		}
	}))
	defer srv.Close()
	client, _, e := websocket.DefaultDialer.Dial("ws"+strings.TrimPrefix(srv.URL, "http"), nil)
	if e != nil {
		t.Fatal(e)
	}
	server := <-peer
	defer server.Close()
	s := session{auth: login{User: "example"}, jobs: map[uint64]string{}, pass: []byte("fixture")}
	defer s.close()
	read := func(want uint32) fields {
		server.SetReadDeadline(time.Now().Add(2 * time.Second))
		_, p, e := server.ReadMessage()
		if e != nil || len(p) < 8 || le.Uint32(p) != want|0x80000000 {
			t.Fatalf("expected %d", want)
		}
		a, e := parse(p[8+le.Uint32(p[4:]):])
		if e != nil {
			t.Fatal(e)
		}
		return a
	}
	respond := func(body wire) {
		if e := s.process(event{p: frame(147, wire{}.f(11, s.job).n(13, 1), body)}); e != nil {
			t.Fatal(e)
		}
	}
	if e = s.process(event{socket: client}); e != nil {
		t.Fatal(e)
	}
	read(9805)
	read(9804)
	priv, e := rsa.GenerateKey(rand.Reader, 2048)
	if e != nil {
		t.Fatal(e)
	}
	respond(wire{}.s(1, priv.N.Text(16)).s(2, "010001").n(3, 1))
	if bytes.Contains(read(9804).b[3], []byte("fixture")) {
		t.Fatal("plaintext")
	}
	respond(wire{}.n(1, 42).s(2, "request").b(4, wire{}.n(1, 3)).n(5, 123))
	if s.Guard != 3 {
		t.Fatal("guard")
	}
	s.action(command{Action: "guard", Code: "12345"})
	read(9804)
	respond(nil)
	s.tick(time.Now().Add(18 * time.Second))
	read(9804)
	respond(wire{}.s(3, "synthetic"))
	read(5514)
	if e = s.process(event{p: frame(751, wire{}.f(1, 123).n(2, 2), wire{}.n(1, 1))}); e != nil {
		t.Fatal(e)
	}
	read(151)
	respond(wire{}.b(2, wire{}.n(1, 42).s(2, "Example")))
	s.action(command{Action: "play", ID: 42})
	read(716)
	if len(read(742).b[1]) == 0 {
		t.Fatal("play")
	}
	s.action(command{Action: "stop"})
	if len(read(742).b) != 0 {
		t.Fatal("stop")
	}
}
