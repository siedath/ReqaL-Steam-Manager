package com.reqal.manager;
import java.util.*;
import java.time.*;
import java.io.*;
public final class ReleaseCheck {
  static void check(boolean v){if(!v)throw new AssertionError();}
  public static void main(String[] args)throws Exception{
    check(Insights.newer("1.10.0","1.9.2"));
    for(String s:new String[]{"1.0.0","0.10.2","1.2.3-alpha","../../2.0.0","1.2", "2.0.1/abc"})
      check(!Insights.newer(s,"1.0.0"));
    check(Insights.cents("$10.99")==1099 && Insights.cents("0,3")==30 && Insights.cents("0")==0);
    for(String s:new String[]{"NaN","2.001","-1","1e5","99999999"})check(Insights.cents(s)<0);
    check(Insights.crossed(1500,999,1000) && !Insights.crossed(900,800,1000));
    check(Insights.crossed(150,0,500) && !Insights.crossed(0,0,0));
    check(!Insights.archive(true,true,100,101) && Insights.archive(false,true,100,101));
    check(!Insights.archive(false,true,100,86400100) && !Insights.archive(false,false,100,101));
    LocalDate d=LocalDate.of(2024,2,29);
    Map<String,Long> data=new HashMap<>();
    for(int i=0;i<400;i++) data.put(Timeline.key(d.plusDays(i)),1000L);
    check(Insights.sum(data,d,d.plusDays(6))==7000);
    check(Insights.sum(data,d,d.plusDays(365))==366000);
    check(Insights.eta(60,3600000).startsWith("~ 7 "));
    for(String k:new String[]{"ticket","steam","password","owner","pass","guard","token","reason","username","vault","claim.730","p-1"})
      check(!BackupCodec.allowed(k));
    for(String k:new String[]{"p1","goal.730","ms","day.2024-02-29","dailyGame.31.2025-02-01","won.15","played.101"})
      check(BackupCodec.allowed(k));
    byte[] plain="synthetic-test-data".getBytes("UTF-8");
    String pw="synthetic test 42";
    byte[] enc=BackupCodec.crypt(true,pw.toCharArray(),plain);
    check(!Arrays.equals(enc,BackupCodec.crypt(true,pw.toCharArray(),plain)));
    check(Arrays.equals(plain,BackupCodec.crypt(false,pw.toCharArray(),enc)));
    try{BackupCodec.crypt(false,"wrong password".toCharArray(),enc);throw new AssertionError();}
    catch(javax.crypto.AEADBadTagException ok){}
    enc[enc.length-1]^=1;
    try{BackupCodec.crypt(false,pw.toCharArray(),enc);throw new AssertionError();}
    catch(javax.crypto.AEADBadTagException ok){}
    try{BackupCodec.read(new ByteArrayInputStream(new byte[BackupCodec.LIMIT+1]));throw new AssertionError();}
    catch(IOException ok){}
    System.out.println("PASS 1.0: versions, prices, archive eligibility, dates, goal ETA, backup whitelist, encryption, wrong password, tampering and size limits");
  }
}
