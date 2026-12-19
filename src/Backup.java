package com.reqal.manager;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.widget.*;
import java.util.*;
import java.io.*;
import org.json.*;
import static com.reqal.manager.L.t;
import static java.nio.charset.StandardCharsets.UTF_8;

final class Backup {
  final Main m;
  boolean picking,export;
  long owner;
  Uri uri;
  Backup(Main m){this.m=m;}
  void pick(boolean write){
    owner=m.hub.owner;export=write;
    if(!write && (m.hub.s.active!=null || m.hub.s.wanted>0)){
      say(t("Önce oturumu durdur.","Stop the current session first."));return;
    }
    Intent i=new Intent(write?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT)
       .addCategory(Intent.CATEGORY_OPENABLE).setType(write?"application/octet-stream":"*/*");
    if(write)i.putExtra(Intent.EXTRA_TITLE,"ReqaL-backup.rql");
    picking=true;
    try{m.startActivityForResult(i,712);}catch(ActivityNotFoundException ex){picking=false;say(t("Dosya seçici bulunamadı.","File picker unavailable."));}
  }
  void result(int code,int result,Intent data) {
    if(code!=712)return;
    picking=false;
    if(result==Activity.RESULT_OK && data!=null && data.getData()!=null && "content".equals(data.getData().getScheme()))uri=data.getData();
  }
  void say(String msg){Toast.makeText(m,msg,1).show();}
  void resume(){
    if(uri==null)return;
    Uri file=uri;uri=null;
    long account=owner;boolean write=export;
    Session s=Session.live;
    if(s==null || s.steam!=account || !s.ready)return;
    SharedPreferences p=m.getSharedPreferences("shelf"+account,0);
    EditText pass=m.field(t("Yedek parolası · 10+ karakter","Backup password · 10+ characters"),true);
    AlertDialog d=new AlertDialog.Builder(m).setTitle(write?t("Yedek oluştur","Create backup"):t("Yedeği birleştir","Merge backup"))
        .setMessage(write?t("Süreler, hedefler, arşiv ve favoriler. Giriş bilgileri hariç. Parola kurtarılamaz.",
          "Times, goals, archive and favorites. No sign-in details. Password cannot be recovered."):
          t("Aktif hesaba eklenir. Sürelerden büyük olan korunur. Çakışan ayarlar ve hedefler yedekten alınır.",
          "Merge into this account. Keep larger durations and use saved settings and goals."))
        .setView(pass).setPositiveButton(t("Devam","Continue"),null).setNegativeButton(t("Vazgeç","Cancel"),null).show();
    d.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
    d.getButton(-1).setOnClickListener(v->{
      if(pass.length()<10){pass.setError("10+");return;}
      char[] pw=new char[pass.length()]; pass.getText().getChars(0,pw.length,pw,0);pass.setText("");d.dismiss();
      new Thread(()->{
        try{
          if(write){
            JSONObject values=new JSONObject();
            for(Map.Entry<String,?> e:p.getAll().entrySet())if(BackupCodec.allowed(e.getKey()))values.put(e.getKey(),e.getValue());
            byte[] bytes=BackupCodec.crypt(true,pw,values.toString().getBytes(UTF_8));
            try(OutputStream out=m.getContentResolver().openOutputStream(file,"wt")){out.write(bytes);}
          }else{
            byte[] bytes;
            try(InputStream in=m.getContentResolver().openInputStream(file)){bytes=BackupCodec.read(in);}
            JSONObject values=new JSONObject(new String(BackupCodec.crypt(false,pw,bytes),UTF_8));
            SharedPreferences.Editor e=p.edit();
            for(Iterator<String> it=values.keys();it.hasNext();){
              String k=it.next();if(!BackupCodec.allowed(k))throw new IOException();
              if(k.startsWith("p")&&!k.startsWith("played")||k.equals("compact")||k.equals("covers"))e.putBoolean(k,values.getBoolean(k));
              else if(k.startsWith("won.")){
                JSONObject win=new JSONObject(values.getString(k));
                if(win.getString("name").length()>200 || win.getInt("value")<0 || win.getLong("at")<=0)throw new IOException();
                e.putString(k,win.toString());
              }else if(k.equals("order")||k.startsWith("goal.")){
                int val=values.getInt(k);if(val<0||val>(k.equals("order")?2:60000000))throw new IOException();
                e.putInt(k,val);
                if(k.startsWith("goal."))e.remove("done."+k.substring(5));
              }else{
                long n=values.getLong(k);if(n<0||n>10000000000000L)throw new IOException();
                e.putLong(k,Math.max(p.getLong(k,0),n));
              }
            }
            if(!s.ready||s.ended||s.steam!=account||s.wanted!=0||!e.commit())throw new IOException();
          }
          m.runOnUiThread(()->say(t("İşlem tamamlandı.","Done.")));
        }catch(Exception ex){m.runOnUiThread(()->say(t("İşlem başarısız. Parola ve dosyayı kontrol et.","Failed. Check the file and password.")));}
        finally{Arrays.fill(pw,'\0');}
      },"ReqaL-backup").start();
    });
  }
}
