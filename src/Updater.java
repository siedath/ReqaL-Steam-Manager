package com.reqal.manager;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.provider.Settings;
import android.widget.Toast;
import java.io.*;
import java.util.concurrent.*;
import okhttp3.*;
import org.json.*;
import static com.reqal.manager.L.t;

final class Updater {
  static final String repo="siedath/ReqaL-Steam-Manager";
  static final ExecutorService pool=Executors.newSingleThreadExecutor();
  static final OkHttpClient client=new OkHttpClient.Builder().followRedirects(false).callTimeout(40,TimeUnit.SECONDS).build();
  static void note(Main m,String msg){m.runOnUiThread(()->Toast.makeText(m,msg,1).show());}
  static void check(Main m){
    note(m,t("Sürümler kontrol ediliyor…","Checking releases…"));
    pool.execute(()->{
      try(Response r=client.newCall(new Request.Builder().url("https://api.github.com/repos/"+repo+"/releases/latest").build()).execute()){
        if(!r.isSuccessful()||r.body()==null||r.body().source().request(524289))throw new IOException();
        JSONObject data=new JSONObject(r.body().string());
        String tag=data.getString("tag_name"),version=tag.replaceFirst("^v","");
        if(!Insights.newer(version,"1.0.0")){note(m,t("Daha yeni kararlı sürüm yok.","No newer stable release."));return;}
        String filename="ReqaL-Steam-Manager-"+version+".apk";
        String url="https://github.com/"+repo+"/releases/download/"+tag+"/"+filename;
        JSONArray assets=data.getJSONArray("assets");
        boolean found=false;
        for(int i=0;i<assets.length();i++)if(url.equals(assets.getJSONObject(i).optString("browser_download_url")))found=true;
        if(!found)throw new IOException();
        String body=data.optString("body");
        m.runOnUiThread(()->{
          if(m.isDestroyed() || m.isFinishing() || !m.unlocked)return;
          new AlertDialog.Builder(m).setTitle("ReqaL "+version).setMessage(body.substring(0,Math.min(2500,body.length())))
            .setNegativeButton(t("Kapat","Close"),null)
            .setPositiveButton(t("İndir ve doğrula","Download and verify"),(d,w)->pool.execute(()->download(m,url,version))).show();
        });
      }catch(Exception ex){note(m,t("Güncelleme bilgisi alınamadı.","Could not retrieve update."));}
    });
  }
  static void download(Main m,String url,String version){
    File tmp=new File(m.getCacheDir(),"download.part.apk"),file=new File(m.getCacheDir(),"verified.apk");
    try{
      for(int i=0;i<4;i++){
        HttpUrl u=HttpUrl.get(url);
        if(!u.isHttps()||!(u.host().equals("github.com")||u.host().equals("release-assets.githubusercontent.com")||u.host().equals("objects.githubusercontent.com"))) throw new IOException();
        try(Response r=client.newCall(new Request.Builder().url(u).build()).execute()){
          if(r.isRedirect()){url=r.header("Location");continue;}
          if(r.code()!=200||r.body()==null)throw new IOException();
          try(FileOutputStream out=new FileOutputStream(tmp)){
            InputStream in=r.body().byteStream();byte[] block=new byte[8192];int count=0;
            for(int n;(n=in.read(block))!=-1;){count+=n;if(count>32000000)throw new IOException();out.write(block,0,n);}
          }
          PackageManager pm=m.getPackageManager();
          int flags=PackageManager.GET_SIGNING_CERTIFICATES;
          PackageInfo fresh=pm.getPackageArchiveInfo(tmp.getPath(),flags),current=pm.getPackageInfo(m.getPackageName(),flags);
          if(fresh==null||!m.getPackageName().equals(fresh.packageName)||!version.equals(fresh.versionName)
              || fresh.getLongVersionCode()<=current.getLongVersionCode() || fresh.signingInfo==null
              || !java.util.Arrays.equals(current.signingInfo.getApkContentsSigners(),fresh.signingInfo.getApkContentsSigners())
              || !tmp.renameTo(file))throw new IOException();
          m.runOnUiThread(()->{
            if(m.isDestroyed()||m.isFinishing()||!m.unlocked)return;
            try{
              if(!pm.canRequestPackageInstalls()){
                note(m,t("İzin verdikten sonra güncellemeyi yeniden seç.","Allow installation, then select the update again."));
                m.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+m.getPackageName())));
              }else m.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(UpdateFile.URI,"application/vnd.android.package-archive")
                  .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
            }catch(Exception e){note(m,t("Kurulum açılamadı.","Installer unavailable."));}
          });
          return;
        }
      }
      throw new IOException();
    }catch(Exception ex){note(m,t("APK indirilemedi veya doğrulanamadı.","Download or signature check failed."));}
    finally{tmp.delete();}
  }
}
