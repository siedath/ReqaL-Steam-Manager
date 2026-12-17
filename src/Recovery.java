package com.reqal.manager;

final class Recovery {
  static boolean validHost(String host) {
    return host != null
        && host.length() < 260
        && host.matches(
            "(?i)([a-z0-9][a-z0-9-]{0,62}[.])+(steamserver[.]net|steampowered[.]com):443");
  }

  static boolean keepTrying(int selected, boolean remember, int failures) {
    return selected > 0 || remember || failures < 5;
  }

  static int delay(int failures) {
    return Math.min(60, 2 << Math.min(5, Math.max(0, failures)));
  }

  static boolean temporary(long code) {
    switch ((int) code) {
      case 2:
      case 3:
      case 10:
      case 16:
      case 20:
      case 35:
      case 36:
      case 37:
      case 38:
      case 48:
        return true;
      default:
        return false;
    }
  }

  static int restore(long owner, long signedIn, int game) {
    return owner > 0 && owner == signedIn && game > 0 ? game : 0;
  }

  static boolean resume(
      int selected,
      int app,
      boolean online,
      boolean blocked,
      boolean playing,
      long scheduled,
      long current) {
    return selected > 0
        && selected == app
        && online
        && !blocked
        && !playing
        && scheduled == current;
  }
}
