package com.reqal.manager;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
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
  final GridView list;
  final ImageButton mode, gift;
  final LinearLayout dashboard;
  final TextView totalTime;
  long displayed = -1;

  void updateTotal() {
    long seconds = prefs.getLong("ms",0)/1000;
    if (displayed == seconds) return;
    displayed = seconds;
    totalTime.setText(Timeline.duration(seconds*1000,L.en));
  }
  boolean tiles;
  final BaseAdapter adapter;
  final TextView status, count, all, favs, sort, empty, action, gameTitle, time, delta;
  final LinearLayout bar, bannerText;
  final LinearLayout sessionBar;
  final EditText search;
  final int mint, white, gray, dark, surface;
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
    d.setCornerRadius(dp(Math.min(radius,18)));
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
            ? L.t("Bekleniyor", "Pending")
            : new java.text.SimpleDateFormat("dd.MM HH:mm", Locale.US).format(new Date(s.lastSync));
    Progress p = s.progress;
    String previous =
        p == null
            ? ""
            : "\n\n"
                + (p.stop < 0 ? L.t("Aktif", "Active") : L.t("Son", "Last"))
                + L.t(" oturum · ", " session · ")
                + p.name
                + L.t("\nTelefon · ", "\nPhone · ")
                + m.clock(p)
                + "\nSteam · "
                + p.delta();
    return snapshot.size()
        + L.t(" oyun · ", " games · ")
        + played
        + L.t(" oynandı\n", " played\n")
        + (known == 0
            ? L.t("Süre bekleniyor", "Waiting for playtime")
            : NumberFormat.getIntegerInstance(L.en ? Locale.US : Locale.forLanguageTag("tr-TR"))
                    .format(minutes / 60)
                + L.t(" sa ", " h ")
                + minutes % 60
                + L.t(" dk toplam", " min total"))
        + (known < snapshot.size()
            ? "\n"
                + (snapshot.size() - known)
                + L.t(" oyunda süre eksik", " games missing playtime")
            : "")
        + L.t("\nSon eşitleme · ", "\nLast sync · ")
        + sync
        + previous;
  }

  void account() {
    String state =
        s.saved
            ? L.t("Beni hatırla açık · Bu cihazda", "Remember me is on for this device")
            : s.saveError
                ? L.t("Oturum kaydedilemedi", "Could not save session")
                : L.t("Yalnızca bu oturum", "This session only");
    new AlertDialog.Builder(m)
        .setTitle(L.t("Hesabım", "My account"))
        .setMessage(
            s.user
                + "\n"
                + state
                + "\n\n"
                + L.t("ReqaL süresi · ","ReqaL time · ") + totalTime.getText()
                + L.t("\n0.10.0’dan beri bu cihazda oyun kimliği eşleşen süre. Steam’in yazdığı süre farklı olabilir.\n\n",
                    "\nTime on this device with matching game presence since 0.10.0. Steam credit may differ.\n\n")
                + summary()
                + L.t("\n\nSon bağlantı olayları\n", "\n\nRecent connection events\n")
                + L.status(s.reason())
                + "\n\n"
                + L.t(
                    "Durdur, oyun bildirimini sonlandırır. Çıkış yap, kayıtlı oturumu bu cihazdan",
                    "Stop ends game reporting. Signing out removes the saved session")
                + L.t(" siler.", " from this device."))
        .setNeutralButton(
            L.t("Pil ayarları", "Battery settings"),
            (d, w) -> {
              try {
                m.startActivity(
                    new Intent(
                        android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        android.net.Uri.parse("package:" + m.getPackageName())));
              } catch (ActivityNotFoundException e) {
                Toast.makeText(
                        m,
                        L.t(
                            "Ayarlar → Uygulamalar → ReqaL Steam Manager → Pil",
                            "Settings → Apps → ReqaL Steam Manager → Battery"),
                        Toast.LENGTH_LONG)
                    .show();
              }
            })
        .setNegativeButton(L.t("Kapat", "Close"), null)
        .setPositiveButton(L.t("Çıkış yap", "Sign out"), (d, w) -> m.logout(s))
        .show();
  }

  String duration(Session.Game g) {
    if (g.minutes < 0) return L.t("Süre bilgisi yok", "Playtime unavailable");
    return NumberFormat.getIntegerInstance(L.en ? Locale.US : Locale.forLanguageTag("tr-TR"))
            .format(g.minutes / 60)
        + L.t(" sa ", " h ")
        + g.minutes % 60
        + L.t(" dk", " min");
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
      Toast.makeText(
              m,
              s.blocked
                  ? L.t("Başka cihazda oyun açık.", "A game is open on another device.")
                  : L.t("Önce mevcut oyunu durdur.", "Stop the current game first."),
              0)
          .show();
      return;
    }
    LinearLayout content = col();
    pad(content, 20, 18);
    ImageView image = new ImageView(m);
    clip(image, 14);
    Artwork.attach(image, g);
    content.addView(image, -1, dp(125));
    add(content, text(g.name, 21, white, true), 14);
    add(
        content,
        text(duration(g) + L.t("  ·  Steam toplamı", "  ·  Steam total"), 14, mint, true),
        4);
    add(
        content,
        text(
            L.t(
                    "Başlatınca Steam durumun çevrimiçi olabilir. Yapay oyun süresi Steam"
                        + " kurallarına",
                    "Starting may show you as online. Artificial playtime violates Steam rules")
                + L.t(
                    " aykırıdır ve hesabın kısıtlanabilir.",
                    " and may lead to account restrictions."),
            14,
            gray,
            false),
        14);
    ScrollView sheet = new ScrollView(m);
    sheet.addView(content);
    AlertDialog dialog =
        new AlertDialog.Builder(m)
            .setView(sheet)
            .setNegativeButton(L.t("Vazgeç", "Cancel"), null)
            .setPositiveButton(
                L.t("Başlat", "Start"),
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
    mint=m.mint; white=m.ink; gray=m.muted; dark=m.bg; surface=m.panel;
    s = session;
    prefs = m.getSharedPreferences("shelf" + s.steam, 0);
    favorites = m.favTab;
    order = Math.max(0, Math.min(2, prefs.getInt("order", 2)));
    m.root.removeAllViews();
    LinearLayout top = row();
    ImageView mark = new ImageView(m);
    mark.setImageResource(R.drawable.mark);
    clip(mark, 10);
    top.addView(mark, dp(38), dp(38));
    TextView logo = text("  ReqaL", 22, white, true);
    logo.setLetterSpacing(-.04f);
    logo.setSingleLine();
    logo.setAutoSizeTextTypeUniformWithConfiguration(
        12, 22, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
    top.addView(logo, new LinearLayout.LayoutParams(0, dp(44), 1));
    gift = new ImageButton(m);
    gift.setImageResource(R.drawable.gift);
    gift.setContentDescription(L.t("Fırsatlar","Deals"));
    gift.setBackgroundColor(Color.TRANSPARENT);
    top.addView(gift,dp(44),dp(44));
    gift.setOnClickListener(v->m.go(2));
    top.addView(m.language());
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
    pad(refresh, 0, 0);
    refresh.setContentDescription(L.t("Yenile", "Refresh"));
    top.addView(refresh, dp(46), dp(44));
    TextView user =
        tap(
            s.user.isEmpty()
                ? L.t("Hesap", "Account")
                : s.user.substring(0, 1).toUpperCase(Locale.ROOT),
            16,
            this::account);
    user.setBackground(bg(0xff1a3540, 25));
    user.setTextColor(mint);
    user.setContentDescription(L.t("Hesap ve çıkış", "Account and sign out"));
    pad(user, 0, 0);
    top.addView(user, dp(40), dp(40));
    add(m.root, top, 0);
    status = text("", 13, mint, false);
    status.setSingleLine();
    status.setTextColor(0xffa4b6c7);
    status.setEllipsize(TextUtils.TruncateAt.END);
    add(m.root, status, 5);
    dashboard = row();
    dashboard.setBackground(m.gradient(m.deep,m.panel,18));
    pad(dashboard,14,10);
    LinearLayout metric = col();
    add(metric,text(L.t("İstatistikler  ›","Statistics  ›"),12,mint,true),0);
    totalTime = text("",22,white,true);
    totalTime.setSingleLine();
    totalTime.setAutoSizeTextTypeUniformWithConfiguration(12,22,1,android.util.TypedValue.COMPLEX_UNIT_SP);
    metric.addView(totalTime,-1,dp(31));
    updateTotal();
    metric.setOnClickListener(v->m.go(3));
    dashboard.addView(metric,grow());
    TextView offers = tap(L.t("Fırsatlar","Deals"),14,()->m.go(2));
    offers.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.gift,0,0,0);
    offers.setCompoundDrawablePadding(dp(7));
    offers.setBackground(bg(0xff24464a,14));
    dashboard.addView(offers,-2,dp(48));
    add(m.root,dashboard,10);
    sessionBar = row();
    sessionBar.setVisibility(View.GONE);
    sessionBar.setBackground(m.shape(0xff192e3b));
    pad(sessionBar, 12, 8);
    bannerText = col();
    gameTitle = text("", 15, white, true);
    time = text("", 18, mint, true);
    time.setTypeface(Typeface.MONOSPACE);
    delta = text("", 12, gray, false);
    for (TextView t : new TextView[] {gameTitle, time, delta}) {
      t.setSingleLine();
      t.setEllipsize(TextUtils.TruncateAt.END);
      add(bannerText, t, 1);
    }
    sessionBar.addView(bannerText, grow());
    action = tap(L.t("Durdur", "Stop"), 14, () -> s.worker.post(() -> s.play(null)));
    action.setBackground(bg(0xffffbba6, 12));
    action.setTextColor(dark);
    sessionBar.addView(action, dp(78), dp(44));
    add(m.root, sessionBar, 8);
    bar = row();
    TextView heading = text(L.t("Kütüphane", "Library"), 23, white, true);
    heading.setLetterSpacing(-.035f);
    bar.addView(heading);
    count = text("", 14, gray, false);
    bar.addView(count, grow());
    sort = tap("", 13, this::sortMenu);
    sort.setTextColor(mint);
    bar.addView(sort);
    add(m.root, bar, 10);
    search =
        m.field(L.t("Oyun adı veya AppID", "Game name or AppID"), false);
    search.setTextSize(15);
    android.graphics.drawable.Drawable magnifier = m.getDrawable(R.drawable.find);
    magnifier.setBounds(0, 0, dp(19), dp(19));
    search.setCompoundDrawables(magnifier, null, null, null);
    search.setCompoundDrawablePadding(dp(10));
    pad(search, 13, 10);
    search.setBackground(bg(surface, 12));
    search.setSingleLine();
    search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
    search.setText(m.query);
    add(m.root, search, 5);
    LinearLayout chips = row();
    all = tap(L.t("Tümü", "All"), 14, () -> tab(false));
    favs = tap(L.t("Favoriler", "Favorites"), 14, () -> tab(true));
    chips.addView(all, grow());
    chips.addView(favs, grow());
    mode = new ImageButton(m);
    mode.setBackground(m.shape(surface));
    mode.setScaleType(ImageView.ScaleType.CENTER);
    chips.addView(mode, dp(44), dp(44));
    add(m.root, chips, 7);
    list = new GridView(m);
    list.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
    list.setGravity(Gravity.TOP | Gravity.START);
    tiles = prefs.getBoolean("covers", false);
    layoutMode();
    mode.setOnClickListener(btn -> switchMode());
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
            Line line = recycled == null ? null : (Line) recycled.getTag();
            if (line == null || line.card != tiles) line = new Line();
            line.bind(getItem(i));
            return line.view;
          }
        };
    list.setAdapter(adapter);
    list.setSelector(m.shape(0x2276ebc6));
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
    list.setOnItemLongClickListener((parent,v,i,id)->{Hub.goal(m,prefs,shown.get(i));return true;});
    Hub.nav(m);
    m.root.addOnLayoutChangeListener(layout);
    refresh();
  }

  final View.OnLayoutChangeListener layout = (v, l, t, r, b, ol, ot, or, ob) -> resize();

  void resize() {
    int height = m.root.getHeight() - m.root.getPaddingBottom() - m.root.getPaddingTop();
    boolean small = height > 0 && height < dp(445);
    if(m.root.getChildCount()==0)return;
    m.root.getChildAt(m.root.getChildCount()-1).setVisibility(small || search.hasFocus()?View.GONE:View.VISIBLE);
    gift.setVisibility(search.hasFocus() ? View.VISIBLE : View.GONE);
    dashboard.setVisibility(small || search.hasFocus() ? View.GONE : View.VISIBLE);
    boolean hide = (s.active == null && s.wanted == 0) || search.hasFocus() || small;
    bar.setVisibility(search.hasFocus() && small ? View.GONE : View.VISIBLE);
    sessionBar.setVisibility(hide ? View.GONE : View.VISIBLE);
    Session.Game active = s.active;
    if (hide && (active != null || s.wanted != 0)) {
      status.setText(
          L.t("■  Durdur   ·   ", "■  Stop   ·   ")
              + (active == null
                  ? (s.blocked
                      ? L.t("Diğer cihaz bekleniyor", "Waiting for other device")
                      : L.t("Oyun beklemede", "Session paused"))
                  : active.name));
      status.setOnClickListener(v -> s.worker.post(() -> s.play(null)));
    } else {
      status.setOnClickListener(null);
      status.setText(
          "●   "
              + (s.saveError
                  ? L.t("Oturum kaydedilemedi", "Could not save session")
                  : L.status(s.status)));
    }
  }

  void layoutMode() {
    int width = m.getResources().getConfiguration().screenWidthDp;
    int cols = Math.max(2, Math.min(5, (width - 28) / 170));
    list.setNumColumns(tiles ? cols : 1);
    list.setHorizontalSpacing(tiles ? dp(10) : 0);
    list.setVerticalSpacing(tiles ? dp(12) : dp(6));
    list.setPadding(0, dp(10), 0, dp(24));
    mode.setImageResource(tiles ? R.drawable.rows : R.drawable.tiles);
    mode.setContentDescription(
        tiles ? L.t("Liste görünümü", "List view") : L.t("Kapak görünümü", "Cover view"));
  }

  void switchMode() {
    int position = Math.max(0, list.getFirstVisiblePosition());
    tiles = !tiles;
    prefs.edit().putBoolean("covers", tiles).apply();
    layoutMode();
    list.setAdapter(adapter);
    list.setSelection(position);
  }

  class Line {
    final boolean card = tiles;
    LinearLayout view = row(), labels = col();
    ImageView cover = new ImageView(m);
    TextView name = text("", 15, white, true),
        hours = text("", 13, gray, false),
        star = tap("☆", 23, () -> {});

    Line() {
      view.setTag(this);
      if (card) {
        view.setOrientation(LinearLayout.VERTICAL);
        view.setBackground(m.shape(surface));
        pad(view, 5, 5);
        clip(cover, 12);
        int width = m.getResources().getConfiguration().screenWidthDp;
        int cols = Math.max(2, Math.min(5, (width - 28) / 170));
        view.addView(cover, -1, dp(Math.max(64, (int) (((width - 40) / cols - 15) * .467))));
        name.setLines(2);
        name.setTextSize(14);
        name.setEllipsize(TextUtils.TruncateAt.END);
        pad(name, 6, 0);
        add(view, name, 8);
        LinearLayout info = row();
        hours.setTextSize(12);
        pad(hours, 6, 0);
        hours.setMaxLines(2);
        info.addView(hours, grow());
        star.setFocusable(false);
        pad(star, 0, 0);
        info.addView(star, dp(44), dp(44));
        add(view, info, 1);
        return;
      }
      view.setBackground(bg(m.panel,15));
      pad(view, 10, prefs.getBoolean("compact",false)?1:8);
      clip(cover, 10);
      view.addView(cover, dp(54), dp(46));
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
      star.setTextColor(pinned(g) ? 0xffffcd83 : 0xff8da1b5);
      star.setContentDescription(
          g.name
              + (pinned(g)
                  ? L.t(" favorilerden çıkar", ", remove from favorites")
                  : L.t(" favorilere ekle", ", add to favorites")));
      star.setOnClickListener(v -> toggle(g));
      if (card) Artwork.attach(cover, g);
      else Artwork.icon(cover, g);
    }
  }

  void tab(boolean fav) {
    favorites = fav;
    m.favTab = fav;
    filter();
    list.setSelection(0);
  }

  String[] orders = {
    L.t("En çok oynanan", "Most played"), L.t("Son oynanan", "Recently played"), "A – Z"
  };

  void sortMenu() {
    new AlertDialog.Builder(m)
        .setTitle(L.t("Sıralama", "Sort by"))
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
    sort.setText(L.t("Sırala  ⌄", "Sort  ⌄"));
    sort.setContentDescription(L.t("Sırala, ", "Sort, ") + orders[order]);
    count.setText("  " + shown.size());
    all.setBackground(bg(favorites ? 0 : 0xff173937, 12));
    favs.setBackground(bg(favorites ? 0xff173937 : 0, 12));
    all.setSelected(!favorites);
    favs.setSelected(favorites);
    all.setTextColor(favorites ? gray : mint);
    favs.setTextColor(favorites ? mint : gray);
    favs.setText(L.t("Favoriler  ", "Favorites  ") + pins);
    empty.setText(
        s.loading
            ? L.t("Oyunlar yükleniyor…", "Loading games…")
            : favorites && pins == 0
                ? L.t(
                    "Bir oyunun yıldızına dokunarak favorilere ekle.",
                    "Tap the star next to a game to save it here.")
                : L.t("Oyun bulunamadı.", "No games found."));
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
      String title = active == null ? L.t("Oyun beklemede", "Session paused") : active.name;
      if (active == null)
        for (Session.Game game : games)
          if (game.id == target) {
            title = game.name;
            break;
          }
      gameTitle.setText(title);
      boolean timed = active != null && p != null && p.id == active.id;
      time.setText(
          timed
              ? m.clock(p)
              : s.blocked
                  ? L.t("Diğer cihaz bekleniyor", "Waiting for other device")
                  : L.t("Bağlanıyor…", "Connecting…"));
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
