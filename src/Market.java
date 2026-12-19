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
import static com.reqal.manager.L.t;

public final class Market extends JobService {
  static final int JOB=991;
  static final ExecutorService pool=Executors.newFixedThreadPool(2);
  static final OkHttpClient client=new OkHttpClient.Builder().followRedirects(false).callTimeout(12,TimeUnit.SECONDS).build();
  static SharedPreferences prices(Context c){return c.getSharedPreferences("market",0);}
  static JSONObject read(SharedPreferences p,int id){
    try{return new JSONObject(p.getString("item."+id,"{}"));} catch(Exception ex){return new JSONObject();}
  }
  static synchronized boolean fetch(Context c,int id, long age) throws Exception {
    SharedPreferences p=prices(c);
    JSONObject prior=read(p,id);
    long now=System.currentTimeMillis();
    if(now-prior.optLong("time")<age && prior.has("price")) return true;
    String url="https://store.steampowered.com/api/appdetails?cc=tr&l=english&appids="+id;
    try(Response response=client.newCall(new Request.Builder().url(url).build()).execute()){
      if(response.code()==429 || response.code()==403) throw new java.io.IOException();
      if(response.code()!=200 || response.body()==null || response.body().source().request(2097153)) return false;
      JSONObject data=new JSONObject(response.body().string()).getJSONObject(""+id).optJSONObject("data");
      if(data==null || data.optInt("steam_appid")!=id) return false;
      JSONObject quote=data.optJSONObject("price_overview");
      boolean free=data.optBoolean("is_free");
      if(!free && (quote==null || !"USD".equals(quote.optString("currency"))))return false;
      int price=free?0:quote.optInt("final",-1);
      if(price<0) return false;
      JSONArray genres=data.optJSONArray("genres");
      String genre=genres!=null&&genres.length()>0?genres.getJSONObject(0).optString("description"):"";
      JSONObject o=new JSONObject().put("price",price).put("time",now).put("free",free)
        .put("low",Math.min(price,prior.optInt("low",price))).put("genre",genre)
        .put("name",data.getString("name")).put("percent",free?0:quote.optInt("discount_percent"))
        .put("end",quote==null?0:quote.optLong("discount_expiration"));
      p.edit().putString("item."+id,o.toString()).apply();
      return true;
    }
  }
  static void collection(Hub h){
    Main m=h.m;
    SharedPreferences p=prices(m);
    int known=0,free=0;
    long sum=0,low=0;
    TreeMap<String,Integer> genres=new TreeMap<>();
    List<String> lines=new ArrayList<>();
    for(Session.Game g:h.snapshot){
      JSONObject o=read(p,g.id);
      if(!o.has("price"))continue;
      int price=o.optInt("price");
      known++;sum+=price;low+=o.optInt("low");
      if(o.optBoolean("free"))free++;
      String genre=o.optString("genre");
      if(!genre.isEmpty()) genres.put(genre,genres.getOrDefault(genre,0)+1);
      lines.add(g.name+"   ·   "+Insights.money(price)+(g.minutes>0?"   ·   "+Insights.money(Math.round(price*60.0/g.minutes))+t("/sa","/h"):""));
    }
    h.card(t("Son fiyatlar   ","Last prices   ")+Insights.money(sum)+t("\nGözlenen dipler   ","\nObserved lows   ")+Insights.money(low)+
      "\n"+known+"/"+h.snapshot.size()+t(" fiyat   ·   Ücretsiz "," priced   ·   Free ")+free+t("   ·   Ücretli ","   ·   Paid ")+(known-free));
    h.note(t("Türkiye mağazası · USD. Satın alma tutarı değildir. Eksik veriler toplama girmez. Tarama yalnızca oyun numaralarını Steam’e gönderir.",
        "Türkiye store · USD. Estimates exclude missing prices. Scan sends game IDs to Steam, without account details."));
    StringBuilder summary=new StringBuilder();
    for(String genre:genres.keySet())summary.append(genre).append("  ").append(genres.get(genre)).append("    ");
    if(!genres.isEmpty())h.note(summary.toString());
    if(!lines.isEmpty())h.button(t("Oyun ve saat başı fiyat","Prices and cost per hour"),()->new AlertDialog.Builder(m)
        .setTitle(t("Son mağaza fiyatları","Last store prices")).setItems(lines.toArray(new String[0]),null).show());
    TextView scan=m.btn(t("Fiyatları tara","Scan prices"),false,()->{});
    m.add(h.body,scan,8);
    scan.setOnClickListener(v->{
      scan.setEnabled(false);
      pool.execute(()->{
        int count=0; boolean paused=false;
        for(Session.Game game:h.snapshot){
          if(m.hub!=h || m.isDestroyed())return;
          try{
            if(System.currentTimeMillis()-read(p,game.id).optLong("time")>86400000L)Thread.sleep(1800);
            fetch(m,game.id,86400000L);
          }catch(Exception e){paused=true;break;}
          int i=++count;
          m.runOnUiThread(()->scan.setText(i+" / "+h.snapshot.size()));
        }
        boolean failed=paused;
        m.runOnUiThread(()->{if(h.valid()){
          if(failed)Toast.makeText(m,t("Tarama durdu. Kaydedilen fiyatlar korundu.","Scan paused. Saved prices kept."),1).show();
          m.go(3);
        }});
      });
    });
  }
  static void watch(Hub h) {
    Main m=h.m;
    SharedPreferences p=prices(m);
    h.title(t("Fiyat alarmları","Price alerts"));
    h.note(t("Bu cihazda takip · Türkiye / USD · 6 saatte bir. En düşük değer, takibe başladığından beri gözlenen fiyattır.",
        "Device watchlist · Türkiye / USD · Every 6 hours. Lows cover observed prices only."));
    h.button(t("+  Oyun ekle","+  Add game"),()->edit(h,0));
    h.button(t("Steam istek listem","Steam wishlist"),()->wishlist(h));
    for(String key:p.getAll().keySet())if(key.startsWith("watch.")){
      int id=Integer.parseInt(key.substring(6));
      JSONObject o=read(p,id);
      String title=o.optString("name","AppID "+id);
      String info=title+"   ↗\n"+t("Hedef ","Target ")+Insights.money(p.getInt(key,0));
      if(o.has("price")){
        info+="   ·   "+Insights.money(o.optInt("price"))+"   −"+o.optInt("percent")+"%\n"+t("En düşük ","Low ")+Insights.money(o.optInt("low"))+"   ·   "+h.date(o.optLong("time"));
        if(o.optLong("end")>0)info+=t("\nBitiş ","\nEnds ")+h.date(o.optLong("end")*1000L);
      }else info+=t("\nFiyat bekleniyor","\nPrice pending");
      h.card(info).setOnClickListener(v->new AlertDialog.Builder(m).setTitle(title)
         .setItems(new String[]{t("Steam’de aç","Open Steam"),t("Alarmı kaldır","Remove alert")},(d,i)->{
           if(i==0){try{m.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://store.steampowered.com/app/"+id+"/")));}catch(Exception ignored){}}
           else {p.edit().remove(key).remove("prior."+id).apply();m.go(2);}
         }).show());
    }
  }
  static void edit(Hub h,int selected){
    Main m=h.m;
    SharedPreferences p=prices(m);

      LinearLayout b=m.box(false);
      EditText app=m.field(t("Steam bağlantısı veya AppID","Steam URL or AppID"),false);
      EditText price=m.field(t("Hedef USD · 0 = ücretsiz","USD target · 0 = free"),false);
      if(selected>0)app.setText(""+selected);
      price.setInputType(8194);
      m.add(b,app,4);m.add(b,price,8);
      AlertDialog d=new AlertDialog.Builder(m).setTitle(t("Fiyat alarmı","Price alert")).setView(b)
          .setPositiveButton(t("Kaydet","Save"),null).setNegativeButton(t("Vazgeç","Cancel"),null).show();
      d.getButton(-1).setOnClickListener(v->{
        String input=app.getText().toString().trim(),page=Offer.steamPage(input);
        if(!page.isEmpty()) input=page.split("/")[4];
        if(!input.matches("[1-9][0-9]{0,8}")){app.setError("AppID");return;}
        int id=Integer.parseInt(input),target=Insights.cents(price.getText().toString());
        if(target<0){price.setError("USD");return;}
        p.edit().putInt("watch."+id,target).remove("prior."+id).apply();
        m.getSystemService(JobScheduler.class).schedule(new JobInfo.Builder(JOB,new ComponentName(m,Market.class))
          .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).setPeriodic(21600000L).build());
        d.dismiss();m.go(2);
        pool.execute(()->{try{check(m.getApplicationContext(),id);}catch(Exception ignored){}
          m.runOnUiThread(()->{if(m.page==2 && m.unlocked && !m.isFinishing() && !m.isDestroyed())m.go(2);});});
      });
    
  }
  static void wishlist(Hub h) {
    Main m=h.m;
    Toast.makeText(m,t("Herkese açık liste kontrol ediliyor…","Checking public wishlist…"),0).show();
    pool.execute(()->{
      try(Response r=client.newCall(new Request.Builder().url(
          "https://api.steampowered.com/IWishlistService/GetWishlist/v1/?steamid="+h.owner).build()).execute()){
        if(!r.isSuccessful() || r.body()==null || r.body().source().request(2097153))throw new java.io.IOException();
        JSONArray items=new JSONObject(r.body().string()).getJSONObject("response").getJSONArray("items");
        ArrayList<Integer> ids=new ArrayList<>();
        ArrayList<String> names=new ArrayList<>();
        SharedPreferences p=prices(m);
        for(int i=0;i<items.length();i++) {
          int id=items.getJSONObject(i).optInt("appid");
          if(id>0){ids.add(id);names.add(read(p,id).optString("name","AppID "+id));}
        }
        if(ids.isEmpty())throw new java.io.IOException();
        m.runOnUiThread(()->{
          if(!h.valid())return;
          new AlertDialog.Builder(m).setTitle(t("Alarm için oyun seç","Select a game for an alert"))
              .setItems(names.toArray(new String[0]),(d,i)->edit(h,ids.get(i)))
              .setNegativeButton(t("Kapat","Close"),null).show();
        });
      }catch(Exception ex){
        m.runOnUiThread(()->{if(h.valid())Toast.makeText(m,t("Liste boş, gizli veya erişilemiyor. Oyun bağlantısını ekleyebilirsin.",
            "List empty, private or unavailable. You can add a store link instead."),1).show();});
      }
    });
  }
  static void check(Context c,int id)throws Exception {
    if(!fetch(c,id,900000L))return;
    SharedPreferences p=prices(c);
    int target=p.getInt("watch."+id,-1);
    if(target<0)return;
    JSONObject o=read(p,id);int price=o.getInt("price");
    if(Insights.crossed(p.getInt("prior."+id,-1),price,target))
       Journal.alert(c,"price",id,o.getString("name"),"Steam   ·   "+Insights.money(price));
    p.edit().putInt("prior."+id,price).apply();
  }
  Future<?> task;
  public boolean onStartJob(JobParameters params){
    task=pool.submit(()->{
      boolean retry=false;int count=0;
      try{
        for(String key:prices(this).getAll().keySet())if(key.startsWith("watch.")){
          count++;check(this,Integer.parseInt(key.substring(6)));Thread.sleep(1800);
        }
      }catch(InterruptedException ex){return;}catch(Exception ex){retry=true;}
      jobFinished(params,retry);
      if(count==0 && !retry)getSystemService(JobScheduler.class).cancel(JOB);
    });return true;
  }
  public boolean onStopJob(JobParameters p){if(task!=null)task.cancel(true);return true;}
}
