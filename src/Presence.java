package com.reqal.manager;

import com.reqal.manager.Wire.Fields;

final class Presence {
  static final String MATCH = "Steam · Oyun kimliği eşleşti";
  static final String NO_GAME = "Steam · Çevrimiçi, oyun doğrulanmadı";

  static Wire online() {
    return new Wire().num(1, 1).num(5, 1).num(7, 1);
  }

  static Wire query(long self) {
    return new Wire().num(1, 257).fixed(2, self);
  }

  static String read(byte[] bytes, long self, int app) {
    Fields response = new Fields(bytes);
    for (byte[] record : response.games) {
      Fields f = new Fields(record);
      if (self == 0 || f.n(1) != self) continue;
      long game = f.n(3);
      if (game == 0) game = f.n(56) & 0xffffffL;
      long state = f.n(2);
      if (f.numbers.containsKey(2) && (state == 0 || state == 7))
        return "Steam · Çevrimdışı veya görünmez";
      if (game != 0 && game != app) return "Steam · Farklı oyun bildirildi";
      if (game == app && app > 0) return MATCH;
      if (state > 0) return NO_GAME;
      if ((response.n(1) & 1) != 0) return "Steam · Çevrimiçi durum doğrulanmadı";
    }
    return null;
  }
}
