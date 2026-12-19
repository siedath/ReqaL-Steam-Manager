package com.reqal.manager;

import java.time.*;

final class Timeline {
  static String key(LocalDate day) { return "day."+day; }
  static long todayMillis(Instant now, ZoneId zone, long delta) {
    Instant midnight = now.atZone(zone).toLocalDate().atStartOfDay(zone).toInstant();
    return Math.min(delta,Duration.between(midnight,now).toMillis());
  }

  static String duration(long ms, boolean en) {
    if (ms < 60000) return ms/1000+(en?" sec":" sn");
    return Meter.format(ms/60000,en);
  }
}
