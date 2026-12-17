package com.reqal.manager;

import com.reqal.manager.Wire.Fields;
import java.math.BigInteger;
import java.security.*;
import java.security.spec.*;
import java.util.*;
import javax.crypto.Cipher;

final class Auth {
  static Wire credentials(String user, byte[] password, Fields key, boolean remember)
      throws GeneralSecurityException {
    try {
      if (key.b(1).length > 2048 || key.b(2).length > 16) throw new InvalidKeyException();
      BigInteger mod = new BigInteger(key.s(1), 16), exp = new BigInteger(key.s(2), 16);
      if (mod.bitLength() < 2048
          || key.n(3) == 0
          || !exp.testBit(0)
          || exp.compareTo(BigInteger.valueOf(3)) < 0) throw new InvalidKeyException();
      PublicKey pub = KeyFactory.getInstance("RSA").generatePublic(new RSAPublicKeySpec(mod, exp));
      Cipher cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding");
      cipher.init(Cipher.ENCRYPT_MODE, pub);
      String encrypted = Base64.getEncoder().encodeToString(cipher.doFinal(password));
      return new Wire()
          .str(2, user)
          .str(3, encrypted)
          .num(4, key.n(3))
          .num(5, remember ? 1 : 0)
          .num(6, 1)
          .num(7, remember ? 1 : 0)
          .str(8, "Client")
          .msg(9, new Wire().str(1, "ReqaL Android").num(2, 1).num(3, -500));
    } finally {
      Arrays.fill(password, (byte) 0);
    }
  }

  static int mode(Fields fields) {
    int mask = 0;
    for (byte[] v : fields.confirmations) {
      int t = (int) new Fields(v).n(1);
      if (t >= 1 && t <= 5) mask |= 1 << t;
    }
    for (int m : new int[] {3, 2, 4, 5, 1}) if ((mask & (1 << m)) != 0) return m;
    return 0;
  }

  static Wire code(long client, long owner, int mode, String value) {
    if ((mode != 2 && mode != 3) || !value.matches("[A-Z0-9]{5}"))
      throw new IllegalArgumentException();
    return new Wire().num(1, client).fixed(2, owner).str(3, value).num(4, mode);
  }
}
