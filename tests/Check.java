package com.reqal.session;

import java.io.*;
import java.nio.*;
import java.util.zip.*;

class Check {
  public static void main(String[] args) throws Exception {
    long user = 76561198012345678L;
    Wire h = new Wire().fixed(1, user).fixed(11, 104).num(13, 1);
    Wire data =
        new Wire().num(1, 1).msg(2, new Wire().num(1, 730).str(2, "Örnek oyun").num(4, 125));
    byte[] f = Wire.frame(147, h, data);
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    try (GZIPOutputStream gz = new GZIPOutputStream(bytes)) {
      gz.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(f.length).array());
      gz.write(f);
    }
    int[] count = {0};
    Wire.decode(
        Wire.frame(1, new Wire(), new Wire().num(1, f.length + 4).bin(2, bytes.toByteArray())),
        (id, header, b) -> {
          Wire.Fields g = new Wire.Fields(new Wire.Fields(b).games.get(0));
          if (id != 147
              || header.n(1) != user
              || header.n(11) != 104
              || g.n(1) != 730
              || g.n(4) != 125
              || !g.s(2).equals("Örnek oyun")) throw new AssertionError();
          count[0]++;
        },
        0);
    if (count[0] != 1) throw new AssertionError();
    if (new Wire.Fields(new Wire().num(3, -500).toByteArray()).n(3) != -500)
      throw new AssertionError();
    java.security.KeyPairGenerator gen = java.security.KeyPairGenerator.getInstance("RSA");
    gen.initialize(2048);
    java.security.KeyPair kp = gen.generateKeyPair();
    java.security.interfaces.RSAPublicKey pub =
        (java.security.interfaces.RSAPublicKey) kp.getPublic();
    byte[] pw = "test-ş!".getBytes("UTF-8");
    Wire.Fields key =
        new Wire.Fields(
            new Wire()
                .str(1, pub.getModulus().toString(16))
                .str(2, pub.getPublicExponent().toString(16))
                .num(3, 777)
                .toByteArray());
    Wire.Fields login = new Wire.Fields(Auth.credentials("local", pw, key, false).toByteArray());
    javax.crypto.Cipher c = javax.crypto.Cipher.getInstance("RSA/ECB/PKCS1Padding");
    c.init(javax.crypto.Cipher.DECRYPT_MODE, kp.getPrivate());
    if (!new String(c.doFinal(java.util.Base64.getDecoder().decode(login.s(3))), "UTF-8")
            .equals("test-ş!")
        || !java.util.Arrays.equals(pw, new byte[pw.length])
        || login.n(4) != 777
        || login.n(7) != 0) throw new AssertionError();
    for (int m = 1; m <= 5; m++)
      if (Auth.mode(new Wire.Fields(new Wire().msg(4, new Wire().num(1, m)).toByteArray())) != m)
        throw new AssertionError();
    if (Auth.mode(
            new Wire.Fields(
                new Wire().msg(4, new Wire().num(1, 3)).msg(4, new Wire().num(1, 4)).toByteArray()))
        != 3) throw new AssertionError();
    Wire.Fields code = new Wire.Fields(Auth.code(25, user, 3, "AB123").toByteArray());
    if (code.n(2) != user || code.n(4) != 3 || !code.s(3).equals("AB123"))
      throw new AssertionError();
    try {
      Auth.code(25, user, 3, "AB");
      throw new AssertionError();
    } catch (IllegalArgumentException ok) {
    }
    Wire.Fields online = new Wire.Fields(Presence.online().toByteArray());
    Wire.Fields query = new Wire.Fields(Presence.query(user).toByteArray());
    if (online.n(1) != 1 || online.n(5) != 1 || query.n(2) != user || query.n(1) != 257)
      throw new AssertionError();
    Wire friend = new Wire().fixed(1, user + 1).num(2, 1).num(3, 730);
    Wire msg = new Wire().num(1, 257).msg(2, friend);
    if (Presence.read(msg.toByteArray(), user, 730) != null) throw new AssertionError();
    for (int state : new int[] {0, 1, 7}) {
      for (int game : new int[] {0, 730, 440}) {
        Wire self = new Wire().fixed(1, user).num(2, state).num(3, game);
        String result =
            Presence.read(new Wire().msg(2, friend).msg(2, self).toByteArray(), user, 730);
        if (result.contains("eşleşti") != (state == 1 && game == 730)) throw new AssertionError();
      }
    }
    if (!Presence.read(
            new Wire().msg(2, new Wire().fixed(1, user).fixed(56, 730)).toByteArray(), user, 730)
        .contains("eşleşti")) throw new AssertionError();
    System.out.println(
        "PASS: self status, game ID, offline, invisible, another account, other game");
    Wire.Fields remembered =
        new Wire.Fields(
            Auth.credentials("local", "sample".getBytes("UTF-8"), key, true).toByteArray());
    if (remembered.n(7) != 1 || remembered.n(5) != 1 || login.n(5) != 0 || login.n(7) != 0)
      throw new AssertionError();
    System.out.println("PASS: ephemeral and persistent sign-in requests");
    Progress a = new Progress(730, "Test", 125, 1000);
    if (a.seconds(61000) != 60 || a.sample(125).delta().startsWith("+")) throw new AssertionError();
    Progress b = a.finish(121000).sample(128);
    if (b.seconds(999999) != 120
        || !b.delta().equals("+3 dk")
        || b.sample(-1).delta().startsWith("+")) throw new AssertionError();
    if (Progress.play(0).size() != 0
        || !java.util.Arrays.equals(
            Progress.play(730).toByteArray(),
            new byte[] {10, 9, 17, (byte) 218, 2, 0, 0, 0, 0, 0, 0})) throw new AssertionError();
    try {
      Wire.decode(new byte[] {1, 0, 0, (byte) 128, 80, 0, 0, 0}, (i, x, y) -> {}, 0);
      throw new AssertionError();
    } catch (IllegalArgumentException expected) {
    }
    System.out.println(
        "PASS: local timer, stop, unchanged/delayed/missing Steam minutes, start/stop payload,"
            + " invalid frame");
    System.out.println(
        "PASS: compressed multi, session, game data, UTF-8, negative varint, RSA round trip,"
            + " password clearing, Guard mode, invalid code");
  }
}
