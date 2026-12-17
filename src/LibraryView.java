package com.reqal.session;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.text.NumberFormat;
import java.util.*;

final class LibraryView {
  final Main m;
  final Session s;
  final SharedPreferences prefs;
  final ArrayList<Session.Game> shown = new ArrayList<>();
  final ListView list;
  final BaseAdapter adapter;
  final TextView status, count, all, favs, sort, empty, action, gameTitle, time, delta;
  final LinearLayout bar, bannerText;
  final LinearLayout sessionBar;
  final EditText search;
  final int mint = 0xff60efc3,
      white = 0xfff4f7fb,
      gray = 0xff9aaec1,
      dark = 0xff0a111c,
      surface = 0xff152131;
  int order;
  boolean favorites;
  Progress previous;
  List<Session.Game> rendered;

  int dp(int x) {
    return m.dp(x);
  }

  TextView text(String s, int size, int color, boolean bold) {
    return m.label(s, size, color, bold);
  }

  LinearLayout row() {
    return m.box(true);
  }

  LinearLayout col() {
    return m.box(false);
  }

  LinearLayout.LayoutParams grow() {
    return new LinearLayout.LayoutParams(0, -2, 1);
  }

  void pad(View v, int h, int y) {
    v.setPadding(dp(h), dp(y), dp(h), dp(y));
  }

  void add(LinearLayout b, View v, int gap) {
    m.add(b, v, gap);
  }

  GradientDrawable bg(int color, int radius) {
    GradientDrawable d = m.shape(color);
    d.setCornerRadius(dp(radius));
    return d;
  }

  TextView tap(String label, int size, Runnable r) {
    TextView t = text(label, size, white, true);
    t.setGravity(Gravity.CENTER);
    pad(t, 10, 8);
    t.setMinHeight(dp(40));
    t.setOnClickListener(v -> r.run());
    return t;
  }

  void clip(View v, int radius) {
    v.setBackground(bg(surface, radius));
    v.setClipToOutline(true);
  }

  String summary() {
    int known = 0, played = 0;
    long minutes = 0;
    List<Session.Game> snapshot = s.games;
    for (Session.Game g : snapshot)
      if (g.minutes >= 0) {
        known++;
        minutes += g.minutes;
        if (g.minutes > 0) played++;
      }
    String sync =
        s.lastSync == 0
            ? "Bekleniyor"
            : new java.text.SimpleDateFormat("dd.MM HH:mm", Locale.US).format(new Date(s.lastSync));
    Progress p = s.progress;
    String previous =
        p == null
            ? ""
            : "\n\n"
                + (p.stop < 0 ? "Aktif" : "Son")
                + " oturum · "
                + p.name
                + "\nTelefon · "
                + m.clock(p)
                + "\nSteam · "
                + p.delta();
    return snapshot.size()
        + " oyun · "
        + played
        + " oynandı\n"
        + (known == 0
            ? "Süre bekleniyor"
            : NumberFormat.getIntegerInstance(new Locale("tr", "TR")).format(minutes / 60)
                + " sa "
                + minutes % 60
                + " dk toplam")
        + (known < snapshot.size() ? "\n" + (snapshot.size() - known) + " oyunda süre eksik" : "")
        + "\nSon eşitleme · "
        + sync
        + previous;
  }

  void account() {
    String state =
        s.saved
            ? "Beni hatırla açık · Bu cihazda"
            : s.saveError ? "Oturum kaydedilemedi" : "Yalnızca bu oturum";
    new AlertDialog.Builder(m)
        .setTitle("Hesabım")
        .setMessage(
            s.user
                + "\n"
                + state
                + "\n\n"
                + summary()
                + "\n\nSon bağlantı olayları\n"
                + s.reason()
                + "\n\n"
                + "Durdur, oyun bildirimini sonlandırır. Çıkış yap, kayıtlı oturumu bu cihazdan"
                + " siler.")
        .setNeutralButton(
            "Pil ayarları",
            (d, w) -> {
              try {
                m.startActivity(
                    new Intent(
                        android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        android.net.Uri.parse("package:" + m.getPackageName())));
              } catch (ActivityNotFoundException e) {
                Toast.makeText(m, "Ayarlar → Uygulamalar → ReqaL → Pil", Toast.LENGTH_LONG).show();
              }
            })
        .setNegativeButton("Kapat", null)
        .setPositiveButton("Çıkış yap", (d, w) -> m.logout(s))
        .show();
  }

