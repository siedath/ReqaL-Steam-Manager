package com.reqal.manager;

import android.content.*;
import android.security.keystore.*;
import java.io.*;
import java.security.KeyStore;
import java.util.*;
import javax.crypto.*;

final class Vault {
  private static final String ALIAS = "reqal_session_v1";

  private static SharedPreferences prefs(Context c) {
    return c.getSharedPreferences("private_session", 0);
  }

  static boolean exists(Context c) {
    return prefs(c).contains("sealed");
  }

  static KeyStore store() throws Exception {
    KeyStore k = KeyStore.getInstance("AndroidKeyStore");
    k.load(null);
    return k;
  }

  static SecretKey key(boolean create) throws Exception {
    KeyStore k = store();
    if (k.containsAlias(ALIAS)) return (SecretKey) k.getKey(ALIAS, null);
    if (!create) throw new IOException();
    KeyGenerator g = KeyGenerator.getInstance("AES", "AndroidKeyStore");
    g.init(
        new KeyGenParameterSpec.Builder(
                ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
            .setKeySize(256)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build());
    return g.generateKey();
  }

  static synchronized void save(Context c, String user, String token, long account)
      throws Exception {
    if (user.isEmpty() || token.isEmpty() || account <= 0) throw new IOException();
    byte[] raw = new Wire().str(1, user).str(2, token).fixed(3, account).toByteArray();
    try {
      String enc = Base64.getEncoder().encodeToString(Seal.encrypt(key(true), raw));
      if (!prefs(c).edit().putString("sealed", enc).commit()) throw new IOException();
    } finally {
      Arrays.fill(raw, (byte) 0);
    }
  }

  static synchronized Wire.Fields read(Context c) throws Exception {
    byte[] raw =
        Seal.decrypt(key(false), Base64.getDecoder().decode(prefs(c).getString("sealed", "")));
    try {
      Wire.Fields f = new Wire.Fields(raw);
      if (f.s(1).isEmpty() || f.s(2).isEmpty() || f.n(3) <= 0) throw new IOException();
      return f;
    } finally {
      Arrays.fill(raw, (byte) 0);
    }
  }

  static synchronized boolean erase(Context c) {
    c.getSharedPreferences("continuity", 0).edit().clear().commit();
    boolean removed = prefs(c).edit().clear().commit();
    try {
      store().deleteEntry(ALIAS);
      return true;
    } catch (Exception ignored) {
      return removed;
    }
  }
}
