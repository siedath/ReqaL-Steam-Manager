package com.reqal.manager;

import java.util.Locale;

final class Offer {
  static String steamPage(String location) {
    if (location == null) return "";
    java.util.regex.Matcher match = java.util.regex.Pattern.compile(
        "^https://store[.]steampowered[.]com/app/([1-9][0-9]{0,9})(?:[/#?].*)?$").matcher(location);
    return match.matches() ? "https://store.steampowered.com/app/"+match.group(1)+"/" : "";
  }

  static String title(String raw, String description, String price) {
    String d = (raw+" "+description).toLowerCase(Locale.ROOT);
    if (!price.matches("[$][0-9]{1,5}([.][0-9]{1,2})?") ||
        Double.parseDouble(price.substring(1)) <= 0 ||
        !d.contains("steam") ||
        !(d.contains("forever") || d.contains("free to keep") || d.contains("free-to-keep")
          || d.contains("permanently") || d.contains("yours to keep")) ||
        d.matches("(?s).*\\b(free weekend|trial|demo|beta|dlc|steam key|free to play|free-to-play|playtest)\\b.*"))
      return "";
    String name = raw.replaceFirst("(?i)\\s*\\(steam\\)\\s*(giveaway)?\\s*$","").trim();
    return name.length()>100 || name.matches("(?s).*[\\p{Cc}\\p{Cf}].*") ? "" : name;
  }
}
