package com.reqal.manager;

// Only count time following a matching Steam presence. Expire stale observations.
final class Meter {
  private long since = -1;
  synchronized long sample(long now, boolean matched) {
    long delta = since < 0 ? 0 : Math.min(90000L, Math.max(0L, now - since));
    since = matched ? now : -1;
    return delta;
  }

  static String format(long minutes, boolean en) {
    if (minutes < 0) return "—";
    return java.text.NumberFormat.getIntegerInstance(en ? java.util.Locale.US :
        java.util.Locale.forLanguageTag("tr-TR")).format(minutes / 60)
        + (en ? " h " : " sa ") + minutes % 60 + (en ? " min" : " dk");
  }
}