  String duration(Session.Game g) {
    if (g.minutes < 0) return "Süre bilgisi yok";
    return NumberFormat.getIntegerInstance(new Locale("tr", "TR")).format(g.minutes / 60)
        + " sa "
        + g.minutes % 60
        + " dk";
  }

  boolean pinned(Session.Game g) {
    return prefs.getBoolean("p" + g.id, false);
  }

  void toggle(Session.Game g) {
    prefs.edit().putBoolean("p" + g.id, !pinned(g)).apply();
    filter();
  }

  void choose(Session.Game g) {
    if (s.active != null || s.wanted != 0 || s.blocked) {
      Toast.makeText(m, s.blocked ? "Başka cihazda oyun açık." : "Önce mevcut oyunu durdur.", 0)
          .show();
      return;
    }
    LinearLayout content = col();
    pad(content, 20, 12);
    ImageView image = new ImageView(m);
    clip(image, 14);
    Artwork.attach(image, g);
    content.addView(image, -1, dp(125));
    add(content, text(g.name, 21, white, true), 14);
    add(content, text(duration(g) + "  ·  Steam toplamı", 14, mint, true), 4);
    add(
        content,
        text(
            "Başlatınca Steam durumun çevrimiçi olabilir. Yapay oyun süresi Steam kurallarına"
                + " aykırıdır ve hesabın kısıtlanabilir.",
            14,
            gray,
            false),
        14);
    AlertDialog dialog =
        new AlertDialog.Builder(m)
            .setView(content)
            .setNegativeButton("Vazgeç", null)
            .setPositiveButton(
                "Başlat",
                (d, w) -> {
                  search.setText("");
                  search.clearFocus();
                  s.worker.post(() -> s.play(g));
                })
            .create();
    dialog.setOnShowListener(
        dialogInterface -> {
          search.clearFocus();
          m.getSystemService(android.view.inputmethod.InputMethodManager.class)
              .hideSoftInputFromWindow(search.getWindowToken(), 0);
        });
    dialog.show();
    dialog.getWindow().setBackgroundDrawable(bg(surface, 20));
    dialog.getButton(-1).setTextColor(mint);
    dialog.getButton(-2).setTextColor(gray);
  }

