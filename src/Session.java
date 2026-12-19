package com.reqal.manager;

import android.app.*;
import android.content.*;
import android.os.*;
import com.reqal.manager.Wire.Fields;
import java.util.*;
import java.util.concurrent.TimeUnit;
import okhttp3.*;
import okio.ByteString;
import org.json.*;

public class Session extends Service {
  static volatile Session live;
  final Journal journal=new Journal();
  volatile boolean remember, saved, saveError;
  private String ticket = "";
  private long expected;
  private int retries;
  private boolean restoring;
  volatile int wanted;
  private PowerManager.WakeLock cpu;

  SharedPreferences state() {
    return getSharedPreferences("continuity", MODE_PRIVATE);
  }

  void record(String why) {
    String prior = state().getString("reason", "");
    String[] lines = prior.split("\n");
    StringBuilder history = new StringBuilder();
    for (int i = 0; i < Math.min(4, lines.length); i++)
      if (!lines[i].isEmpty() && !lines[i].endsWith(" · " + why))
        history.append("\n").append(lines[i]);
    state()
        .edit()
        .putString(
            "reason",
            new java.text.SimpleDateFormat("dd.MM HH:mm", Locale.US).format(new Date())
                + " · "
                + why
                + history.toString())
        .apply();
  }

  String reason() {
    return state().getString("reason", "Henüz kayıt yok");
  }

  synchronized void awake(boolean on) {
    if (on && !ended) {
      if (cpu == null) {
        cpu =
            getSystemService(PowerManager.class)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ReqaL:SteamHeartbeat");
        cpu.setReferenceCounted(false);
      }
      cpu.acquire(180000L);
    } else if (cpu != null && cpu.isHeld()) cpu.release();
  }

  void select(int id) {
    wanted = id;
    ++round;
    if (id == 0 || !saved) state().edit().remove("game").remove("owner").commit();
    else
      state()
          .edit()
          .putLong("chosen", System.currentTimeMillis())
          .putInt("game", id)
          .putLong("owner", steam)
          .commit();
  }

  void disconnect() {
    select(0);
    end("Bağlantı kesildi.");
  }

  void resumeWhenReady() {
    if (!ready || ended || blocked || active != null || wanted == 0) return;
    long token = round;
    for (Game game : games)
      if (game.id == wanted) {
        worker.postDelayed(
            () -> {
              if (!ended
                  && games.contains(game)
                  && Recovery.resume(wanted, game.id, ready, blocked, active != null, token, round))
                play(game);
            },
            1800);
        return;
      }
    retryList();
  }

  Runnable pendingList;

  void retryList() {
    if (wanted == 0 || ended || !ready || active != null || blocked) return;
    long token = round;
    if (pendingList != null) worker.removeCallbacks(pendingList);
    pendingList =
        () -> {
          if (token == round && active == null && wanted != 0 && ready && !blocked && !ended)
            load();
        };
    worker.postDelayed(pendingList, 30000);
  }

  static volatile String last = "";
  static volatile Runnable refresh;

  static class Game {
    int id, minutes;
    long recent;
    String icon;
    String name, searchKey;

    Game(Fields f) {
      id = (int) f.n(1);
      minutes =
          f.numbers.containsKey(4) && f.n(4) >= 0 && f.n(4) <= Integer.MAX_VALUE
              ? (int) f.n(4)
              : -1;
      name = f.s(2);
      searchKey = Search.key(name);
      recent = f.n(11);
      icon = f.s(5);
    }
  }

  static final OkHttpClient http =
      new OkHttpClient.Builder().pingInterval(20, TimeUnit.SECONDS).followRedirects(false).build();
  volatile List<Game> games = Collections.emptyList();
  volatile String status = "";
  volatile boolean form;
  volatile int guard;
  long keyJob, owner;
  volatile long verify;
  String user = "";
  byte[] secret;

  void clearSecret() {
    if (secret != null) Arrays.fill(secret, (byte) 0);
    secret = null;
  }

