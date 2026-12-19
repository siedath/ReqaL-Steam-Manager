package com.reqal.manager;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;

public class Main extends Activity {
  int bg = 0xff0b121b,
      panel = 0xff192633,
      ink = 0xfff4f8fc,
      muted = 0xffa4b6c7,
      mint = 0xff76ebc6;
  int deep=0xff153834, page=1;
  volatile Hub hub;
  Backup backup=new Backup(this);
  boolean unlocked, authenticating, offerRequested;
  SharedPreferences prefs(){return getSharedPreferences("preferences",0);}
  void go(int target){
    clearLibrary(); hub=null; page=target; draw();
  }
  public void onBackPressed(){
    if(page!=1 && unlocked) go(1); else super.onBackPressed();
  }
  void authenticate(boolean toggle){
    if(authenticating) return;
    if(!getSystemService(android.app.KeyguardManager.class).isDeviceSecure()){
      Toast.makeText(this,t("Önce cihaz kilidini ayarla.","Set a device lock first."),1).show();return;
    }
    authenticating=true;
    new android.hardware.biometrics.BiometricPrompt.Builder(this)
      .setTitle("ReqaL Steam Manager").setDeviceCredentialAllowed(true).build()
      .authenticate(new CancellationSignal(),getMainExecutor(),new android.hardware.biometrics.BiometricPrompt.AuthenticationCallback(){
        public void onAuthenticationError(int code,CharSequence msg){
          authenticating=false;
          if(!isFinishing()) Toast.makeText(Main.this,msg,0).show();
        }
        public void onAuthenticationSucceeded(android.hardware.biometrics.BiometricPrompt.AuthenticationResult r){
          authenticating=false;
          if(isFinishing()||isDestroyed()) return;
          if(toggle) {
            prefs().edit().putBoolean("lock",!prefs().getBoolean("lock",false)).apply();
            go(4);
          } else {unlocked=true;enter();}
        }
      });
  }
  protected void onActivityResult(int code,int result,Intent data){
    super.onActivityResult(code,result,data);
    backup.result(code,result,data);
  }
  protected void onStop(){
    super.onStop();
    if(prefs().getBoolean("lock",false) && !authenticating && !isChangingConfigurations()){
      unlocked=false;
      clearLibrary();hub=null;root.removeAllViews();
      if(!backup.picking) finish();
    }
  }
  LinearLayout root;
  LibraryView library;
  boolean autoTried;
  boolean checked = true;
  boolean favTab;

  void logout(Session s) {
    new AlertDialog.Builder(this)
        .setTitle(L.t("Çıkış yapılsın mı?", "Sign out?"))
        .setMessage(
            L.t(
                "Bu cihazdaki kayıtlı giriş silinecek ve oyun oturumu duracak.",
                "This stops the current session and removes the saved sign-in from this device."))
        .setNegativeButton(L.t("Vazgeç", "Cancel"), null)
        .setPositiveButton(
            L.t("Çıkış yap", "Sign out"),
            (d, w) -> {
              page=1; hub=null; query = "";
              favTab = false;
              autoTried = true;
              if (s != null && !s.ended) s.worker.post(s::signOut);
              else {
                Session.last =
                    Vault.erase(this)
                        ? L.t("Oturum silindi.", "Saved session removed.")
                        : L.t("Oturum silinemedi.", "Could not remove the saved session.");
                draw();
              }
            })
        .show();
  }

  TextView timer;
  String query = "";
  Handler h = new Handler(Looper.getMainLooper());
  Runnable refresh = this::draw;

  TextView language() {
    android.text.SpannableString flags = new android.text.SpannableString("TR    EN");
    int begin = L.en ? 6 : 0;
    flags.setSpan(new android.text.style.ForegroundColorSpan(mint), begin, begin + 2, 0);
    TextView switcher = label("", 13, 0xffa4b6c7, true);
    switcher.setText(flags);
    switcher.setContentDescription(L.en ? "Switch to Turkish" : "İngilizceye geç");
    switcher.setGravity(Gravity.CENTER);
    switcher.setLetterSpacing(.055f);
    switcher.setPadding(dp(8), 0, dp(6), 0);
    switcher.setMinHeight(dp(48));
    switcher.setOnClickListener(
        v -> {
          L.en = !L.en;
          getSharedPreferences("preferences", 0).edit().putBoolean("en", L.en).apply();
          clearLibrary();
          draw();
        });
    return switcher;
  }

