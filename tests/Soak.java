package com.reqal.manager;

import java.util.*;
import javax.crypto.*;

public class Soak {
  public static void main(String[] a) throws Exception {
    KeyGenerator g = KeyGenerator.getInstance("AES");
    g.init(256);
    SecretKey k = g.generateKey();
    long start = System.nanoTime();
    Progress p = new Progress(730, "CS2", 168711, 0);
    int count = 0;
    do {
      long ms = (System.nanoTime() - start) / 1000000;
      byte[] v = ("fixture-" + count).getBytes("UTF-8"), blob = Seal.encrypt(k, v);
      if (!Arrays.equals(v, Seal.decrypt(k, blob))) throw new AssertionError();
      blob[count % blob.length] ^= 1;
      try {
        Seal.decrypt(k, blob);
        throw new AssertionError();
      } catch (java.security.GeneralSecurityException ok) {
      }
      if (p.seconds(ms) != ms / 1000 || p.finish(ms).seconds(ms + 9999) != ms / 1000)
        throw new AssertionError();
      if (count++ % 60 == 0) System.out.println(ms + " ms, " + count + " checks");
      if (ms >= 1200000) {
        System.out.println("PASS " + ms + " ms, " + count + " checks");
        break;
      }
      Thread.sleep(1000);
    } while (true);
  }
}
