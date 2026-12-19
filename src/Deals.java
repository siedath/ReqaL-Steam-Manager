package com.reqal.manager;

import android.app.*;
import android.app.job.*;
import android.content.*;
import android.net.Uri;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import okhttp3.*;
import org.json.*;

public final class Deals extends JobService {
  private static final String API = "https://www.gamerpower.com/api/giveaways?platform=steam&type=game";
  private static final int JOB = 983;
  private static final ExecutorService queue = Executors.newSingleThreadExecutor();
  private static final OkHttpClient http = new OkHttpClient.Builder()
      .followRedirects(false).callTimeout(18, TimeUnit.SECONDS).build();
  private static SharedPreferences prefs(Context c) {
    return c.getSharedPreferences("offers",0);
  }
  private static JSONArray fetch() throws Exception {
    try (Response r = http.newCall(new Request.Builder().url(API).build()).execute()) {
      if (r.code()==201 || r.code()==204) return new JSONArray();
      if (r.code()!=200 || r.body()==null || r.body().source().request(1048577))
        throw new java.io.IOException();
      JSONArray feed = new JSONArray(r.body().string()), out = new JSONArray();
      Set<Integer> seen = new HashSet<>();
      for (int i=0; i<feed.length() && out.length()<40; i++) {
        JSONObject o = feed.getJSONObject(i);
        int id = o.optInt("id");
        if (id<=0 || !"Active".equalsIgnoreCase(o.optString("status")) ||
            !"Game".equalsIgnoreCase(o.optString("type")) ||
            !o.optString("platforms").contains("Steam")) continue;
        String price = o.optString("worth");
        String title = Offer.title(o.optString("title"),o.optString("description"),price);
        if (!title.isEmpty() && seen.add(id))
          out.put(new JSONObject().put("name",title).put("price",price).put("id",id)
              .put("link",o.optString("open_giveaway_url")));
      }
      return out;
    }
  }