  LibraryView(Main activity, Session session) {
    m = activity;
    s = session;
    prefs = m.getSharedPreferences("shelf" + s.steam, 0);
    order = Math.max(0, Math.min(2, prefs.getInt("order", 2)));
    m.root.removeAllViews();
    LinearLayout top = row();
    ImageView mark = new ImageView(m);
    mark.setImageResource(R.drawable.mark);
    clip(mark, 10);
    top.addView(mark, dp(38), dp(38));
    TextView logo = text("  ReqaL", 22, white, true);
    logo.setLetterSpacing(-.04f);
    top.addView(logo, grow());
    TextView refresh =
        tap(
            "↻",
            23,
            () ->
                s.worker.post(
                    () -> {
                      s.checkPresence();
                      s.load();
                    }));
    refresh.setContentDescription("Yenile");
    top.addView(refresh, dp(46), dp(44));
    TextView user =
        tap(
            s.user.isEmpty() ? "Hesap" : s.user.substring(0, 1).toUpperCase(Locale.ROOT),
            16,
            this::account);
    user.setBackground(bg(0xff183e39, 25));
    user.setTextColor(mint);
    user.setContentDescription("Hesap ve çıkış");
    pad(user, 0, 0);
    top.addView(user, dp(40), dp(40));
    add(m.root, top, 0);
    status = text("", 13, mint, false);
    status.setSingleLine();
    status.setEllipsize(TextUtils.TruncateAt.END);
    add(m.root, status, 5);
    sessionBar = row();
    sessionBar.setVisibility(View.GONE);
    sessionBar.setBackground(bg(surface, 14));
    pad(sessionBar, 12, 8);
    bannerText = col();
    gameTitle = text("", 15, white, true);
    time = text("", 14, mint, true);
    time.setTypeface(Typeface.MONOSPACE);
    delta = text("", 12, gray, false);
    for (TextView t : new TextView[] {gameTitle, time, delta}) {
      t.setSingleLine();
      t.setEllipsize(TextUtils.TruncateAt.END);
      add(bannerText, t, 1);
    }
    sessionBar.addView(bannerText, grow());
    action = tap("Durdur", 14, () -> s.worker.post(() -> s.play(null)));
    action.setBackground(bg(0xfffbddd7, 12));
    action.setTextColor(dark);
    sessionBar.addView(action, dp(78), dp(44));
    add(m.root, sessionBar, 8);
    bar = row();
    TextView heading = text("Kütüphane", 21, white, true);
    bar.addView(heading);
    count = text("", 14, gray, false);
    bar.addView(count, grow());
    sort = tap("", 13, this::sortMenu);
    sort.setTextColor(mint);
    bar.addView(sort);
    add(m.root, bar, 10);
    search = m.field("Oyun, kısaltma veya AppID ara", false);
    search.setTextSize(15);
    pad(search, 13, 10);
    search.setBackground(bg(surface, 12));
    search.setSingleLine();
    search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
    search.setText(m.query);
    add(m.root, search, 5);
    LinearLayout chips = row();
    all = tap("Tümü", 14, () -> tab(false));
    favs = tap("★  Favoriler", 14, () -> tab(true));
    chips.addView(all);
    chips.addView(favs);
    add(m.root, chips, 6);
    list = new ListView(m);
    list.setDivider(null);
    list.setVerticalScrollBarEnabled(false);
    list.setClipToPadding(false);
    list.setPadding(0, 0, 0, dp(24));
    empty = text("", 15, gray, false);
    empty.setGravity(Gravity.CENTER);
    m.root.addView(empty, new LinearLayout.LayoutParams(-1, 0, 1));
    m.root.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
    adapter =
        new BaseAdapter() {
          public int getCount() {
            return shown.size();
          }

          public Session.Game getItem(int i) {
            return shown.get(i);
          }

          public long getItemId(int i) {
            return getItem(i).id;
          }

          public boolean hasStableIds() {
            return true;
          }

          public View getView(int i, View recycled, ViewGroup parent) {
            Line line = recycled == null ? new Line() : (Line) recycled.getTag();
            line.bind(getItem(i));
            return line.view;
          }
        };
    list.setAdapter(adapter);
    list.setEmptyView(empty);
    list.setOnItemClickListener((p, v, i, id) -> choose(shown.get(i)));
    search.addTextChangedListener(
        new TextWatcher() {
          public void beforeTextChanged(CharSequence x, int a, int b, int c) {}

          public void afterTextChanged(Editable x) {}

          public void onTextChanged(CharSequence x, int a, int b, int c) {
            m.query = x.toString();
            filter();
            list.setSelection(0);
          }
        });
    search.setOnFocusChangeListener((v, focus) -> resize());
    search.setOnEditorActionListener(
        (v, id, e) -> {
          search.clearFocus();
          m.getSystemService(android.view.inputmethod.InputMethodManager.class)
              .hideSoftInputFromWindow(v.getWindowToken(), 0);
          return true;
        });
    m.root.setFocusableInTouchMode(true);
    m.root.requestFocus();
    m.root.addOnLayoutChangeListener(layout);
    refresh();
  }

  final View.OnLayoutChangeListener layout = (v, l, t, r, b, ol, ot, or, ob) -> resize();

  void resize() {
    int height = m.root.getHeight() - m.root.getPaddingBottom() - m.root.getPaddingTop();
    boolean small = height > 0 && height < dp(445);
    boolean hide = (s.active == null && s.wanted == 0) || search.hasFocus() || small;
    sessionBar.setVisibility(hide ? View.GONE : View.VISIBLE);
    Session.Game active = s.active;
    if (hide && (active != null || s.wanted != 0)) {
      status.setText(
          "■  Durdur   ·   "
              + (active == null
                  ? (s.blocked ? "Diğer cihaz bekleniyor" : "Oyun beklemede")
                  : active.name));
      status.setOnClickListener(v -> s.worker.post(() -> s.play(null)));
    } else {
      status.setOnClickListener(null);
      status.setText("●   " + (s.saveError ? "Oturum kaydedilemedi" : s.status));
    }
  }

