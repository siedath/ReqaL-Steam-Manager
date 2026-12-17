package com.reqal.session;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;

public class Main extends Activity {
  final int bg = 0xff0b111c,
      panel = 0xff172332,
      ink = 0xfff0f6ff,
      muted = 0xffa8bbcd,
      mint = 0xff63ebc2;
  LinearLayout root;
  LibraryView library;
  boolean autoTried;
  boolean checked = true;

  void logout(Session s) {
    new AlertDialog.Builder(this)
        .setTitle("Çıkış yapılsın mı?")
        .setMessage("Bu cihazdaki kayıtlı giriş silinecek ve oyun oturumu duracak.")
        .setNegativeButton("Vazgeç", null)
        .setPositiveButton(
            "Çıkış yap",
            (d, w) -> {
              query = "";
              autoTried = true;
              if (s != null && !s.ended) s.worker.post(s::signOut);
              else {
                Session.last = Vault.erase(this) ? "Oturum silindi." : "Oturum silinemedi.";
                draw();
              }
            })
        .show();
  }

  TextView timer;
  String query = "";
  Handler h = new Handler(Looper.getMainLooper());
  Runnable refresh = this::draw;

  boolean en() {
    return !Locale.getDefault().getLanguage().equals("tr");
  }

  String t(String tr, String en) {
    return en() ? en : tr;
  }

  int dp(int x) {
    return Math.round(x * getResources().getDisplayMetrics().density);
  }

  GradientDrawable shape(int c) {
    GradientDrawable d = new GradientDrawable();
    d.setCornerRadius(dp(16));
    d.setColor(c);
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
    v.setTextSize(size);
    v.setTypeface(Typeface.create("sans-serif", bold ? 1 : 0));
    v.setLineSpacing(dp(2), 1);
    return v;
  }

  TextView btn(String s, boolean main, Runnable action) {
    TextView v = label(s, 15, main ? bg : mint, true);
    v.setBackground(shape(main ? mint : panel));
    v.setGravity(Gravity.CENTER);
    v.setPadding(dp(10), dp(15), dp(10), dp(15));
    v.setOnClickListener(x -> action.run());
    return v;
  }

  public void onCreate(Bundle b) {
    super.onCreate(b);
    root = box(false);
    root.setGravity(Gravity.TOP);
    root.setBackgroundColor(bg);
    getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    root.setOnApplyWindowInsetsListener(
        (v, w) -> {
          v.setPadding(
              dp(20) + w.getSystemWindowInsetLeft(),
              dp(18) + w.getSystemWindowInsetTop(),
              dp(20) + w.getSystemWindowInsetRight(),
              dp(12) + w.getSystemWindowInsetBottom());
          return w;
        });
    setContentView(root);
  }