  void login(String name, byte[] value, boolean keep) {
    if (!form || ended) {
      Arrays.fill(value, (byte) 0);
      return;
    }
    form = false;
    user = name;
    remember = keep;
    secret = value;
    show("Steam anahtarı alınıyor…");
    keyJob = rpc("Authentication.GetPasswordRSAPublicKey#1", new Wire().str(1, name));
    worker.postDelayed(
        () -> {
          if (secret != null && !ended) end("Steam yanıt vermedi. Yeniden dene.");
        },
        20000);
  }

  void confirm(String code) {
    if (ended || ready || verify != 0 || (guard != 2 && guard != 3)) return;
    verify =
        rpc(
            "Authentication.UpdateAuthSessionWithSteamGuardCode#1",
            Auth.code(client, owner, guard, code));
    show("Kod doğrulanıyor…");
  }

  volatile boolean ready, blocked, ended;
  volatile Game active;
  volatile Progress progress;
  long lastQuery;
  volatile long lastSync;
  volatile boolean loading;
  HandlerThread thread;
  Handler worker;
  Handler ui = new Handler(Looper.getMainLooper());
  volatile WebSocket ws;
  long client, steam, job = 100;
  int sid, delay;
  byte[] request;
  long begin, poll, list;
  int attempt;
  List<String> servers = new ArrayList<>();

  public IBinder onBind(Intent i) {
    return null;
  }

  Notification notice(String s) {
    PendingIntent open =
        PendingIntent.getActivity(
            this, 1, new Intent(this, Main.class), PendingIntent.FLAG_IMMUTABLE);
    PendingIntent stop =
        PendingIntent.getService(
            this,
            2,
            new Intent(this, Session.class).setAction("stop"),
            PendingIntent.FLAG_IMMUTABLE);
    Notification.Builder note =
        new Notification.Builder(this, "connection")
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle("ReqaL Steam Manager")
            .setContentText(L.status(s))
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .setOngoing(true);
    if (wanted != 0) {
      PendingIntent pause =
          PendingIntent.getService(
              this,
              3,
              new Intent(this, Session.class).setAction("pauseGame"),
              PendingIntent.FLAG_IMMUTABLE);
      note.addAction(
          new Notification.Action.Builder(
                  android.R.drawable.ic_media_pause, L.t("Oyunu durdur", "Stop game"), pause)
              .build());
    }
    return note.addAction(
            new Notification.Action.Builder(
                    android.R.drawable.ic_delete, L.t("Bağlantıyı kes", "Disconnect"), stop)
                .build())
        .build();
  }

  void show(String s) {
    status = s;
    ui.post(
        () -> {
          if (live == this && !ended)
            getSystemService(NotificationManager.class).notify(91, notice(s));
          update();
        });
  }

  static void update() {
    Runnable r = refresh;
    if (r != null) r.run();
  }