  class Line {
    LinearLayout view = row(), labels = col();
    ImageView cover = new ImageView(m);
    TextView name = text("", 15, white, true),
        hours = text("", 13, gray, false),
        star = tap("☆", 23, () -> {});

    Line() {
      view.setTag(this);
      pad(view, 0, 5);
      clip(cover, 10);
      view.addView(cover, dp(38), dp(38));
      name.setMaxLines(2);
      name.setEllipsize(TextUtils.TruncateAt.END);
      labels.setPadding(dp(12), 0, 0, 0);
      add(labels, name, 0);
      add(labels, hours, 3);
      view.addView(labels, grow());
      star.setFocusable(false);
      pad(star, 0, 0);
      view.addView(star, dp(44), dp(48));
    }

    void bind(Session.Game g) {
      name.setText(g.name);
      Session.Game active = s.active;
      boolean now = active != null && active.id == g.id;
      name.setTextColor(now ? mint : white);
      hours.setText(duration(g));
      star.setText(pinned(g) ? "★" : "☆");
      star.setTextColor(pinned(g) ? 0xffffce74 : gray);
      star.setContentDescription(g.name + (pinned(g) ? " favorilerden çıkar" : " favorilere ekle"));
      star.setOnClickListener(v -> toggle(g));
      Artwork.icon(cover, g);
    }
  }

  void tab(boolean fav) {
    favorites = fav;
    filter();
    list.setSelection(0);
  }

  String[] orders = {"En çok oynanan", "Son oynanan", "A – Z"};

  void sortMenu() {
    new AlertDialog.Builder(m)
        .setTitle("Sıralama")
        .setSingleChoiceItems(
            orders,
            order,
            (d, i) -> {
              order = i;
              prefs.edit().putInt("order", i).apply();
              filter();
              list.setSelection(0);
              d.dismiss();
            })
        .show();
  }

  void filter() {
    shown.clear();
    String q = Search.key(m.query);
    int pins = 0;
    for (Session.Game g : s.games) {
      boolean pin = pinned(g);
      if (pin) pins++;
      if ((!favorites || pin) && Search.matches(g.searchKey, g.id, q)) shown.add(g);
    }
    if (order == 1) shown.sort((a, b) -> Long.compare(b.recent, a.recent));
    if (order == 2) shown.sort((a, b) -> a.searchKey.compareTo(b.searchKey));
    sort.setText("Sırala  ⌄");
    sort.setContentDescription("Sırala, " + orders[order]);
    count.setText("  " + shown.size());
    all.setBackground(bg(favorites ? 0 : 0xff163832, 12));
    favs.setBackground(bg(favorites ? 0xff163832 : 0, 12));
    all.setSelected(!favorites);
    favs.setSelected(favorites);
    all.setTextColor(favorites ? gray : mint);
    favs.setTextColor(favorites ? mint : gray);
    favs.setText("★  Favoriler  " + pins);
    empty.setText(
        s.loading
            ? "Oyunlar yükleniyor…"
            : favorites && pins == 0
                ? "Bir oyunun yıldızına dokunarak favorilere ekle."
                : "Oyun bulunamadı.");
    adapter.notifyDataSetChanged();
    resize();
  }

  void refresh() {
    Progress p = s.progress;
    List<Session.Game> games = s.games;
    Session.Game active = s.active;
    int target = s.wanted;
    m.timer = null;
    if (active != null || target != 0) {
      String title = active == null ? "Oyun beklemede" : active.name;
      if (active == null)
        for (Session.Game game : games)
          if (game.id == target) {
            title = game.name;
            break;
          }
      gameTitle.setText(title);
      boolean timed = active != null && p != null && p.id == active.id;
      time.setText(timed ? m.clock(p) : s.blocked ? "Diğer cihaz bekleniyor" : "Bağlanıyor…");
      delta.setVisibility(timed ? View.VISIBLE : View.GONE);
      if (timed) {
        delta.setText("Steam · " + p.delta());
        m.timer = time;
      }
    }
    if (rendered != games || previous != p || games.isEmpty()) {
      rendered = games;
      previous = p;
      filter();
    }
    resize();
  }
}
