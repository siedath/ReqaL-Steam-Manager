package com.reqal.manager;

import java.time.*;
import java.util.*;

final class Insights {
  static long sum(Map<String,?> data,LocalDate start,LocalDate end) {
    long total=0;
    for(LocalDate d=start;!d.isAfter(end);d=d.plusDays(1)) {
      Object val=data.get(Timeline.key(d));
      if(val instanceof Long) total+=(Long)val;
    }
    return total;
  }
  static String money(long cents) {
    return String.format(Locale.US,"$%,d.%02d",cents/100,cents%100);
  }
  static int cents(String input) {
    String value=input.trim().replace(',','.').replaceFirst("^[$]","");
    if(!value.matches("[0-9]{1,6}([.][0-9]{1,2})?")) return -1;
    return new java.math.BigDecimal(value).movePointRight(2).intValueExact();
  }
  static boolean crossed(int before,int current,int target) {
    return current>=0 && current<=target && (before<0 || before>target || current==0 && before>0);
  }
  static boolean archive(boolean previouslyOwned,boolean nowOwned,long start,long now) {
    return !previouslyOwned && nowOwned && start>0 && now>=start && now-start<86400000L;
  }
  static boolean newer(String version,String installed) {
    if(!version.matches("[0-9]{1,6}([.][0-9]{1,6}){2}")) return false;
    String[] x=version.split("[.]"),y=installed.split("[.]");
    for(int i=0;i<3;i++) {
      int d=Integer.parseInt(x[i])-Integer.parseInt(y[i]);
      if(d!=0) return d>0;
    }
    return false;
  }
  static String eta(long remaining,long week) {
    if(remaining<=0) return L.t("Tamamlandı","Complete");
    if(week<60000) return L.t("Geçmiş bekleniyor","Waiting for history");
    long days=(long)Math.ceil(remaining*420000.0/week);
    return "~ "+days+L.t(" gün"," days");
  }
}
