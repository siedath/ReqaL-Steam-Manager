"""Run the production transition methods using a fake clock, socket and preference store."""
from pathlib import Path
import subprocess,tempfile,os
src=Path('src/Session.java').read_text()
def part(a,b):
 i=src.index(a)
 return src[i:src.index(b,i)]
code="""package com.reqal.manager;
import java.util.*;
import com.reqal.manager.Wire.Fields;
class Sim {
static class SystemClock {static long now=5000;static long elapsedRealtime(){return now;}}
static class WebSocket {void cancel(){}}
static class Store extends HashMap<String,Long>{
 Store edit(){return this;} Store remove(String k){super.remove(k);return this;}
 Store putLong(String k,long v){put(k,v);return this;}
 Store putInt(String k,int v){return putLong(k,v);} void commit(){}
}
Store data=new Store(); Store state(){return data;}
static class Worker{
 Map<Runnable,Long> q=new LinkedHashMap<>();
 void postDelayed(Runnable r,long ms){q.put(r,ms);}
 boolean hasCallbacks(Runnable r){return q.containsKey(r);}
 void removeCallbacks(Runnable r){q.remove(r);}
 void run(long d){for(Runnable r:new ArrayList<>(q.keySet()))if(q.containsKey(r)&&q.get(r)==d){q.remove(r);r.run();}}
}
Worker worker=new Worker();
boolean ended,ready=true,blocked,loading,form,restoring,power,saved=true,remember=true;
int guard,attempt,sid,retries,wanted,connections,starts,loads;
long round,steam=11,keyJob,begin,verify,list,poll,lastRepair,lastQuery;
int missed;byte[] request;
String ticket="fixture",presence="",waiting="wait";
Game active;
Progress progress;
WebSocket ws=new WebSocket();
List<Game> games=new ArrayList<>();
static class History {void down(){}} History journal=new History();
void conflict(){} void measure(boolean matched){}
void end(String s){ended=true;}void record(String s){}void awake(boolean b){power=b;}
void show(String s){} void load(){loads++;} void connect(){connections++;}
void checkPresence(){} void checkLater(Game g,long a,long b){}
Wire header(){return new Wire();}
void send(int n,Wire h,Wire b){if(n==742&&b.size()>0)starts++;}
""" +part('  static class Game','  static final OkHttpClient')+part('  void select(', '  static volatile String last')+part('  void retry(String','  void restoreLogin')+part('  void pauseForOtherDevice','  void end(String')+"""
void receive(int type,byte[] bytes){
"""+part('    if (type == 757)','    if (type == 751')+"""
}
void block(int n){receive(9600,new Wire().num(2,n).toByteArray());}
static void check(boolean b){if(!b)throw new AssertionError();}
void test(){
 Game g=new Game(new Fields(new Wire().num(1,730).str(2,"CS2").toByteArray()));
 games.add(g);play(g);
 check(starts==1 && power && data.get("game")==730);
 SystemClock.now+=12500;
 receive(757,new Wire().num(1,3).toByteArray());
 check(!power && active==null && wanted==730 && !ended);
 for(int i=0;i<1000;i++){
  worker.run(Recovery.delay(i)*1000L);check(connections==i+1 && !ended);
  retry("offline");
 }
 check(worker.q.get(reconnect)==60000);
 networkAvailable(); networkAvailable();
 check(worker.q.get(reconnect)==1000);worker.run(1000);check(connections==1001);
 networkAvailable();check(!worker.hasCallbacks(reconnect));
 check(Recovery.restore(data.get("owner"),12,730)==0);
 check(Recovery.restore(data.get("owner"),11,730)==730);
 SystemClock.now+=600000;ready=true;steam=11;ws=new WebSocket();check(games.isEmpty());games=new ArrayList<>();resumeWhenReady();worker.run(30000);check(loads==1);
 games.add(g);resumeWhenReady();block(1);worker.run(1800);check(starts==1);
 block(0);resumeWhenReady();worker.run(1800);check(starts==2 && active==g && power);
 SystemClock.now+=7500;check(progress.seconds(SystemClock.now)==20);
 block(1);check(active==null && wanted==730 && !power);
 block(0);play(null);worker.run(1800);check(starts==2 && wanted==0 && data.get("game")==null);
 play(g);play(null);check(!power && active==null && wanted==0);
 play(g);check(progress.seconds(SystemClock.now)==0);
 block(1);block(0);games.clear();worker.run(1800);check(active==null);
 games.add(g);resumeWhenReady();worker.run(1800);check(active==g);
 long before=progress.seconds(SystemClock.now);
 for (int minute=1;minute<=7*24*60;minute++) {
   SystemClock.now+=60000;
   worker.run(60000);
   check(active==g && wanted==730 && power && !ended && worker.hasCallbacks(periodic));
   check(progress.seconds(SystemClock.now)==before+minute*60L);
 }
 play(null);worker.run(60000);networkAvailable();
 check(!power && active==null && wanted==0 && !worker.hasCallbacks(periodic));
 System.out.println("PASS seven simulated days, network return and explicit stop");
 play(g);
 disconnect();check(ended && data.get("game")==null);
 check(!Recovery.temporary(5)&&!Recovery.temporary(34)&&!Recovery.temporary(84));
 System.out.println("PASS 1000 retries, account binding, delayed library, block/resume, duplicate callbacks, stop, disconnect, terminal errors");
}
public static void main(String[] args){new Sim().test();}
}
"""
with tempfile.TemporaryDirectory() as d:
 p=Path(d)/'Sim.java';p.write_text(code)
 compiler=['javac','-source','8','-target','8'] if os.getenv('REQAL_COMPILER')=='javac' else ['java','-jar','tools/ecj.jar','-1.8']
 subprocess.run(compiler+['-proc:none','-nowarn','-encoding','UTF-8','-cp','classes','-d',d,str(p)],check=True)
 subprocess.run(['java','-cp',d+':classes','com.reqal.manager.Sim'],check=True)
