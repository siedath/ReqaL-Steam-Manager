package com.reqal.manager;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

final class Search {
  private static final Pattern marks = Pattern.compile("\\p{M}+");
  private static final Pattern gaps = Pattern.compile("[^\\p{L}\\p{N}]+");

  static String key(String value) {
    String plain =
        marks
            .matcher(Normalizer.normalize(value, Normalizer.Form.NFD))
            .replaceAll("")
            .toLowerCase(Locale.ROOT)
            .replace('ı', 'i');
    return gaps.matcher(plain).replaceAll(" ").trim();
  }

  static boolean matches(String name, int id, String q) {
    if (q.isEmpty() || name.contains(q) || Integer.toString(id).equals(q)) return true;
    String shortQ = q.replace(" ", "");
    if (name.replace(" ", "").contains(shortQ)) return true;
    StringBuilder initials = new StringBuilder();
    for (String word : name.split(" "))
      if (!word.isEmpty()) {
        if (Character.isDigit(word.charAt(0))) initials.append(word);
        else initials.append(word.charAt(0));
      }
    return shortQ.length() >= 2 && shortQ.contentEquals(initials);
  }
}
