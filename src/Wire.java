package com.reqal.session;

import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.GZIPInputStream;

class Wire extends ByteArrayOutputStream {
  Wire v(long n) {
    while ((n & ~127L) != 0) {
      write((int) n | 128);
      n >>>= 7;
    }
    write((int) n);
    return this;
  }

  Wire num(int f, long n) {
    return v(f * 8).v(n);
  }

  Wire fixed(int f, long n) {
    v(f * 8 + 1);
    for (int i = 0; i < 8; i++) write((int) (n >>> (i * 8)));
    return this;
  }

  Wire bin(int f, byte[] b) {
    v(f * 8 + 2).v(b.length);
    write(b, 0, b.length);
    return this;
  }

  Wire msg(int f, Wire w) {
    return bin(f, w.toByteArray());
  }

  Wire str(int f, String s) {
    return bin(f, s.getBytes(StandardCharsets.UTF_8));
  }

  static ByteBuffer little(byte[] x) {
    return ByteBuffer.wrap(x).order(ByteOrder.LITTLE_ENDIAN);
  }

  static long readV(ByteBuffer b) {
    long r = 0;
    for (int i = 0; i < 64; i += 7) {
      int x = b.get() & 255;
      r |= (long) (x & 127) << i;
      if (x < 128) return r;
    }
    throw new IllegalArgumentException();
  }

  static byte[] take(ByteBuffer b, int n) {
    if (n < 0 || n > b.remaining()) throw new IllegalArgumentException();
    byte[] x = new byte[n];
    b.get(x);
    return x;
  }

  static byte[] frame(int id, Wire h, Wire p) {
    return ByteBuffer.allocate(8 + h.size() + p.size())
        .order(ByteOrder.LITTLE_ENDIAN)
        .putInt(id | 0x80000000)
        .putInt(h.size())
        .put(h.toByteArray())
        .put(p.toByteArray())
        .array();
  }

  static class Fields {
    HashMap<Integer, Long> numbers = new HashMap<>();
    HashMap<Integer, byte[]> bytes = new HashMap<>();
    List<byte[]> confirmations = new ArrayList<>();
    List<byte[]> games = new ArrayList<>();

    Fields(byte[] x) {
      ByteBuffer b = little(x);
      while (b.hasRemaining()) {
        int t = (int) readV(b), f = t >>> 3;
        switch (t & 7) {
          case 0:
            numbers.put(f, readV(b));
            break;
          case 1:
            numbers.put(f, b.getLong());
            break;
          case 5:
            numbers.put(f, (long) b.getInt());
            break;
          case 2:
            byte[] a = take(b, (int) readV(b));
            bytes.put(f, a);
            if (f == 2) games.add(a);
            if (f == 4) confirmations.add(a);
            break;
          default:
            throw new IllegalArgumentException();
        }
      }
    }

    long n(int i) {
      return numbers.getOrDefault(i, 0L);
    }

    byte[] b(int i) {
      return bytes.getOrDefault(i, new byte[0]);
    }

    String s(int i) {
      return new String(b(i), StandardCharsets.UTF_8);
    }
  }

  interface Consumer {
    void accept(int id, Fields h, byte[] body) throws Exception;
  }

  static void decode(byte[] packet, Consumer c, int level) throws Exception {
    if (level > 4) throw new IOException();
    ByteBuffer b = little(packet);
    int id = b.getInt();
    if (id >= 0) return;
    id &= 0x7fffffff;
    Fields h = new Fields(take(b, b.getInt()));
    byte[] body = take(b, b.remaining());
    if (id != 1) {
      c.accept(id, h, body);
      return;
    }
    Fields x = new Fields(body);
    byte[] data = x.b(2);
    if (x.n(1) > 0) {
      try (InputStream in = new GZIPInputStream(new ByteArrayInputStream(data))) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) != -1) {
          if (out.size() + n > 16777216) throw new IOException();
          out.write(buf, 0, n);
        }
        data = out.toByteArray();
      }
    }
    b = little(data);
    while (b.hasRemaining()) decode(take(b, b.getInt()), c, level + 1);
  }
}