  public void onResume() {
    super.onResume();
    Session.refresh = refresh;
    draw();
    if (!autoTried && Session.live == null && Vault.exists(this)) {
      autoTried = true;
      launch();
    }
    tick.run();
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
    Session s = Session.live;
    if (s != null && s.ready && !s.ended) {
      getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
      if (library != null && library.s == s) {
        library.refresh();
        return;
      }
      clearLibrary();
      library = new LibraryView(this, s);
      return;
    }
    clearLibrary();
    if (s != null && !s.ready) getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
    else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
    root.removeAllViews();
    timer = null;
    LinearLayout top = box(true);
    ImageView logo = new ImageView(this);
    logo.setImageResource(R.drawable.mark);
    top.addView(logo, dp(38), dp(38));
    top.addView(label("  ReqaL", 21, ink, true), new LinearLayout.LayoutParams(0, -2, 1));
    top.addView(label("STEAM MANAGER   /   0.8", 11, muted, true));
    add(root, top, 0);
    {
      ScrollView scroll = new ScrollView(this);
      LinearLayout b = box(false);
      scroll.addView(b);
      root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
      if (s == null && !Vault.exists(this)) {
        LinearLayout.LayoutParams dims = new LinearLayout.LayoutParams(-1, dp(155));
        dims.topMargin = dp(24);
        b.addView(new Dial(this), dims);
      }
      add(
          b,
          label(s == null ? t("Oyun kütüphanen", "Your game library") : s.status, 27, ink, true),
          32);
      if (s == null && Vault.exists(this)) {
        if (!Session.last.isEmpty()) add(b, label(Session.last, 15, 0xffffbc86, false), 16);
        add(b, label("Bu cihazda kayıtlı oturum var.", 16, muted, false), 16);
        add(b, btn("Yeniden bağlan", true, this::launch), 20);
        add(b, btn("Çıkış yap", false, () -> logout(null)), 10);
        return;
      }
      if (s == null) {
        if (!Session.last.isEmpty()) add(b, label(Session.last, 15, 0xffffbc86, false), 14);
        add(
            b,
            label(
                t(
                    "Oyunlarını bul, favorilerini seç ve oturum süreni takip et.",
                    "Find your games, save favorites and track your session."),
                16,
                muted,
                false),
            8);
        add(b, btn(t("Steam’e bağlan", "Connect to Steam"), true, this::launch), 22);
        add(b, label(t("Bağımsız Steam istemcisi", "Unofficial Steam client"), 15, ink, true), 26);
        add(
            b,
            label(
                t(
                    "Şifren cihazda şifrelenip doğrudan Steam’e gönderilir. Beni hatırla seçeneği"
                        + " yalnızca hesap adını ve oturum anahtarını şifreli saklar.",
                    "Password encrypted locally and sent directly to Steam. Remember me stores your"
                        + " account name and session token encrypted."),
                14,
                muted,
                false),
            8);
        add(
            b,
            label(
                t(
                    "Yapay oyun süresi Steam kurallarına aykırıdır. Hesabın kısıtlanabilir.",
                    "Artificial playtime violates Steam rules and may lead to account"
                        + " restrictions."),
                14,
                0xffffbe90,
                false),
            18);
      } else {
        if (s.form) {
          root.setFocusableInTouchMode(true);
          root.requestFocus();
          EditText name = field("Steam hesap adı", false), password = field("Şifre", true);
          add(
              b,
              label("Profil takma adını değil, Steam giriş adını kullan.", 14, muted, false),
              12);
          add(b, name, 20);
          add(b, password, 10);
          CheckBox keep = new CheckBox(this);
          keep.setChecked(checked);
          keep.setText("  Beni hatırla");
          keep.setTextColor(ink);
          keep.setButtonTintList(android.content.res.ColorStateList.valueOf(mint));
          keep.setTextSize(16);
          keep.setMinHeight(dp(48));
          keep.setOnCheckedChangeListener((button, on) -> checked = on);
          add(b, keep, 8);
          add(
              b,
              label(
                  "Bu cihazda oturum anahtarı şifreli tutulur. Şifre ve Steam Guard kodu"
                      + " kaydedilmez.",
                  13,
                  muted,
                  false),
              0);
          TextView submit =
              btn(
                  "Giriş yap",
                  true,
                  () -> {
                    String u = name.getText().toString().trim();
                    if (u.isEmpty()) {
                      name.setError("Hesap adını gir");
                      return;
                    }
                    if (password.length() == 0) {
                      password.setError("Şifreni gir");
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
                      ? "Bu telefonda Steam’i aç. Steam Guard sekmesindeki kodu alıp buraya dön."
                          + " İstersen Steam bildiriminden giriş isteğini onayla."
                      : "Steam’in e-postana gönderdiği 5 karakterli kodu gir.",
                  16,
                  muted,
                  false),
              14);
          EditText pin = field("5 karakterli kod", false);
          pin.setFilters(
              new android.text.InputFilter[] {
                new android.text.InputFilter.AllCaps(Locale.US),
                new android.text.InputFilter.LengthFilter(5)
              });
          add(b, pin, 16);
          add(
              b,
              btn(
                  "Doğrula",
                  true,
                  () -> {
                    String c = pin.getText().toString().trim().toUpperCase(Locale.US);
                    if (!c.matches("[A-Z0-9]{5}")) {
                      pin.setError("Kodu kontrol et");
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
                    "Yalnızca kendi başlattığın ReqaL Android isteğini onayla ve buraya dön.",
                    15,
                    muted,
                    false),
                12);
        }
        if (s.wanted != 0)
          add(b, btn("Oyunu durdur", true, () -> s.worker.post(() -> s.play(null))), 14);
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
