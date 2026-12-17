package com.reqal.manager;

final class L {
  static volatile boolean en;

  static String t(String tr, String english) {
    return en ? english : tr;
  }

  static final String[][] messages = {
    {
      "Steam farklı bir doğrulama yöntemi istiyor. Resmî Steam uygulamasını kontrol et.",
      "Steam needs a different verification method. Check the official Steam app."
    },
    {
      "Android arka plan hizmetini başlatamadı. Uygulamayı tekrar aç.",
      "Android could not start the background service. Reopen the app."
    },
    {
      "Oturum kapandı. Kayıt silinemedi, uygulama verilerini temizle.",
      "Signed out. Clear app storage to remove the saved login."
    },
    {
      "Kayıt okunamadı. Tekrar dene veya kaydı silip giriş yap.",
      "Could not read saved login. Retry or remove it and sign in again."
    },
    {
      "Steam bağlantısı kurulamadı. Daha sonra tekrar dene.",
      "Could not connect to Steam. Try again later."
    },
    {"Steam yeniden giriş istiyor. Hesabınla giriş yap.", "Steam requires a new sign-in."},
    {"Kod geçersiz veya süresi doldu. Yeni kod gir.", "Invalid or expired code. Enter a new code."},
    {"Steam deneme sınırı. Daha sonra tekrar dene.", "Too many attempts. Try again later."},
    {"Steam oyunu göstermedi, yeniden bildirildi", "Game missing on Steam. Retried reporting."},
    {"Steam şifreleme anahtarı kullanılamadı.", "Cannot use the Steam encryption key."},
    {"Kütüphane gecikti, yeniden denenecek.", "Library delayed. Retrying."},
    {"Steam · Çevrimiçi, oyun doğrulanmadı", "Steam · Online, game unconfirmed"},
    {"Steam · Çevrimiçi durum doğrulanmadı", "Steam · Online status unconfirmed"},
    {"Giriş süresi doldu. Yeniden bağlan.", "Sign-in timed out. Reconnect."},
    {"Steam yanıt vermedi. Yeniden dene.", "Steam did not respond. Try again."},
    {"Steam giriş isteğini kabul etmedi.", "Steam declined sign-in."},
    {"Oyun artık kütüphanede görünmüyor.", "This game is no longer in your library."},
    {"Steam · Oyun durumu doğrulanamadı", "Steam · Game status unconfirmed"},
    {"Steam · Durum isteği reddedildi (", "Steam · Status request rejected ("},
    {"Steam · Çevrimdışı veya görünmez", "Steam · Offline or invisible"},
    {"Steam sunucu listesi alınamadı.", "Could not load Steam servers."},
    {"Yanıt gecikti. Yenilemeyi dene.", "Response delayed. Try refreshing."},
    {"Android arka plan süresi doldu.", "Android background time expired."},
    {"Steam · Oyun durumu bekleniyor", "Steam · Waiting for game status"},
    {"Steam · Farklı oyun bildirildi", "Steam · Different game reported"},
    {"Android üzerinden durduruldu", "Stopped by Android"},
    {"Başka bir cihazda oyun açık.", "A game is running on another device."},
    {"Hesap adı veya şifre hatalı.", "Incorrect account name or password."},
    {"Steam · Oyun kimliği eşleşti", "Steam · Game ID matched"},
    {"Steam bağlantısı kuruluyor…", "Connecting to Steam…"},
    {"Steam oturumu sonlandırdı (", "Steam ended the session ("},
    {"Steam geçici giriş hatası (", "Temporary Steam sign-in error ("},
    {"Steam uygulamasından onayla", "Approve in the Steam app"},
    {"Steam sunucuları aranıyor…", "Finding Steam servers…"},
    {" sn sonra tekrar denenecek", " s"},
    {"Steam hesabı doğrulanıyor…", "Verifying Steam account…"},
    {"Steam hesabınla giriş yap", "Sign in to Steam"},
    {"Steam bağlantısı kesildi.", "Steam disconnected."},
    {"Oyun bildirimi durduruldu", "Game reporting stopped"},
    {"Başka cihazda oyun açık.", "A game is open on another device."},
    {"Steam anahtarı alınıyor…", "Getting the Steam key…"},
    {"Steam doğrulama hatası (", "Steam verification error ("},
    {"Steam yanıtı bekleniyor…", "Waiting for Steam…"},
    {"Steam oturumu açılıyor…", "Signing in to Steam…"},
    {"Steam yanıtı okunamadı.", "Could not read the Steam response."},
    {"Başka cihazda oyun açık", "Game open on another device"},
    {"Uygulama yanıt vermedi", "App stopped responding"},
    {"Steam oyun döndürmedi.", "Steam returned no games."},
    {"Hizmet yeniden açıldı", "Service restarted"},
    {"Kütüphane yükleniyor…", "Loading library…"},
    {"Android işlem sonu (", "Android process ended ("},
    {"Steam giriş hatası (", "Steam sign-in error ("},
    {"Hesap doğrulanamadı.", "Account verification failed."},
    {"Bağlantı kesildi · ", "Disconnected · Retrying in "},
    {"Hesap doğrulanıyor…", "Verifying account…"},
    {"Kütüphane hatası (", "Library error ("},
    {"Bağlantı kesildi.", "Disconnected."},
    {"Kod doğrulanıyor…", "Verifying code…"},
    {"E-postadan onayla", "Approve by email"},
    {" · Oyun bekliyor", " · Game pending"},
    {"Steam Guard kodu", "Steam Guard code"},
    {"Oyun durduruldu.", "Game stopped."},
    {"Henüz kayıt yok", "No events yet"},
    {"Bellek yetersiz", "Low memory"},
    {"Uygulama çöktü", "App crashed"},
    {"Çıkış yapıldı.", "Signed out."},
    {"E-posta kodu", "Email code"},
    {"Bağlanıyor…", "Connecting…"},
    {"Steam bağlı", "Connected to Steam"}
  };

  static String status(String value) {
    if (value == null) return "";
    if (!en) return value;
    for (String[] pair : messages)
      if (value.contains(pair[0])) value = value.replace(pair[0], pair[1]);
    return value;
  }
}