  private static void open(Context c,String url) {
    try { c.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url))); }
    catch (ActivityNotFoundException e) {
      Toast.makeText(c,L.t("Tarayıcı bulunamadı","No browser available"),0).show();
    }
  }

  // Never follow a URL from the feed into an arbitrary site or pass a Steam credential.
  private static void visit(Main m, String url) {
    m.returningFromStore = true;
    open(m,url);
  }

  private static void store(Main m, String link, String title, String price, TextView row, LinearLayout cards) {
    String known = Offer.steamPage(prefs(m).getString("page."+link,link));
    if (!known.isEmpty()) {
      Journal.visit(m,known,title,price);
      visit(m,known);
      return;
    }
    String search = "https://store.steampowered.com/search/?term="+Uri.encode(title);
    if (!link.matches("https://www[.]gamerpower[.]com/open/[a-zA-Z0-9_-]{1,160}")) {
      visit(m,search);
      return;
    }
    row.setEnabled(false);
    row.setAlpha(.55f);
    queue.execute(()->{
      String page="";
      try (Response r = http.newBuilder().callTimeout(4,TimeUnit.SECONDS).build()
              .newCall(new Request.Builder().url(link).build()).execute()) {
        if (r.isRedirect()) page=Offer.steamPage(r.header("Location"));
      } catch(Exception ignored) {}
      if (!page.isEmpty()) prefs(m).edit().putString("page."+link,page).apply();
      String url=page.isEmpty()?search:page;
      m.runOnUiThread(()->{
        row.setEnabled(true);
        row.setAlpha(1f);
        if (cards.isAttachedToWindow() && cards.hasWindowFocus() && !m.isFinishing()) { Journal.visit(m,url,title,price); visit(m,url); }
      });
    });
  }

  static void show(Main m) {
    LinearLayout box=m.box(false);
    box.setPadding(m.dp(20),m.dp(18),m.dp(20),m.dp(12));
    ScrollView scroll=new ScrollView(m);
    scroll.addView(box);
    m.add(box,m.label(L.t("Ücretsiz oyunlar","Free games"),23,m.ink,true),0);
    m.add(box,m.label(L.t("Kalıcı olduğu belirtilen fırsatlar. Oyunu eklemeden önce Steam’de fiyatı ve bölgeyi kontrol et.",
        "Offers listed as free to keep. Check the price and region on Steam before claiming."),14,m.muted,false),6);
    Switch alerts=new Switch(m);
    alerts.setText(L.t("Yeni fırsatları bildir","Notify me of new offers"));
    alerts.setMinHeight(m.dp(52));
    alerts.setChecked(prefs(m).getBoolean("enabled",false));
    alerts.setOnCheckedChangeListener((v,on)->{
      JobScheduler jobs=m.getSystemService(JobScheduler.class);
      if (on) {
        if (!m.getSystemService(NotificationManager.class).areNotificationsEnabled()) {
          v.setChecked(false);
          if (android.os.Build.VERSION.SDK_INT>=33)
            m.requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},3);
          Toast.makeText(m,L.t("Bildirim izni verip tekrar aç.","Allow notifications and switch on again."),1).show();
          return;
        }
        JobInfo job=new JobInfo.Builder(JOB,new ComponentName(m,Deals.class))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true)
            .setPeriodic(3600000L).build();
        if (jobs.schedule(job)!=JobScheduler.RESULT_SUCCESS) {
          v.setChecked(false);
          Toast.makeText(m,L.t("Takip başlatılamadı","Could not schedule alerts"),0).show();
          return;
        }
      } else jobs.cancel(JOB);
      prefs(m).edit().putBoolean("enabled",on).apply();
    });
    m.add(box,alerts,8);
    TextView provider=m.label(L.t("Kaynak","Source")+"   ·   GamerPower.com ↗",13,m.mint,true);
    provider.setOnClickListener(v->open(m,"https://www.gamerpower.com/"));
    m.add(box,provider,6);
    TextView status=m.label(L.t("Kontrol ediliyor…","Checking…"),14,m.muted,false);
    m.add(box,status,14);
    LinearLayout cards=m.box(false);
    m.add(box,cards,0);
    AlertDialog dialog=new AlertDialog.Builder(m).setView(scroll)
        .setNeutralButton(L.t("Eşitle","Sync"),null)
        .setNegativeButton(L.t("Kapat","Close"),null).show();
    dialog.getWindow().setBackgroundDrawable(m.shape(m.panel));
    Shelf shelf=new Shelf(m,status,cards);
    dialog.getButton(-3).setOnClickListener(v->m.syncOffers());
    m.updateOffers=shelf;
    dialog.setOnDismissListener(d->{ if(m.updateOffers==shelf) m.updateOffers=null; });
    queue.execute(()->{
      try {
        JSONArray list=fetch();
        m.runOnUiThread(()->{
          if (!dialog.isShowing() || m.isFinishing() || m.isDestroyed()) return;
          shelf.list=list;
          shelf.run();
          if (list.length()>0) m.syncOffers();
        });
      } catch(Exception e) {
        m.runOnUiThread(()->status.setText(L.t("Fırsatlar alınamadı. Daha sonra tekrar dene.","Offers unavailable. Try again later.")));
      }
    });
  }

  // Rebuild only when Steam replaces its immutable library snapshot or sync state changes.
  private static final class Shelf implements Runnable {
    final Main m;
    final TextView status;
    final LinearLayout cards;
    JSONArray list;
    List<Session.Game> previous;
    boolean syncing;
    Shelf(Main m,TextView status,LinearLayout cards) {
      this.m=m;
      this.status=status;
      this.cards=cards;
    }
    public void run() {
      if (list==null) return;
      Session s=Session.live;
      boolean ready=s!=null && s.ready && !s.ended;
      boolean loading=ready && s.loading;
      List<Session.Game> games=ready ? s.games : Collections.emptyList();
      if (previous==games && syncing==loading) return;
      previous=games;
      syncing=loading;
      cards.removeAllViews();
      Set<Integer> ids=new HashSet<>();
      Map<String,Integer> names=new HashMap<>();
      for(Session.Game g:games) {
        ids.add(g.id);
        String key=g.name.trim().toLowerCase(Locale.ROOT);
        names.put(key,names.getOrDefault(key,0)+1);
      }
      int owned=0;
      for(int i=0;i<list.length();i++) {
        JSONObject item=list.optJSONObject(i);
        String title=item.optString("name"),link=item.optString("link");
        String page=prefs(m).getString("page."+link,link);
        Offer.Match match=Offer.owned(page,title,ids,names);
        boolean claimed=match!=Offer.Match.NONE;
        if (claimed) owned++;
        String subtitle=claimed ? L.t("✓  Aldın","✓  Owned") +
            (match==Offer.Match.TITLE ? L.t("  ·  Ad eşleşmesi","  ·  Title match") : "  ·  Steam")
            : item.optString("price")+"   →   $0";
        TextView row=m.label(title+(claimed?"":"  ↗")+"\n"+subtitle,16,claimed?m.mint:m.ink,true);
        row.setBackgroundResource(R.drawable.stats);
        row.setPadding(m.dp(16),m.dp(12),m.dp(16),m.dp(12));
        if (match!=Offer.Match.ID) row.setOnClickListener(v->store(m,link,title,item.optString("price"),row,cards));
        m.add(cards,row,10);
      }
      status.setText(list.length()==0 ? L.t("Şu an eşleşen fırsat yok.","No matching offers right now.")
          : !ready ? L.t("Sahip olduklarını görmek için giriş yap.","Sign in to see owned games.")
          : loading ? L.t("Kütüphane eşitleniyor…","Syncing library…")
          : s.lastSync==0 ? L.t("Kütüphane bekleniyor","Waiting for library")
          : L.t("Kütüphanende   ","In your library   ")+owned+" / "+list.length());
    }
  }

  private volatile Future<?> pending;
  public boolean onStartJob(JobParameters params) {
    pending=queue.submit(()->{
      boolean retry=false;
      try {
        JSONArray offers=fetch();
        if (!Thread.currentThread().isInterrupted() && prefs(this).getBoolean("enabled",false))
          notifyNew(offers);
      } catch(Exception e) { retry=true; }
      if (!Thread.currentThread().isInterrupted()) jobFinished(params,retry);
    });
    return true;
  }
  public boolean onStopJob(JobParameters params) {
    if (pending!=null) pending.cancel(true);
    return true;
  }
  private void notifyNew(JSONArray offers) {
    NotificationManager mgr=getSystemService(NotificationManager.class);
    if (!mgr.areNotificationsEnabled()) return;
    boolean en=getSharedPreferences("preferences",0).getBoolean("en",
        !Locale.getDefault().getLanguage().equals("tr"));
    String label=en?"Free games":"Ücretsiz oyunlar";
    mgr.createNotificationChannel(new NotificationChannel("deals",label,NotificationManager.IMPORTANCE_DEFAULT));
    if (mgr.getNotificationChannel("deals").getImportance()==NotificationManager.IMPORTANCE_NONE) return;
    Set<String> seen=new HashSet<>(prefs(this).getStringSet("seen",Collections.emptySet()));
    for(int i=0;i<offers.length();i++){
      JSONObject o=offers.optJSONObject(i);
      int id=o.optInt("id");
      if (!seen.add(String.valueOf(id))) continue;
      Intent intent=new Intent(this,Main.class).setAction("com.reqal.manager.DEALS");
      mgr.notify("offer",id,new Notification.Builder(this,"deals")
          .setSmallIcon(R.drawable.gift).setContentTitle(o.optString("name"))
          .setContentText(en?"Free offer · Check on Steam":"Ücretsiz fırsat · Steam’de kontrol et")
          .setAutoCancel(true).setContentIntent(PendingIntent.getActivity(this,JOB,intent,
              PendingIntent.FLAG_IMMUTABLE)).build());
    }
    prefs(this).edit().putStringSet("seen",seen).apply();
  }
}