  public int onStartCommand(Intent i, int flags, int start) {
    L.en =
        getSharedPreferences("preferences", 0)
            .getBoolean("en", !Locale.getDefault().getLanguage().equals("tr"));
    if (i != null && "pauseGame".equals(i.getAction())) {
      if (worker != null) {
        worker.post(() -> play(null));
        return START_STICKY;
      }
      select(0);
      stopSelf();
      return START_NOT_STICKY;
    }
    if ((i != null && "stop".equals(i.getAction()))
        || (i == null && (!Vault.exists(this) || state().getInt("game", 0) == 0))) {
      if (worker != null) worker.post(this::disconnect);
      else {
        select(0);
        stopSelf();
      }
      return START_NOT_STICKY;
    }
    if (worker != null) return START_STICKY;
    getSystemService(NotificationManager.class)
        .createNotificationChannel(
            new NotificationChannel("connection", "Steam", NotificationManager.IMPORTANCE_LOW));
    try {
      startForeground(91, notice("Bağlanıyor…"));
    } catch (RuntimeException denied) {
      last = "Android arka plan hizmetini başlatamadı. Uygulamayı tekrar aç.";
      update();
      stopSelf();
      return START_NOT_STICKY;
    }
    live = this;
    last = "";
    thread = new HandlerThread("steam");
    thread.start();
    worker = new Handler(thread.getLooper());
    watchNetwork();
    show("Steam sunucuları aranıyor…");
    worker.post(
        () -> {
          if (Vault.exists(this)) {
            try {
              Fields data = Vault.read(this);
              user = data.s(1);
              ticket = data.s(2);
              expected = data.n(3);
              wanted =
                  Recovery.restore(
                      state().getLong("owner", 0), expected, state().getInt("game", 0));
              if (wanted > 0) {
                String why = "Hizmet yeniden açıldı";
                if (android.os.Build.VERSION.SDK_INT >= 30)
                  try {
                    List<ApplicationExitInfo> history =
                        getSystemService(ActivityManager.class)
                            .getHistoricalProcessExitReasons(null, 0, 1);
                    if (!history.isEmpty()) {
                      ApplicationExitInfo x = history.get(0);
                      if (x.getTimestamp() >= state().getLong("chosen", Long.MAX_VALUE)) {
                        switch (x.getReason()) {
                          case ApplicationExitInfo.REASON_LOW_MEMORY:
                            why = "Bellek yetersiz";
                            break;
                          case ApplicationExitInfo.REASON_CRASH:
                            why = "Uygulama çöktü";
                            break;
                          case ApplicationExitInfo.REASON_ANR:
                            why = "Uygulama yanıt vermedi";
                            break;
                          case ApplicationExitInfo.REASON_USER_REQUESTED:
                            why = "Android üzerinden durduruldu";
                            break;
                          default:
                            why = "Android işlem sonu (" + x.getReason() + ")";
                        }
                      }
                    }
                  } catch (RuntimeException ignored) {
                  }
                record(why + " · Oyun bekliyor");
              }
              remember = true;
              saved = true;
              restoring = true;
            } catch (Exception e) {
              end("Kayıt okunamadı. Tekrar dene veya kaydı silip giriş yap.");
              return;
            }
          }
          connect();
        });
    return START_STICKY;
  }

  private final Meter meter = new Meter();

  synchronized void measure(boolean matched) {
    long delta = meter.sample(SystemClock.elapsedRealtime(), matched && !ended);
    if (delta <= 0 || steam <= 0) return;
    android.content.SharedPreferences p = getSharedPreferences("shelf"+steam,0);
    java.time.Instant now = java.time.Instant.now();
    java.time.ZoneId zone = java.time.ZoneId.systemDefault();
    java.time.LocalDate day = now.atZone(zone).toLocalDate();
    long today = Timeline.todayMillis(now,zone,delta);
    String key = Timeline.key(day);
    android.content.SharedPreferences.Editor edit = p.edit()
        .putLong("ms",p.getLong("ms",0)+delta)
        .putLong(key,p.getLong(key,0)+today);
    if (delta>today) {
      String previous = Timeline.key(day.minusDays(1));
      edit.putLong(previous,p.getLong(previous,0)+delta-today);
    }
    Game game = active;
    if (game != null) {
      String id = "played."+game.id;
      edit.putLong(id,p.getLong(id,0)+delta);
      String prefix="dailyGame."+game.id+".";
      edit.putLong(prefix+day,p.getLong(prefix+day,0)+today);
      if(delta>today) {
        String prev=prefix+day.minusDays(1);
        edit.putLong(prev,p.getLong(prev,0)+delta-today);
      }
    }
    edit.apply();
  }

  void signOut() {
    measure(false);
    select(0);
    ticket = "";
    saved = false;
    remember = false;
    boolean ok = Vault.erase(this);
    end(ok ? "Çıkış yapıldı." : "Oturum kapandı. Kayıt silinemedi, uygulama verilerini temizle.");
  }

