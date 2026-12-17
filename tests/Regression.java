package com.reqal.manager;

import java.io.*;
import java.util.*;
import java.util.zip.*;
import javax.crypto.*;

class Regression {
  static void check(boolean v) {
    if (!v) throw new AssertionError();
  }

  static void invalid(byte[] b) {
    try {
      new Wire.Fields(b);
      throw new AssertionError();
    } catch (IllegalArgumentException expected) {
    }
  }

  static boolean find(String n, int id, String q) {
    return Search.matches(Search.key(n), id, Search.key(q));
  }

  public static void main(String[] args) throws Exception {
    check(find("Counter-Strike 2", 730, "CS2"));
    check(find("Counter-Strike 2", 730, "730"));
    check(find("Euro Truck Simulator 2", 227300, "ets2"));
    check(find("İSTANBUL Işıkları", 1, "istanbul isiklari"));
    check(!find("Team Fortress 2", 440, "CS2"));
    check(Recovery.validHost("cm1-abc1.cm.steampowered.com:443"));
    check(!Recovery.validHost("bad.steamserver.net.other.test:443"));
    check(!Recovery.validHost("test@cm.steamserver.net:443"));
    check(!Recovery.validHost("cm.steamserver.net:80"));
    check(!Recovery.validHost(null));
    invalid(new byte[] {0, 0});
    invalid(new Wire().v(10).v(1L << 32).toByteArray());
    invalid(new Wire().v(1L << 36).v(0).toByteArray());
    byte[] huge = new byte[11];
    Arrays.fill(huge, (byte) 255);
    huge[0] = 8;
    huge[10] = 2;
    invalid(huge);
    ByteArrayOutputStream buf = new ByteArrayOutputStream();
    try (GZIPOutputStream gz = new GZIPOutputStream(buf)) {
      gz.write(new byte[512]);
    }
    for (long declared : new long[] {1, 513, 16777217}) {
      try {
        Wire.decode(
            Wire.frame(1, new Wire(), new Wire().num(1, declared).bin(2, buf.toByteArray())),
            (id, h, b) -> {
              throw new AssertionError();
            },
            0);
        throw new AssertionError();
      } catch (IOException expected) {
      }
    }
    KeyGenerator gen = KeyGenerator.getInstance("AES");
    gen.init(256);
    SecretKey k = gen.generateKey();
    byte[] plain = "synthetic".getBytes("UTF-8"), data = Seal.encrypt(k, plain);
    check(Arrays.equals(plain, Seal.decrypt(k, data)));
    for (int i = 0; i < data.length; i++) {
      byte[] changed = data.clone();
      changed[i] ^= 1;
      try {
        Seal.decrypt(k, changed);
        throw new AssertionError();
      } catch (java.security.GeneralSecurityException ok) {
      }
    }
    Progress p = new Progress(730, "CS2", 150, 100);
    long t = 100, expected = 0;
    Random rng = new Random(42);
    for (int i = 0; i < 10000; i++) {
      int live = rng.nextInt(10000);
      t += live;
      expected += live;
      p = p.finish(t);
      t += rng.nextInt(500000);
      p = p.finish(t).resume(t);
      check(p.seconds(t) == expected / 1000);
    }
    check(p.sample(155).delta().equals("+5 dk"));
    check(!new Progress(1, "?", -1, 0).sample(1234).delta().startsWith("+"));
    System.out.println(
        "PASS search, host checks, malformed fields and compressed sizes, token tampering, 10000"
            + " timer pauses");
  }
}
