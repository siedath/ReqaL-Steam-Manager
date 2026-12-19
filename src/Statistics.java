package com.reqal.manager;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.view.Gravity;
import android.widget.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

final class Statistics {
  static void show(Main m, SharedPreferences prefs, List<Session.Game> games) {
    LinearLayout body = m.box(false);
    body.setPadding(m.dp(20),m.dp(18),m.dp(20),m.dp(16));
    ScrollView scroll = new ScrollView(m);
    scroll.addView(body);
    LocalDate today = LocalDate.now();
    long total = prefs.getLong("ms",0), week = 0, max = 1;
    long[] days = new long[7];
    for (int i=0;i<7;i++) {
      days[i]=prefs.getLong(Timeline.key(today.minusDays(i)),0);
      week+=days[i];
      max=Math.max(max,days[i]);
    }
    m.add(body,m.label(L.t("İstatistikler","Statistics"),24,m.ink,true),0);
    LinearLayout block=m.box(false);
    block.setBackgroundResource(R.drawable.stats);
    block.setPadding(m.dp(16),m.dp(12),m.dp(16),m.dp(12));
    m.add(block,m.label(L.t("Toplam ReqaL süresi","Total ReqaL time"),13,m.mint,true),0);
    m.add(block,m.label(Timeline.duration(total,L.en),26,m.ink,true),2);
    m.add(block,m.label(L.t("Bugün   ·   ","Today   ·   ")+Timeline.duration(days[0],L.en),14,m.ink,false),5);
    m.add(body,block,14);
    m.add(body,m.label(L.t("Son 7 gün   ·   ","Last 7 days   ·   ")+Timeline.duration(week,L.en),16,m.ink,true),20);
    DateTimeFormatter fmt=DateTimeFormatter.ofPattern("dd MMM", L.en?Locale.US:Locale.forLanguageTag("tr-TR"));
    for (int i=6;i>=0;i--) {
      LinearLayout row=m.box(true);
      row.addView(m.label(today.minusDays(i).format(fmt),12,m.muted,false),m.dp(56),-2);
      ProgressBar bar=new ProgressBar(m,null,android.R.attr.progressBarStyleHorizontal);
      bar.setProgressTintList(android.content.res.ColorStateList.valueOf(m.mint));
      bar.setProgress((int)Math.round(100.0*days[i]/max));
      row.addView(bar,new LinearLayout.LayoutParams(0,m.dp(20),1));
      TextView amount=m.label(Timeline.duration(days[i],L.en),12,m.ink,i==0);
      amount.setGravity(Gravity.END);
      row.addView(amount,m.dp(92),-2);
      m.add(body,row,6);
    }
    m.add(body,m.label(L.t("Oyunlara göre","By game"),16,m.ink,true),18);
    ArrayList<Session.Game> ranked=new ArrayList<>();
    for(Session.Game game:games)
      if(prefs.getLong("played."+game.id,0)>0) ranked.add(game);
    ranked.sort((a,b)->Long.compare(prefs.getLong("played."+b.id,0),prefs.getLong("played."+a.id,0)));
    for(Session.Game game:ranked) {
      LinearLayout row=m.box(true);
      row.addView(m.label(game.name,14,m.ink,false),new LinearLayout.LayoutParams(0,-2,1));
      row.addView(m.label("  "+Timeline.duration(prefs.getLong("played."+game.id,0),L.en),13,m.mint,true));
      m.add(body,row,10);
    }
    if(ranked.isEmpty()) m.add(body,m.label(L.t("İlk doğrulanan oturum burada görünecek.","Your first confirmed session will appear here."),14,m.muted,false),6);
    m.add(body,m.label(L.t("Steam kütüphanesi   ·   ","Steam library   ·   ")+Meter.format(prefs.getLong("library",-1),L.en),14,m.ink,true),20);
    m.add(body,m.label(L.t("ReqaL bu cihazda oyun kimliği eşleştiğinde süre tutar. Gün ve oyun ayrıntıları 0.10.1 ile başlar. Steam farklı süre kaydedebilir.",
        "ReqaL estimates time on this device from matching game reports. Daily and game details start with 0.10.1. Steam credit may differ."),12,m.muted,false),8);
    AlertDialog d=new AlertDialog.Builder(m).setView(scroll).setPositiveButton(L.t("Kapat","Close"),null).show();
    d.getWindow().setBackgroundDrawable(m.shape(m.panel));
    d.getButton(-1).setTextColor(m.mint);
  }
}