  void retry(String reason) {
    if (ended) return;
    measure(false);
    journal.down();
    record(reason);
    awake(false);
    if (ticket.isEmpty() || !Recovery.keepTrying(wanted, remember, retries)) {
      end(reason);
      return;
    }
    ready = false;
    request = null;
    loading = false;
    games = Collections.emptyList();
    form = false;
    blocked = false;
    guard = 0;
    if (active != null) {
      active = null;
      progress = progress.finish(SystemClock.elapsedRealtime());
    }
    ++round;
    worker.removeCallbacks(periodic);
    WebSocket old = ws;
    ws = null;
    if (old != null) old.cancel();
    attempt = 0;
    steam = 0;
    sid = 0;
    keyJob = begin = verify = list = poll = 0;
    restoring = true;
    int seconds = Recovery.delay(retries);
    retries = Math.min(6, retries + 1);
    show("Bağlantı kesildi · " + seconds + " sn sonra tekrar denenecek");
    worker.removeCallbacks(reconnect);
    worker.postDelayed(reconnect, seconds * 1000L);
  }

  final Runnable reconnect =
      () -> {
        if (!ended && ws == null && !ready) connect();
      };

  void networkAvailable() {
    // Never start a session or interrupt a healthy socket from a connectivity event.
    if (!ended && !ready && ws == null && wanted > 0 && !ticket.isEmpty()
        && worker.hasCallbacks(reconnect)) {
      worker.removeCallbacks(reconnect);
      worker.postDelayed(reconnect, 1000);
    }
  }

  void restoreLogin() {
    show("Steam oturumu açılıyor…");
    send(
        5514,
        new Wire().fixed(1, 76561197960265728L).num(2, 0),
        new Wire()
            .num(1, 65581)
            .num(5, 1771)
            .str(6, "english")
            .num(7, -500)
            .num(8, remember ? 1 : 0)
            .str(50, user)
            .str(96, "ReqaL Android")
            .num(102, 1)
            .str(108, ticket));
  }

  private volatile Call directory;
  private final OkHttpClient discovery =
      http.newBuilder().callTimeout(12, TimeUnit.SECONDS).build();

  private android.net.ConnectivityManager.NetworkCallback networks;

  private void watchNetwork() {
    networks = new android.net.ConnectivityManager.NetworkCallback() {
      @Override public void onAvailable(android.net.Network network) {
        networkAvailable();
      }
    };
    try {
      getSystemService(android.net.ConnectivityManager.class)
          .registerDefaultNetworkCallback(networks, worker);
    } catch (RuntimeException unavailable) {
      networks = null; // Timed retries remain available.
    }
  }

  void cancelDirectory() {
    Call c = directory;
    directory = null;
    if (c != null) c.cancel();
  }

  void connect() {
    if (ended || directory != null) return;
    servers.clear();
    Call requestCall =
        discovery.newCall(
            new Request.Builder()
                .url(
                    "https://api.steampowered.com/ISteamDirectory/GetCMListForConnect/v1/?cellid=0&cmtype=websockets")
                .build());
    directory = requestCall;
    requestCall.enqueue(
        new Callback() {
          public void onFailure(Call c, java.io.IOException problem) {
            complete(c, Collections.emptyList());
          }

          public void onResponse(Call c, Response response) {
            List<String> hosts = new ArrayList<>();
            try (Response r = response) {
              if (r.isSuccessful() && r.body() != null && r.body().contentLength() <= 524288) {
                String text = r.peekBody(524289).string();
                JSONArray a =
                    new JSONObject(text).getJSONObject("response").getJSONArray("serverlist");
                for (int i = 0; i < a.length() && hosts.size() < 16; i++) {
                  String host = a.getJSONObject(i).optString("endpoint", "");
                  if (Recovery.validHost(host) && !hosts.contains(host)) hosts.add(host);
                }
              }
            } catch (Exception ignored) {
            }
            complete(c, hosts);
          }

          void complete(Call c, List<String> hosts) {
            worker.post(
                () -> {
                  if (ended || directory != c) return;
                  directory = null;
                  servers.addAll(hosts);
                  if (servers.isEmpty()) {
                    retry("Steam sunucu listesi alınamadı.");
                    return;
                  }
                  next();
                });
          }
        });
  }

