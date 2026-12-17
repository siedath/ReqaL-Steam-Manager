package com.reqal.manager;

import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;

final class Seal {
  private static final byte[] AAD = "com.reqal.manager.v1".getBytes(StandardCharsets.UTF_8);

  static byte[] encrypt(SecretKey key, byte[] data) throws Exception {
    Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
    c.init(Cipher.ENCRYPT_MODE, key);
    c.updateAAD(AAD);
    byte[] iv = c.getIV(), body = c.doFinal(data);
    if (iv.length != 12) throw new java.io.IOException();
    byte[] out = Arrays.copyOf(iv, 12 + body.length);
    System.arraycopy(body, 0, out, 12, body.length);
    return out;
  }

  static byte[] decrypt(SecretKey key, byte[] data) throws Exception {
    if (data.length < 28) throw new java.io.IOException();
    Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
    c.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, data, 0, 12));
    c.updateAAD(AAD);
    return c.doFinal(data, 12, data.length - 12);
  }
}
