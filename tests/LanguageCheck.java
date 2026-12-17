package com.reqal.manager;

import java.util.*;

public class LanguageCheck {
  public static void main(String[] args) {
    HashSet<String> seen = new HashSet<>();
    for (String[] item : L.messages) {
      if (!seen.add(item[0])) throw new AssertionError(item[0]);
      L.en = false;
      if (!L.status(item[0]).equals(item[0])) throw new AssertionError();
      L.en = true;
      if (!L.status(item[0]).equals(item[1])) throw new AssertionError(item[0]);
    }
    if (!L.status("Bağlantı kesildi · 45 sn sonra tekrar denenecek")
        .equals("Disconnected · Retrying in 45 s")) throw new AssertionError();
    if (!new Progress(1, "Test", 100, 0).sample(103).delta().equals("+3 min"))
      throw new AssertionError();
    System.out.println(
        "PASS " + seen.size() + " bilingual statuses, reconnect countdown and English durations");
  }
}