  void next() {
    if (ended) return;
    if (attempt >= Math.min(4, servers.size())) {
      retry("Steam bağlantısı kurulamadı. Daha sonra tekrar dene.");
      return;
    }
    show("Steam bağlantısı kuruluyor…");
    ws =
        http.newWebSocket(
            new Request.Builder().url("wss://" + servers.get(attempt++) + "/cmsocket/").build(),
            new WebSocketListener() {
              public void onOpen(WebSocket w, Response r) {
                worker.post(
                    () -> {
                      if (w != ws || ended) return;
                      send(9805, new Wire(), new Wire().num(1, 65581));
                      if (ended) return;
                      if (!ticket.isEmpty()) {
                        restoreLogin();
                        return;
                      }
                      form = true;
                      show("Steam hesabınla giriş yap");
                      worker.postDelayed(
                          () -> {
                            if (!ready && !ended && w == ws)
                              end("Giriş süresi doldu. Yeniden bağlan.");
                          },
                          240000);
                    });
              }

              public void onMessage(WebSocket w, ByteString data) {
                worker.post(
                    () -> {
                      if (w != ws || ended) return;
                      try {
                        if (data.size() > 16777216) throw new IllegalArgumentException();
                        Wire.decode(data.toByteArray(), Session.this::receive, 0);
                      } catch (Exception e) {
                        if (w == ws) retry("Steam yanıtı okunamadı.");
                      }
                    });
              }

              public void onFailure(WebSocket w, Throwable t, Response r) {
                gone(w);
              }

              public void onClosed(WebSocket w, int c, String s) {
                gone(w);
              }

              public void onClosing(WebSocket w, int c, String s) {
                w.close(1000, null);
                gone(w);
              }

              void gone(WebSocket w) {
                worker.post(
                    () -> {
                      if (ended || w != ws) return;
                      if (!form && keyJob == 0 && !ready) {
                        begin = 0;
                        next();
                      } else retry("Steam bağlantısı kesildi.");
                    });
              }
            });
    WebSocket current = ws;
    worker.postDelayed(
        () -> {
          if (!ended && current == ws && !form && keyJob == 0 && !ready) {
            begin = 0;
            current.cancel();
            next();
          }
        },
        12000);
  }

  Wire header() {
    return new Wire().fixed(1, steam).num(2, sid);
  }

  void send(int type, Wire h, Wire b) {
    if (!ended && (ws == null || !ws.send(ByteString.of(Wire.frame(type, h, b))))) {
      WebSocket old = ws;
      worker.post(
          () -> {
            if (old == ws) retry("Bağlantı kesildi.");
          });
    }
  }

  long rpc(String method, Wire body) {
    long id = ++job;
    send(ready ? 151 : 9804, header().fixed(10, id).str(12, method), body);
    return id;
  }

  void pollLater() {
    worker.postDelayed(
        () -> {
          if (!ready && !ended && request != null && poll == 0)
            poll =
                rpc(
                    "Authentication.PollAuthSessionStatus#1",
                    new Wire().num(1, client).bin(2, request));
        },
        delay);
  }

  void beats(long ms) {
    WebSocket socket = ws;
    worker.postDelayed(
        () -> {
          if (!ended && ready && socket == ws) {
            send(703, header(), new Wire());
            beats(ms);
          }
        },
        ms);
  }

  String presence = "";

  void conflict() {
    if(active!=null) Journal.alert(this,"session",1,"ReqaL",L.t("Başka cihazda oyun açıldı.","A game opened on another device."));
  }

  void checkPresence() {
    if (ready && !ended && active != null) send(815, header(), Presence.query(steam));
  }

