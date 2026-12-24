package com.reqal.manager;

import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.time.*;
import java.util.*;
import org.json.*;
import static com.reqal.manager.L.t;

final class Hub {
  final Main m;
  final Session s;
  final SharedPreferences p;
  final LinearLayout body;
  final ScrollView scroll;
  final long owner;
  final List<Session.Game> snapshot;
  TextView live;
  Hub(Main m,Session s) {
    this.m=m; this.s=s; owner=s.steam; snapshot=s.games;
    p=m.getSharedPreferences("shelf"+owner,0);
    body=m.box(false); scroll=new ScrollView(m);
    scroll.addView(body); scroll.setVerticalScrollBarEnabled(false);
    m.root.removeAllViews();
    LinearLayout header=m.box(true);
    header.addView(m.label(names()[m.page],25,m.ink,true),new LinearLayout.LayoutParams(0,-2,1));
    header.addView(m.language());
    m.add(m.root,header,0);
    m.root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
    body.setPadding(0,m.dp(4),0,m.dp(22));
    if(m.page==0) home();
    if(m.page==2) offers();
    if(m.page==3) stats();
    if(m.page==4) profile();
    nav(m);
  }
  static String[] names() {return L.en?new String[]{"Home","Library","Deals","Statistics","Profile"}:
      new String[]{"Ana sayfa","Kütüphane","Fırsatlar","İstatistik","Profil"};}
  static void nav(Main m) {
    LinearLayout nav=m.box(true);
    nav.setBackground(m.shape(m.panel));
    int[] icons={R.drawable.home,R.drawable.shelf,R.drawable.gift,R.drawable.chart,R.drawable.person};
    for(int i=0;i<5;i++) {
      int id=i,c=i==m.page?m.mint:m.muted;
      TextView v=m.label(names()[i],12,c,i==m.page);
      v.setGravity(Gravity.CENTER);
      v.setSingleLine();
      v.setAutoSizeTextTypeUniformWithConfiguration(9,12,1,2);
      android.graphics.drawable.Drawable d=m.getDrawable(icons[i]).mutate();
      d.setTint(c); d.setBounds(0,0,m.dp(21),m.dp(21));
      v.setCompoundDrawables(null,d,null,null);
      v.setPadding(0,m.dp(9),0,m.dp(6));
      v.setCompoundDrawablePadding(m.dp(4));
      v.setSelected(i==m.page);
      v.setOnClickListener(x->m.go(id));
      nav.addView(v,new LinearLayout.LayoutParams(0,m.dp(60),1));
    }
    m.add(m.root,nav,8);
  }
  boolean valid(){return m.hub==this && !m.isDestroyed() && !m.isFinishing() && s.ready && s.steam==owner;}
  void title(String label){m.add(body,m.label(label,18,m.ink,true),21);}
  void note(String text){m.add(body,m.label(text,13,m.muted,false),8);}
  TextView card(String text) {
    TextView v=m.label(text,15,m.ink,false);
    v.setBackground(m.shape(m.panel));
    v.setPadding(m.dp(16),m.dp(13),m.dp(16),m.dp(13));
    v.setLineSpacing(m.dp(3),1);
    m.add(body,v,8); return v;
  }
  void button(String name,Runnable run) {m.add(body,m.btn(name,false,run),8);}
  void hero(String label,String value) {
    LinearLayout b=m.box(false);
    b.setBackground(m.gradient(m.deep,m.panel,20));
    b.setPadding(m.dp(18),m.dp(16),m.dp(18),m.dp(16));
    m.add(b,m.label(label,13,m.mint,true),0);
    m.add(b,m.label(value,27,m.ink,true),3);
    m.add(body,b,8);
  }
  String dur(long ms){return Timeline.duration(ms,L.en);}
  String date(long ts){return ts<=0?"—":new java.text.SimpleDateFormat("dd.MM.yyyy  HH:mm", Locale.US).format(new Date(ts));}
  void home(){
    hero(t("Bugün  /  ReqaL","Today  /  ReqaL"),dur(p.getLong(Timeline.key(LocalDate.now()),0)));
    live=card(""); tick();
    if(s.active!=null || s.wanted>0) button(t("Oturumu durdur","Stop session"),()->s.worker.post(()->s.play(null)));
    button(t("Kütüphaneyi aç","Open library")+"   ›",()->m.go(1));
    title(t("Bağlantı sağlığı","Connection health"));
    card(t("Son giriş   ","Last login   ")+date(System.currentTimeMillis()-(SystemClock.elapsedRealtime()-s.journal.since))+
        t("\nEşitleme   ","\nLast sync   ")+date(s.lastSync)+t("\nKopma   ","\nDisconnects   ")+s.journal.drops+
        t("\nKesinti   ","\nDowntime   ")+dur(s.journal.downtime));
    note(t("Bu hizmet oturumunda ölçülür. Son olaylar","Measured during this service session. Recent events"));
    card(L.status(s.reason()));
    button(t("Şimdi eşitle","Sync now"),m::syncOffers);
    goals();
  }
  void tick(){
    if(live==null) return;
    Session.Game g=s.active;
    Progress x=s.progress;
    live.setText((g!=null && x!=null?g.name+"   "+m.clock(x)+"\n":"")+L.status(s.status)+
        t("\nBağlı   ","\nConnected   ")+dur(Math.max(0,SystemClock.elapsedRealtime()-s.journal.since)));
  }
  void goals(){
    title(t("Süre hedefleri","Playtime goals"));
    boolean any=false;
    for(Session.Game g:s.games) {
      int target=p.getInt("goal."+g.id,0);
      if(target<=0)continue;
      any=true;
      long week=0;
      for(int i=0;i<7;i++) week+=p.getLong("dailyGame."+g.id+"."+LocalDate.now().minusDays(i),0);
      String text=g.name+"   ›\n"+Meter.format(g.minutes,L.en)+"  /  "+Meter.format(target,L.en);
      if(g.minutes>=0) text+="\n"+Math.min(100,100L*g.minutes/target)+"%   ·   "+
          Insights.eta(target-g.minutes,week);
      card(text).setOnClickListener(v->goal(m,p,g));
    }
    note(any?t("Tahmin son 7 günün cihaz ortalamasına dayanır.","Estimates use the last 7 days on this device."):
        t("Bir oyuna uzun basarak hedef belirle.","Long press a library game to set a target."));
  }
  static void goal(Main m,SharedPreferences p,Session.Game g){
    EditText field=m.field(t("Hedef saat","Target hours"),false);
    field.setInputType(2);
    int current=p.getInt("goal."+g.id,0);
    if(current>0) field.setText(""+current/60);
    AlertDialog d=new AlertDialog.Builder(m).setTitle(g.name).setMessage(
       t("Steam toplamı   ","Steam total   ")+Meter.format(g.minutes,L.en)+"\nReqaL   "+Timeline.duration(p.getLong("played."+g.id,0),L.en))
      .setView(field).setNegativeButton(t("Kapat","Close"),null)
      .setNeutralButton(t("Sil","Remove"),(x,w)->{p.edit().remove("goal."+g.id).remove("done."+g.id).apply();m.go(m.page);})
      .setPositiveButton(t("Kaydet","Save"),null).show();
    d.getButton(-1).setOnClickListener(v->{
      try{
        int h=Integer.parseInt(field.getText().toString());
        if(h<=0||h>1000000||h*60<=g.minutes) throw new NumberFormatException();
        p.edit().putInt("goal."+g.id,h*60).remove("done."+g.id).apply();
        d.dismiss();m.go(0);
      } catch(NumberFormatException ex){field.setError(t("Mevcut süreden yüksek bir saat gir.","Enter hours above the current total."));}
    });
  }
  void stats(){
    LocalDate now=LocalDate.now();
    Map<String,?> map=p.getAll();
    hero(t("Bu ay","This month"),dur(Insights.sum(map,now.withDayOfMonth(1),now)));
    long gain=0; int known=0,unplayed=0;
    for(Session.Game g:s.games) {
      if(g.minutes==0)unplayed++;
      int baseline=p.getInt("baseline."+g.id,-1);
      if(baseline>=0 && g.minutes>=baseline) {gain+=g.minutes-baseline;known++;}
    }
    card(t("Bu hafta   ","This week   ")+dur(Insights.sum(map,now.minusDays(now.getDayOfWeek().getValue()-1),now))+
        t("\nBu yıl   ","\nThis year   ")+dur(Insights.sum(map,now.withDayOfYear(1),now))+
        t("\nSteam artışı   ","\nSteam increase   ")+(known==0?"—":Meter.format(gain,L.en)));
    note(t("Steam artışı ilk 1.0 ölçümünden bu yana tüm cihazları içerir.","Steam increases include all devices since the first 1.0 snapshot."));
    button(t("Günlük ve oyun bazlı detay","Daily and game breakdown"),()->Statistics.show(m,p,s.games));
    title(t("Son 12 ay","Last 12 months"));
    long[] values=new long[12]; long peak=1;
    for(int i=0;i<12;i++){
      YearMonth month=YearMonth.from(now).minusMonths(i);
      peak=Math.max(peak,values[i]=Insights.sum(map,month.atDay(1),month.atEndOfMonth()));
    }
    for(int i=11;i>=0;i--){
      LinearLayout row=m.box(true);
      row.addView(m.label(YearMonth.from(now).minusMonths(i).toString(),12,m.muted,false),m.dp(65),-2);
      ProgressBar bar=new ProgressBar(m,null,android.R.attr.progressBarStyleHorizontal);
      bar.setProgressTintList(android.content.res.ColorStateList.valueOf(m.mint));
      bar.setProgress((int)(100.0*values[i]/peak));
      row.addView(bar,new LinearLayout.LayoutParams(0,m.dp(19),1));
      TextView n=m.label(dur(values[i]),12,m.ink,true); n.setGravity(Gravity.END);
      row.addView(n,m.dp(96),-2); m.add(body,row,4);
    }
    title(t("Koleksiyon","Collection"));
    note(s.games.size()+t(" oyun   ·   "," games   ·   ")+unplayed+t(" hiç oynanmadı"," unplayed"));
    Market.collection(this);
    goals();
  }
  void offers(){
    m.add(body,m.btn(t("Ücretsiz oyunları kontrol et","Check free games"),true,()->Deals.show(m)),8);
    Market.watch(this);
    title(t("Kazandıklarım","My giveaways"));
    ArrayList<JSONObject> wins=new ArrayList<>();long saved=0;int month=0;
    for(Map.Entry<String,?> e:p.getAll().entrySet()) if(e.getKey().startsWith("won.")) {
      try{
        JSONObject o=new JSONObject((String)e.getValue());
        o.put("id",Integer.parseInt(e.getKey().substring(4)));
        saved+=o.getInt("value");
        if(YearMonth.from(Instant.ofEpochMilli(o.getLong("at")).atZone(ZoneId.systemDefault())).equals(YearMonth.now()))month++;
        wins.add(o);
      } catch(Exception ignored){}
    }
    hero(wins.size()+t(" oyun   ·   Bu ay "," games   ·   This month ")+month,Insights.money(saved));
    note(t("Tahmini tasarruf. Fırsattan açtığın ve 24 saat içinde Steam kimliğiyle kütüphanede yeni görülen oyunlar. Ödeme doğrulanamaz.",
       "Estimated savings for newly owned games matched by Steam ID within 24 hours of a deal visit. Payment cannot be verified."));
    wins.sort((a,b)->Long.compare(b.optLong("at"),a.optLong("at")));
    for(JSONObject o:wins) {
      for(Session.Game g:s.games) if(g.id==o.optInt("id")){
        ImageView cover=new ImageView(m); Artwork.attach(cover,g); body.addView(cover,-1,m.dp(114));break;
      }
      TextView row=card(o.optString("name")+"\n"+date(o.optLong("at"))+"   ·   "+Insights.money(o.optLong("value")));
      row.setOnLongClickListener(v->{new AlertDialog.Builder(m).setTitle(t("Arşivden sil?","Remove from archive?"))
        .setPositiveButton(t("Sil","Remove"),(x,w)->{p.edit().remove("won."+o.optInt("id")).apply();m.go(2);})
        .setNegativeButton(t("Vazgeç","Cancel"),null).show();return true;});
    }
  }
  void profile(){
    hero("ReqaL  /  Steam Manager",s.user);
    button(t("Hesap ve bağlantı","Account and connection"),()->new AlertDialog.Builder(m)
        .setTitle(s.user).setMessage(L.status(s.status)+"\n"+L.status(s.reason()))
        .setPositiveButton(t("Tamam","OK"),null).show());
    title(t("Para Geldi bildirimi","Para Geldi notification"));
    boolean alerts=MoneyAlert.enabled(m);
    Switch money=new Switch(m);
    money.setMinHeight(m.dp(48));
    money.setText(t("75 dakikada bir bildirim","Notify every 75 minutes"));
    money.setChecked(alerts);
    m.add(body,money,8);
    TextView remaining=m.label("",14,m.muted,false);
    m.add(body,remaining,4);
    Runnable moneyCountdown=new Runnable(){ public void run(){
      if(!valid() || remaining.getParent()==null) return;
      long left=MoneyAlert.next(m)-System.currentTimeMillis();
      if(!MoneyAlert.enabled(m)) remaining.setText(t("Bildirimler kapalı","Notifications are off"));
      else if(left<=0) remaining.setText(t("Bildirim hazırlanıyor…","Notification due…"));
      else remaining.setText(t("Sonraki bildirime kalan: ","Next notification in: ")+
        String.format(Locale.US,"%02d:%02d",left/3600000,(left/60000)%60));
      if(MoneyAlert.enabled(m)) m.h.postDelayed(this,1000);
    }};
    money.setOnCheckedChangeListener((v,on)->{
      if(on && android.os.Build.VERSION.SDK_INT>=33 &&
          m.checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0) {
        v.setChecked(false);
        m.requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},4);
        return;
      }
      MoneyAlert.setEnabled(m,on);
      m.h.removeCallbacks(moneyCountdown);
      m.h.post(moneyCountdown);
    });
    moneyCountdown.run();
    button(t("Bildirimi önizle","Preview notification"),()->MoneyAlert.preview(m));
    title(t("Görünüm","Appearance"));
    button(t("Tema ve vurgu rengi","Theme and accent"),()->new AlertDialog.Builder(m)
      .setItems(new String[]{t("Gece  /  Nane","Night  /  Mint"),"AMOLED  /  Mint",t("Gece  /  Buz","Night  /  Ice"),t("AMOLED  /  Amber","AMOLED  /  Amber")},
        (d,i)->{m.prefs().edit().putInt("theme",i).apply();m.recreate();}).show());
    Switch compact=new Switch(m);compact.setMinHeight(m.dp(48));
    compact.setText(t("Kompakt liste","Compact list"));compact.setChecked(p.getBoolean("compact",false));
    compact.setOnCheckedChangeListener((v,b)->p.edit().putBoolean("compact",b).apply());m.add(body,compact,8);
    title(t("Güvenlik ve veriler","Security and data"));
    button(m.prefs().getBoolean("lock",false)?t("Uygulama kilidini kapat","Disable app lock"):t("Biyometrik kilidi aç","Enable app lock"),()->m.authenticate(true));
    note(t("Biyometri veya cihaz kilidi. Arka plan bağlantısı devam eder.","Biometrics or device credential. The background connection stays active."));
    button(t("Şifreli yedek oluştur","Export encrypted backup"),()->m.backup.pick(true));
    button(t("Yedeği geri yükle","Restore backup"),()->m.backup.pick(false));
    title("ReqaL   /   1.0.0");
    button(t("Güncellemeleri kontrol et","Check for updates"),()->Updater.check(m));
    button(t("Çıkış yap","Sign out"),()->m.logout(s));
  }
}
