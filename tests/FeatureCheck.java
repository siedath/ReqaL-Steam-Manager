package com.reqal.manager;

public class FeatureCheck {
  static void check(boolean ok) { if (!ok) throw new AssertionError(); }
  public static void main(String[] args) {
    java.time.ZoneId zone = java.time.ZoneId.of("Europe/Istanbul");
    java.time.Instant now = java.time.Instant.parse("2026-12-18T21:00:08Z");
    check(Timeline.todayMillis(now,zone,60000)==8000);
    check(Timeline.todayMillis(now,zone,3000)==3000);
    check(Timeline.duration(59000,false).equals("59 sn"));
    check(Timeline.duration(3600000,true).equals("1 h 0 min"));
    java.util.Set<Integer> ids=java.util.Collections.singleton(730);
    java.util.Map<String,Integer> names=new java.util.HashMap<>();
    names.put("test",1);
    String store="https://store.steampowered.com/app/";
    check(Offer.owned(store+"730/","Other",ids,names)==Offer.Match.ID);
    check(Offer.owned(store+"731/","Test",ids,names)==Offer.Match.NONE);
    check(Offer.owned(""," TEST ",ids,names)==Offer.Match.TITLE);
    check(Offer.owned("","Test Deluxe",ids,names)==Offer.Match.NONE);
    names.put("test",2);
    check(Offer.owned("","Test",ids,names)==Offer.Match.NONE);
    check(Offer.owned(store+"730/","Test",java.util.Collections.emptySet(),names)==Offer.Match.NONE);
    System.out.println("PASS ownership: exact ID, mismatched ID, title, edition, ambiguity and account change");
    Meter m = new Meter();
    check(m.sample(500,true)==0);
    check(m.sample(60500,true)==60000);
    check(m.sample(61500,false)==1000);
    check(m.sample(62000,false)==0);
    check(m.sample(900000,true)==0);
    check(m.sample(1900000,false)==90000);
    check(m.sample(1900000,true)==0);
    check(m.sample(5,false)==0);
    check(Meter.format(125,false).equals("2 sa 5 dk"));
    check(Meter.format(0,true).equals("0 h 0 min"));
    check(Meter.format(-1,true).equals("—"));
    String game="Example (Steam) Giveaway";
    check(Offer.title(game,"Keep it forever!","$10.00").equals("Example"));
    for (String word : new String[]{"DLC","free weekend","demo","Steam key","trial","beta"})
      check(Offer.title(game,word+" free to keep","$10").isEmpty());
    check(Offer.title(game,"Play this weekend","$10").isEmpty());
    check(Offer.title(game,"Free to keep","$0.00").isEmpty());
    check(Offer.title(game,"Free to keep","N/A").isEmpty());
    String base="https://store.steampowered.com";
    check(Offer.steamPage(base+"/app/100/Test/?ref=example").equals(base+"/app/100/"));
    for (String url : new String[]{null,base+".example.org/app/1",base+"@example.org/app/1",
        "http://store.steampowered.com/app/1",base+"/app/1x",base+"/checkout"})
      check(Offer.steamPage(url).isEmpty());
    System.out.println("PASS session intervals, stale status cap, durations, giveaway filters and store URLs");
  }
}