  void checkLater(Game game, long generation, long delayMs) {
    worker.postDelayed(
        () -> {
          if (ended || generation != round || active != game) return;
          checkPresence();
          if (delayMs == 15000 && presence.equals(waiting)) {
            presence = "Steam · Oyun durumu doğrulanamadı";
            show(presence);
          }
        },
        delayMs);
  }

  static final String waiting = "Steam · Oyun durumu bekleniyor";
  long round;

  long lastRepair;
  int missed;

  void receive(int type, Fields h, byte[] bytes) {
    if (ended || ws == null) return;
    if (type == 766 && active != null && ready) {
      String result = Presence.read(bytes, steam, active.id);
      if (result != null) {
        measure(Presence.MATCH.equals(result));
        if (Presence.NO_GAME.equals(result) && !blocked && active.id == wanted) {
          long now = SystemClock.elapsedRealtime();
          if (++missed >= 2 && now - lastRepair >= 120000) {
            send(742, header(), Progress.play(wanted));
            lastRepair = now;
            missed = 0;
            record("Steam oyunu göstermedi, yeniden bildirildi");
            checkLater(active, round, 2500);
          }
        } else missed = 0;
      }
      if (result != null && !result.equals(presence)) {
        presence = result;
        show(result);
      }
      return;
    }
    if (type == 5584 && active != null) {
      long result = new Fields(bytes).n(1);
      if (result > 1) {
        measure(false);
        presence = "Steam · Durum isteği reddedildi (" + result + ")";
        show(presence);
      }
      return;
    }
    if (type == 757) {
      long code = new Fields(bytes).n(1);
      String msg = "Steam oturumu sonlandırdı (" + code + ").";
      if (Recovery.temporary(code)) retry(msg);
      else {
        record(msg);
        select(0);
        end(msg);
      }
      return;
    }
    if (type == 9600) {
      blocked = new Fields(bytes).n(2) != 0;
      if (blocked) {
        conflict();
        record("Başka cihazda oyun açık");
        ++round;
        if (active != null) pauseForOtherDevice();
        show("Başka bir cihazda oyun açık.");
      } else if (ready && active == null) {
        show("Steam bağlı");
        resumeWhenReady();
      }
      return;
    }
    if (type == 751 && !ready) {
      Fields f = new Fields(bytes);
      if (f.n(1) != 1 || h.n(1) == 0) {
        if (restoring && Recovery.temporary(f.n(1))) {
          retry("Steam geçici giriş hatası (" + f.n(1) + ")");
          return;
        }
        if (restoring && (f.n(1) == 5 || f.n(1) == 27 || f.n(1) == 15 || f.n(1) == 126)) {
          select(0);
          Vault.erase(this);
          ticket = "";
          end("Steam yeniden giriş istiyor. Hesabınla giriş yap.");
          return;
        }
        select(0);
        end("Steam giriş hatası (" + f.n(1) + ").");
        return;
      }
      steam = h.n(1);
      sid = (int) h.n(2);
      if (expected != 0 && steam != expected) {
        end("Hesap doğrulanamadı.");
        return;
      }
      if (steam <= 0) {
        end("Hesap doğrulanamadı.");
        return;
      }
      expected = steam;
      if (remember && !saved) {
        try {
          Vault.save(this, user, ticket, steam);
          saved = true;
        } catch (Exception ex) {
          saveError = true;
        }
      }
      journal.up();
      ready = true;
      retries = 0;
      restoring = false;
      beats(f.n(3) >= 1 && f.n(3) <= 120 ? f.n(3) * 1000 : 15000);
      load();
      return;
    }
    if (type != 147) return;
    long id = h.n(11);
    if (id == 0 || (id != begin && id != poll && id != list && id != keyJob && id != verify))
      return;
    if (ready && id != list) return;
    if (id == keyJob && secret == null) return;
    if (id == list) {
      if (!loading) return;
      loading = false;
    }
    if (h.n(13) != 1 && h.numbers.containsKey(13)) {
      if (id == list) {
        show("Kütüphane hatası (" + h.n(13) + ").");
        retryList();
      } else if (id == verify
          && !ready
          && guard != 0
          && (h.n(13) == 88 || h.n(13) == 65 || h.n(13) == 71)) {
        verify = 0;
        show("Kod geçersiz veya süresi doldu. Yeni kod gir.");
      } else if (!ready) {
        long err = h.n(13);
        end(
            err == 5
                ? "Hesap adı veya şifre hatalı."
                : err == 84
                    ? "Steam deneme sınırı. Daha sonra tekrar dene."
                    : "Steam doğrulama hatası (" + err + ").");
      }
      return;
    }
    Fields f = new Fields(bytes);
    if (id == keyJob) {
      if (secret == null) return;
      try {
        Wire body = Auth.credentials(user, secret, f, remember);
        show("Steam hesabı doğrulanıyor…");
        begin = rpc("Authentication.BeginAuthSessionViaCredentials#1", body);
      } catch (Exception bad) {
        end("Steam şifreleme anahtarı kullanılamadı.");
      } finally {
        clearSecret();
      }
    } else if (id == begin) {
      begin = 0;
      client = f.n(1);
      request = f.b(2);
      owner = f.n(5);
      if (client == 0 || request.length == 0) {
        end("Steam giriş isteğini kabul etmedi.");
        return;
      }
      delay = Math.min(15000, Math.max(2000, (int) (1000 * Float.intBitsToFloat((int) f.n(3)))));
      int mode = Auth.mode(f);
      if (mode == 0) {
        end("Steam farklı bir doğrulama yöntemi istiyor. Resmî Steam uygulamasını kontrol et.");
        return;
      }
      guard = mode;
      show(
          mode == 3
              ? "Steam Guard kodu"
              : mode == 2
                  ? "E-posta kodu"
                  : mode == 4
                      ? "Steam uygulamasından onayla"
                      : mode == 5 ? "E-postadan onayla" : "Hesap doğrulanıyor…");
      pollLater();
    } else if (id == verify) {
      verify = 0;
      if (!ready && guard != 0) {
        guard = 0;
        show("Steam yanıtı bekleniyor…");
      }
    } else if (id == poll) {
      poll = 0;
      if (f.n(1) != 0) client = f.n(1);
      if (f.s(3).isEmpty()) {
        pollLater();
        return;
      }
      clearSecret();
      guard = 0;
      form = false;
      request = null;
      if (!f.s(6).isEmpty()) user = f.s(6);
      ticket = f.s(3);
      expected = owner;
      restoreLogin();
    } else if (id == list) {
      List<Game> parsed = new ArrayList<>();
      HashSet<Integer> ids = new HashSet<>();
      for (byte[] b : f.games) {
        Game g = new Game(new Fields(b));
        if (g.id > 0 && !g.name.isEmpty() && ids.add(g.id)) parsed.add(g);
      }
      parsed.sort((a, b) -> Integer.compare(b.minutes, a.minutes));
      lastSync = System.currentTimeMillis();
      games = Collections.unmodifiableList(parsed);
      long total = -1;
      for (Game game : parsed)
        if (game.minutes >= 0) total = Math.max(0L,total) + game.minutes;
      android.content.SharedPreferences shelf = getSharedPreferences("shelf"+steam,0);
      shelf.edit().putLong("library",total).apply();
      journal.sample(this,shelf,games);
      resumeWhenReady();
      if (progress != null) {
        int now = -1;
        for (Game g : parsed)
          if (g.id == progress.id) {
            now = g.minutes;
            break;
          }
        progress = progress.sample(now);
      }
      show(
          blocked
              ? "Başka cihazda oyun açık"
              : active != null
                  ? presence
                  : parsed.isEmpty() ? "Steam oyun döndürmedi." : "Steam bağlı");
    }
  }

