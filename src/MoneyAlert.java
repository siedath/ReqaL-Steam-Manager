package com.reqal.manager;

import android.app.*;
import android.content.*;
import android.os.Build;
import java.util.Locale;

final class MoneyAlert extends BroadcastReceiver {
  static final long INTERVAL = 75L * 60L * 1000L;
  static final String CHANNEL = "para_geldi";
  static final String PREFS = "money_alert";
  static final String ENABLED = "enabled";
  static final String NEXT = "next_at";
  private static final int REQUEST = 7515;

  static long next(Context c) {
    return c.getSharedPreferences(PREFS, 0).getLong(NEXT, 0L);
  }

  static boolean enabled(Context c) {
    return c.getSharedPreferences(PREFS, 0).getBoolean(ENABLED, false);
  }

  static void setEnabled(Context c, boolean on) {
    android.content.SharedPreferences p = c.getSharedPreferences(PREFS, 0);
    if (!on) {
      p.edit().putBoolean(ENABLED, false).putLong(NEXT, 0L).apply();
      cancel(c);
      return;
    }
    long when = System.currentTimeMillis() + INTERVAL;
    p.edit().putBoolean(ENABLED, true).putLong(NEXT, when).apply();
    schedule(c, when);
  }

  static void schedule(Context c, long when) {
    AlarmManager alarms = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
    if (alarms == null) return;
    Intent i = new Intent(c, MoneyAlert.class).setAction("com.reqal.manager.PARA_GELDI");
    PendingIntent pi = PendingIntent.getBroadcast(c, REQUEST, i,
        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
  }

  static void cancel(Context c) {
    AlarmManager alarms = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
    Intent i = new Intent(c, MoneyAlert.class).setAction("com.reqal.manager.PARA_GELDI");
    PendingIntent pi = PendingIntent.getBroadcast(c, REQUEST, i,
        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    if (alarms != null) alarms.cancel(pi);
    pi.cancel();
  }

  static void channel(Context c) {
    NotificationManager nm = c.getSystemService(NotificationManager.class);
    if (nm == null || Build.VERSION.SDK_INT < 26) return;
    if (nm.getNotificationChannel(CHANNEL) == null) {
      NotificationChannel ch = new NotificationChannel(CHANNEL, "Para Geldi", NotificationManager.IMPORTANCE_HIGH);
      ch.setDescription("75 dakikada bir Para Geldi bildirimi");
      nm.createNotificationChannel(ch);
    }
  }

  static void notify(Context c) {
    NotificationManager nm = c.getSystemService(NotificationManager.class);
    if (nm == null || !nm.areNotificationsEnabled()) return;
    channel(c);
    Notification.Builder b = Build.VERSION.SDK_INT >= 26
        ? new Notification.Builder(c, CHANNEL) : new Notification.Builder(c);
    b.setSmallIcon(R.drawable.mark)
        .setContentTitle("Para Geldi! 🫠")
        .setContentText("ReqaL Steam Manager")
        .setAutoCancel(true)
        .setShowWhen(true);
    nm.notify("para-geldi", 7515, b.build());
  }

  static void preview(Context c) { notify(c); }

  @Override public void onReceive(Context c, Intent intent) {
    if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
      if (enabled(c)) {
        long when = next(c);
        if (when <= 0L) when = System.currentTimeMillis() + INTERVAL;
        if (when <= System.currentTimeMillis()) when = System.currentTimeMillis() + INTERVAL;
        c.getSharedPreferences(PREFS, 0).edit().putLong(NEXT, when).apply();
        schedule(c, when);
      }
      return;
    }
    if (!enabled(c)) return;
    notify(c);
    long when = System.currentTimeMillis() + INTERVAL;
    c.getSharedPreferences(PREFS, 0).edit().putLong(NEXT, when).apply();
    schedule(c, when);
  }
}
