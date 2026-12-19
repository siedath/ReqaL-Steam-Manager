package com.reqal.manager;

import android.app.*;
import android.content.*;
import android.os.SystemClock;
import java.time.*;
import java.util.*;
import org.json.*;

final class Journal {
  volatile long since, lost, downtime;
  volatile int drops;
  int watching;
  long lastGain;
  boolean warned;

  void down() {
    if(since>0 && lost==0) {
      lost=SystemClock.elapsedRealtime();
      drops++;
    }
    watching=0;
  }
  void up() {
    since=SystemClock.elapsedRealtime();
    if(lost>0) downtime+=Math.max(0,since-lost);
    lost=0;
  }
  static void alert(Context c,String group,int id,String title,String body) {
    try {
      NotificationManager mgr=c.getSystemService(NotificationManager.class);
      if(!mgr.areNotificationsEnabled()) return;
      mgr.createNotificationChannel(new NotificationChannel("insights","ReqaL", NotificationManager.IMPORTANCE_DEFAULT));
      mgr.notify(group,id,new Notification.Builder(c,"insights").setSmallIcon(R.drawable.mark)
          .setContentTitle(title).setContentText(body).setAutoCancel(true)
          .setVisibility(Notification.VISIBILITY_PRIVATE)
          .setContentIntent(PendingIntent.getActivity(c,301,new Intent(c,Main.class),PendingIntent.FLAG_IMMUTABLE)).build());
    } catch(RuntimeException ignored) {}
  }
  void sample(Session s,SharedPreferences p,List<Session.Game> games) {
    long now=SystemClock.elapsedRealtime();
    int active=s.active==null?0:s.active.id;
    if(watching!=active) { watching=active; lastGain=now; warned=false; }
    SharedPreferences.Editor e=p.edit();
    for(Session.Game g:games) {
      int id=g.id;
      if(g.minutes<0) continue;
      String key="baseline."+id;
      int initial=p.getInt(key,-1);
      if(initial<0) e.putInt(key,g.minutes);
      int goal=p.getInt("goal."+id,0);
      if(goal>0 && g.minutes>=goal && !p.getBoolean("done."+id,false)) {
        e.putBoolean("done."+id,true);
        alert(s,"goal",id,g.name,L.t("Süre hedefine ulaştın.","Playtime target reached."));
      }
      if(active==id) {
        int prior=p.getInt("last."+id,-1);
        if(prior!=g.minutes) { lastGain=now; warned=false; }
        else if(!warned && now-lastGain>=30*60000L) {
          warned=true;
          alert(s,"sync",id,g.name,L.t("Steam süresi 30 dakikadır değişmedi. Veri gecikebilir.",
              "No Steam increase in 30 minutes. Reporting may be delayed."));
        }
      }
      e.putInt("last."+id,g.minutes);
    }
    e.apply();
    reconcile(p,games);
  }

  // Record only store visits for games missing from a previously synced library.
  static void visit(Main m,String page,String title,String price) {
    Session s=Session.live;
    if(s==null || !s.ready || s.ended || s.games.isEmpty()) return;
    String canonical=Offer.steamPage(page);
    if(canonical.isEmpty()) return;
    try {
      int id=Integer.parseInt(canonical.split("/")[4]);
      for(Session.Game game:s.games) if(game.id==id || game.name.equalsIgnoreCase(title)) return;
      SharedPreferences p=m.getSharedPreferences("shelf"+s.steam,0);
      if(p.contains("won."+id)) return;
      p.edit().putString("claim."+id,new JSONObject().put("at",System.currentTimeMillis())
          .put("value",Math.max(0,Insights.cents(price))).put("name",title).toString()).apply();
    } catch(Exception ignored) {}
  }
  static void reconcile(SharedPreferences p,List<Session.Game> games) {
    long now=System.currentTimeMillis();
    Map<Integer,Session.Game> ids=new HashMap<>();
    for(Session.Game g:games) ids.put(g.id,g);
    for(Map.Entry<String,?> entry:p.getAll().entrySet()) {
      String k=entry.getKey();
      if(!k.startsWith("claim.")) continue;
      try {
        int id=Integer.parseInt(k.substring(6));
        JSONObject record=new JSONObject((String)entry.getValue());
        long at=record.getLong("at");
        if(Insights.archive(p.contains("won."+id),ids.containsKey(id),at,now)) {
          record.put("name",ids.get(id).name).put("at",now);
          p.edit().remove(k).putString("won."+id,record.toString()).apply();
        } else if(now-at>=86400000L || now<at) p.edit().remove(k).apply();
      } catch(Exception invalid) { p.edit().remove(k).apply(); }
    }
  }
}