  void load() {
    if (!ready || ended || loading) return;
    loading = true;
    lastQuery = SystemClock.elapsedRealtime();
    show("Kütüphane yükleniyor…");
    list =
        rpc(
            "Player.GetOwnedGames#1",
            new Wire().num(1, steam).num(2, 1).num(3, 1).num(6, 0).str(7, "english"));
    long ticket = list;
    worker.postDelayed(
        () -> {
          if (!ended && list == ticket && loading) {
            loading = false;
            show(
                wanted != 0
                    ? "Kütüphane gecikti, yeniden denenecek."
                    : "Yanıt gecikti. Yenilemeyi dene.");
            retryList();
          }
        },
        20000);
  }

  void pauseForOtherDevice() {
    measure(false);
    awake(false);
    worker.removeCallbacks(periodic);
    active = null;
    progress = progress.finish(SystemClock.elapsedRealtime());
    presence = "";
  }

  void play(Game g) {
    if (ended) return;
    if (g == null) {
      select(0);
      awake(false);
      if (active == null) {
        show("Oyun durduruldu.");
        return;
      }
    }
    if (!ready || ended || (blocked && g != null)) return;
    if (g != null && (active != null || (wanted != 0 && wanted != g.id))) return;
    if (g != null && !games.contains(g)) {
      Game current = null;
      for (Game item : games)
        if (item.id == g.id) {
          current = item;
          break;
        }
      if (current == null) {
        show("Oyun artık kütüphanede görünmüyor.");
        return;
      }
      g = current;
    }
    if (g == null && active == null) return;
    boolean continuing = g != null && wanted == g.id && progress != null && progress.id == g.id;
    if (g != null) {
      select(g.id);
      missed = 0;
      lastRepair = SystemClock.elapsedRealtime();
      awake(true);
      send(716, header(), Presence.online());
      if (ended) return;
      presence = waiting;
    } else presence = "";
    send(742, header(), Progress.play(g == null ? 0 : g.id));
    if (ended) return;
    long now = SystemClock.elapsedRealtime();
    measure(false);
    active = g;
    if (g != null) {
      progress = continuing ? progress.resume(now) : new Progress(g.id, g.name, g.minutes, now);
      checkLater(g, round, 2500);
      checkLater(g, round, 15000);
      worker.postDelayed(periodic, 60000);
    } else {
      worker.removeCallbacks(periodic);
      progress = progress.finish(now);
      worker.postDelayed(
          () -> {
            if (active == null && !ended && wanted == 0) load();
          },
          10000);
    }
    show(g == null ? "Oyun bildirimi durduruldu" : presence);
  }