  GradientDrawable gradient(int a, int b, int radius) {
    GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[] {a, b});
    g.setCornerRadius(dp(radius));
    g.setStroke(dp(1), 0x22ffffff);
    return g;
  }

  String t(String tr, String en) {
    return L.en ? en : tr;
  }

  int dp(int x) {
    return Math.round(x * getResources().getDisplayMetrics().density);
  }

  GradientDrawable shape(int c) {
    GradientDrawable d = new GradientDrawable();
    d.setCornerRadius(dp(14));
    d.setColor(c);
    if (c != 0) d.setStroke(dp(1), 0x13ffffff);
    return d;
  }

  LinearLayout box(boolean row) {
    LinearLayout b = new LinearLayout(this);
    b.setOrientation(row ? 0 : 1);
    b.setGravity(Gravity.CENTER_VERTICAL);
    return b;
  }

  void add(LinearLayout b, View v, int gap) {
    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
    p.topMargin = dp(gap);
    b.addView(v, p);
  }

  TextView label(String s, int size, int c, boolean bold) {
    TextView v = new TextView(this);
    v.setText(s);
    v.setTextColor(c);
    if (size >= 20) v.setLetterSpacing(-.028f);
    v.setTextSize(size);
    v.setTypeface(Typeface.create("sans-serif", bold ? 1 : 0));
    v.setLineSpacing(dp(2), 1);
    return v;
  }

  TextView btn(String s, boolean main, Runnable action) {
    TextView v = label(s, 15, main ? bg : ink, true);
    android.graphics.drawable.Drawable fill = shape(main ? mint : panel);
    v.setBackground(
        new android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(0x28ffffff), fill, null));
    v.setMinHeight(dp(52));
    v.setGravity(Gravity.CENTER);
    v.setPadding(dp(10), dp(15), dp(10), dp(15));
    v.setOnClickListener(x -> action.run());
    return v;
  }

  public void onCreate(Bundle b) {
    super.onCreate(b);
    getSharedPreferences("widget",0).edit().clear().apply();
    L.en =
        getSharedPreferences("preferences", 0)
            .getBoolean("en", !Locale.getDefault().getLanguage().equals("tr"));
    int theme=prefs().getInt("theme",0);
    if(theme%2==1){bg=0xff000000;panel=0xff141617;}
    if(theme==2){mint=0xff91ceff;deep=0xff153859;}
    if(theme==3){mint=0xffffc36b;deep=0xff493119;}
    unlocked=!prefs().getBoolean("lock",false);
    getWindow().setStatusBarColor(bg);
    getWindow().setNavigationBarColor(bg);
    root = box(false);
    root.setGravity(Gravity.TOP);
    root.setBackgroundColor(bg);
    getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    root.setOnApplyWindowInsetsListener(
        (v, w) -> {
          v.setPadding(
              dp(20) + w.getSystemWindowInsetLeft(),
              dp(12) + w.getSystemWindowInsetTop(),
              dp(20) + w.getSystemWindowInsetRight(),
              dp(12) + w.getSystemWindowInsetBottom());
          return w;
        });
    setContentView(root);
    handleOffer(getIntent());
  }

  protected void onNewIntent(Intent intent) {
    super.onNewIntent(intent);
    handleOffer(intent);
  }

  void handleOffer(Intent intent) {
    if ("com.reqal.manager.DEALS".equals(intent.getAction())) {
      intent.setAction(null);
      offerRequested=true;
      if(unlocked && hasWindowFocus()) enter();
    }
  }

  Runnable updateOffers;
  boolean returningFromStore;

  void syncOffers() {
    Session s = Session.live;
    if (s != null && s.ready && !s.ended && s.worker != null)
      s.worker.post(s::load);
  }

  public void onResume() {
    super.onResume();
    if(!unlocked) {
      getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
      root.removeAllViews();
      add(root,btn(t("Kilidi aç","Unlock"),true,()->authenticate(false)),48);
      authenticate(false);
      return;
    }
    enter();
  }
  void enter(){
    Session.refresh = refresh;
    h.removeCallbacks(tick);
    if (returningFromStore) {
      returningFromStore = false;
      syncOffers();
    }
    draw();
    if (!autoTried && Session.live == null && Vault.exists(this)) {
      autoTried = true;
      launch();
    }
    tick.run();
    if(offerRequested){offerRequested=false;Deals.show(this);}
    backup.resume();
  }

  public void onPause() {
    Session.refresh = null;
    h.removeCallbacks(tick);
    super.onPause();
  }

  String clock(Progress p) {
    long sec = p.seconds(SystemClock.elapsedRealtime());
    return String.format(Locale.US, "%02d:%02d:%02d", sec / 3600, sec / 60 % 60, sec % 60);
  }

  Runnable tick =
      new Runnable() {
        public void run() {
          Session s = Session.live;
          Progress sample = s == null ? null : s.progress;
          if (!unlocked || isFinishing()) return;
          if (hub!=null) hub.tick();
          if (library != null) library.updateTotal();
          if (updateOffers != null) updateOffers.run();
          if (timer != null && sample != null) timer.setText(clock(sample));
          h.postDelayed(this, 1000);
        }
      };

  void launch() {
    autoTried = true;
    if (Build.VERSION.SDK_INT >= 33
        && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != 0)
      requestPermissions(new String[] {"android.permission.POST_NOTIFICATIONS"}, 2);
    try {
      startForegroundService(new Intent(this, Session.class));
    } catch (Exception e) {
      Session.last = t("Android hizmeti başlatamadı.", "Android could not start the service.");
      draw();
    }
  }

  EditText field(String hint, boolean password) {
    EditText v = new EditText(this);
    v.setHint(hint);
    v.setTextSize(16);
    v.setMinHeight(dp(48));
    v.setTextColor(ink);
    v.setHintTextColor(muted);
    v.setBackground(shape(panel));
    v.setSingleLine();
    v.setPadding(dp(15), dp(14), dp(15), dp(14));
    v.setInputType(
        android.text.InputType.TYPE_CLASS_TEXT
            | (password
                ? android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
                : android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS));
    v.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
    v.setSaveEnabled(false);
    v.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
    return v;
  }

  void clearLibrary() {
    if (library != null) {
      root.removeOnLayoutChangeListener(library.layout);
      library = null;
      timer = null;
    }
  }

  void draw() {
    if(!unlocked || isFinishing() || isDestroyed()) return;
    Session s = Session.live;
    if (s != null && s.ready && !s.ended) {
      if(!prefs().getBoolean("lock",false)) getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
      if(prefs().getBoolean("lock",false)) getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
      if(page!=1){
        if(hub==null || hub.s!=s || hub.snapshot!=s.games) hub=new Hub(this,s);
        else hub.tick();
        return;
      }
      if (library != null && library.s == s) {
        library.refresh();
        return;
      }
      clearLibrary();
      library = new LibraryView(this, s);
      return;
    }
    clearLibrary();
    hub=null;
    if (s != null && !s.ready) getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
    else if(!prefs().getBoolean("lock",false)) getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
    root.removeAllViews();
    timer = null;
    LinearLayout top = box(true);
    ImageView logo = new ImageView(this);
    logo.setImageResource(R.drawable.mark);
    top.addView(logo, dp(38), dp(38));
    top.addView(label("  ReqaL", 22, ink, true), new LinearLayout.LayoutParams(0, -2, 1));
    TextView deals = label(L.t("Fırsatlar","Deals"),14,mint,true);
    deals.setGravity(Gravity.CENTER);
    deals.setOnClickListener(v -> Deals.show(this));
    top.addView(deals,dp(80),dp(48));
    if (getResources().getConfiguration().screenWidthDp >= 390)
      top.addView(label("1.0.0    ", 13, muted, false));
    top.addView(language());
    add(root, top, 0);
    {
      ScrollView scroll = new ScrollView(this);
      LinearLayout b = box(false);
      b.setPadding(0, 0, 0, dp(20));
      scroll.setVerticalScrollBarEnabled(false);
      scroll.addView(b);
      root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
      if (s == null && !Vault.exists(this)) {
        LinearLayout.LayoutParams dims = new LinearLayout.LayoutParams(-1, dp(174));
        dims.topMargin = dp(16);
        Dial dial = new Dial(this);
        b.addView(dial, dims);
      }
      TextView title = label(s == null ? "Steam Manager" : L.status(s.status),
          s == null ? 36 : 25, ink, true);
      title.setLetterSpacing(-.045f);
      add(b, title, s == null ? 16 : 26);
      if (s == null && Vault.exists(this)) {
        if (!Session.last.isEmpty())
          add(b, label(L.status(Session.last), 15, 0xffffbc86, false), 16);
        add(
            b,
            label(
                L.t("Bu cihazda kayıtlı oturum var.", "A session is saved on this device."),
                16,
                muted,
                false),
            16);
        add(b, btn(L.t("Yeniden bağlan", "Reconnect"), true, this::launch), 20);
        add(b, btn(L.t("Çıkış yap", "Sign out"), false, () -> logout(null)), 10);
        return;
      }
      if (s == null) {
        if (!Session.last.isEmpty())
          add(b, label(L.status(Session.last), 15, 0xffffbc86, false), 14);
        add(
            b,
            label(
                t(
                    "Kütüphaneni ve oyun sürelerini gösteren bağımsız Steam istemcisi.",
                    "An unofficial Steam client for your library and playtime."),
                16,
                muted,
                false),
            8);
        add(b, btn(t("Steam ile giriş yap", "Sign in with Steam"), true, this::launch), 22);
        View rule = new View(this);
        rule.setBackgroundColor(0xff393a37);
        LinearLayout.LayoutParams line = new LinearLayout.LayoutParams(-1,dp(1));
        line.topMargin=dp(24);
        b.addView(rule,line);
        add(b,label(t("Hesap güvenliği","Account safety"),14,ink,true),16);
        add(b,label(t("Steam yapay oyun süresini yasaklıyor. Hesabın kısıtlanabilir.",
                      "Steam prohibits artificial playtime. Your account may be restricted."),
                      14,0xffffb48f,false),5);
        TextView privacy=label(t("Giriş bilgilerim nasıl saklanıyor?", "How is my sign-in stored?"),14,muted,false);
        privacy.setGravity(Gravity.CENTER_VERTICAL);
        privacy.setMinHeight(dp(48));
        privacy.setPaintFlags(privacy.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
        privacy.setOnClickListener(v -> new AlertDialog.Builder(this)
            .setTitle(t("Giriş bilgileri","Sign-in details"))
            .setMessage(t("Şifren cihazda şifrelenip doğrudan Steam’e gönderilir. Beni hatırla seçeneği hesap adını ve oturum anahtarını şifreli saklar.",
                          "Your password is encrypted on this device and sent directly to Steam. Remember me stores your account name and session token in encrypted form."))
            .setPositiveButton(t("Kapat","Close"),null).show());
        add(b,privacy,3);
      } else {
        if (s.form) {
          root.setFocusableInTouchMode(true);
          root.requestFocus();
          EditText name = field(L.t("Steam hesap adı", "Steam account name"), false),
              password = field(L.t("Şifre", "Password"), true);
          add(
              b,
              label(
                  L.t(
                      "Profil takma adını değil, Steam giriş adını kullan.",
                      "Use your Steam sign-in name, which may differ from your profile name."),
                  14,
                  muted,
                  false),
              12);
          add(b, name, 20);
          add(b, password, 10);
          CheckBox keep = new CheckBox(this);
          keep.setChecked(checked);
          keep.setText(L.t("  Beni hatırla", "  Remember me"));
          keep.setTextColor(ink);
          keep.setButtonTintList(android.content.res.ColorStateList.valueOf(mint));
          keep.setTextSize(16);
          keep.setMinHeight(dp(48));
          keep.setOnCheckedChangeListener((button, on) -> checked = on);
          add(b, keep, 8);
          add(
              b,
              label(
                  L.t(
                          "Bu cihazda oturum anahtarı şifreli tutulur. Şifre ve Steam Guard kodu",
                          "Your session token is encrypted on this device.")
                      + L.t(
                          " kaydedilmez.", " Your password and Steam Guard code are never stored."),
                  13,
                  muted,
                  false),
              0);
          TextView submit =
              btn(
                  L.t("Giriş yap", "Sign in"),
                  true,
                  () -> {
                    String u = name.getText().toString().trim();
                    if (u.isEmpty()) {
                      name.setError(L.t("Hesap adını gir", "Enter your account name"));
                      return;
                    }
                    if (password.length() == 0) {
                      password.setError(L.t("Şifreni gir", "Enter your password"));
                      return;
                    }
                    java.nio.ByteBuffer buf =
                        java.nio.charset.StandardCharsets.UTF_8.encode(
                            java.nio.CharBuffer.wrap(password.getText()));
                    byte[] value = new byte[buf.remaining()];
                    buf.get(value);
                    if (buf.hasArray()) Arrays.fill(buf.array(), (byte) 0);
                    password.getText().clear();
                    boolean keepSession = keep.isChecked();
                    if (!s.worker.post(() -> s.login(u, value, keepSession)))
                      Arrays.fill(value, (byte) 0);
                  });
          add(b, submit, 16);
        } else if ((s.guard == 2 || s.guard == 3) && s.verify == 0) {
          add(
              b,
              label(
                  s.guard == 3
                      ? L.t(
                              "Bu telefonda Steam’i aç. Steam Guard sekmesindeki kodu alıp buraya"
                                  + " dön.",
                              "Open Steam on this phone, copy the Steam Guard code and come back.")
                          + L.t(
                              " İstersen Steam bildiriminden giriş isteğini onayla.",
                              " You can also approve the sign-in notification.")
                      : L.t(
                          "Steam’in e-postana gönderdiği 5 karakterli kodu gir.",
                          "Enter the five-character code Steam sent by email."),
                  16,
                  muted,
                  false),
              14);
          EditText pin = field(L.t("5 karakterli kod", "5-character code"), false);
          pin.setFilters(
              new android.text.InputFilter[] {
                new android.text.InputFilter.AllCaps(Locale.US),
                new android.text.InputFilter.LengthFilter(5)
              });
          add(b, pin, 16);
          add(
              b,
              btn(
                  L.t("Doğrula", "Verify"),
                  true,
                  () -> {
                    String c = pin.getText().toString().trim().toUpperCase(Locale.US);
                    if (!c.matches("[A-Z0-9]{5}")) {
                      pin.setError(L.t("Kodu kontrol et", "Check the code"));
                      return;
                    }
                    pin.getText().clear();
                    s.worker.post(() -> s.confirm(c));
                  }),
              14);
        } else {
          add(b, new ProgressBar(this), 24);
          if (s.guard == 4 || s.guard == 5)
            add(
                b,
                label(
                    L.t(
                        "Yalnızca kendi başlattığın ReqaL Android isteğini onayla ve buraya dön.",
                        "Only approve a ReqaL Android request you initiated, then return here."),
                    15,
                    muted,
                    false),
                12);
        }
        if (s.wanted != 0)
          add(
              b,
              btn(L.t("Oyunu durdur", "Stop game"), true, () -> s.worker.post(() -> s.play(null))),
              14);
        add(
            b,
            btn(
                t("Bağlantıyı kes", "Disconnect"),
                false,
                () -> s.worker.post(() -> s.disconnect())),
            20);
      }
      return;
    }
  }
}