  final Runnable periodic =
      new Runnable() {
        public void run() {
          if (ended || active == null || !ready) return;
          awake(true);
          checkPresence();
          if (SystemClock.elapsedRealtime() - lastQuery >= 240000) load();
          worker.postDelayed(this, 60000);
        }
      };

  void end(String s) {
    if (ended) return;
    ended = true;
    measure(false);
    cancelDirectory();
    awake(false);
    ready = false;
    last = s;
    ticket = "";
    clearSecret();
    guard = 0;
    form = false;
    request = null;
    if (ws != null) {
      if (active != null) ws.send(ByteString.of(Wire.frame(742, header(), new Wire())));
      ws.close(1000, null);
    }
    ui.post(
        () -> {
          stopForeground(STOP_FOREGROUND_REMOVE);
          stopSelf();
        });
  }

  public void onTimeout(int id, int type) {
    last = "Android arka plan süresi doldu.";
    record(last);
    stopSelf();
  }

  public void onDestroy() {
    ended = true;
    measure(false);
    if (networks != null) {
      try {
        getSystemService(android.net.ConnectivityManager.class).unregisterNetworkCallback(networks);
      } catch (RuntimeException ignored) {}
      networks = null;
    }
    cancelDirectory();
    awake(false);
    if (ws != null) ws.close(1000, null);
    clearSecret();
    guard = 0;
    form = false;
    request = null;
    ready = false;
    ticket = "";
    if (thread != null) thread.quit();
    if (live == this) live = null;
    update();
    super.onDestroy();
  }
}
