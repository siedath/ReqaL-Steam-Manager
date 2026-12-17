package com.reqal.session;

import android.graphics.*;
import android.os.*;
import android.util.LruCache;
import android.widget.ImageView;
import java.io.*;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.concurrent.*;
import okhttp3.*;

final class Artwork {
  private static final Handler main = new Handler(Looper.getMainLooper());
  private static final LruCache<Integer, Bitmap> cached =
      new LruCache<Integer, Bitmap>(16 * 1024 * 1024) {
        protected int sizeOf(Integer k, Bitmap value) {
          return value.getAllocationByteCount();
        }
      };
  private static final Map<Integer, List<WeakReference<ImageView>>> pending = new HashMap<>();
  private static final LruCache<Integer, Long> unavailable = new LruCache<>(256);
  private static OkHttpClient client;
  private static final ExecutorService pool = Executors.newFixedThreadPool(4);

  static String url(int app, int source, String hash) {
    String base =
        source == 0
            ? "shared.fastly.steamstatic.com/store_item_assets/steam/apps/"
            : "cdn.cloudflare.steamstatic.com/steam/apps/";
    if (source == 2)
      return "https://media.steampowered.com/steamcommunity/public/images/apps/"
          + app
          + "/"
          + hash
          + ".jpg";
    return "https://" + base + app + "/header.jpg";
  }

  static void attach(ImageView target, Session.Game game) {
    bind(target, game, false);
  }

  static void icon(ImageView target, Session.Game game) {
    bind(target, game, true);
  }

  private static void bind(ImageView target, Session.Game game, boolean icon) {
    int id = icon ? -game.id : game.id;
    if (Integer.valueOf(id).equals(target.getTag()) && target.getDrawable() != null) return;
    target.setTag(id);
    target.setScaleType(ImageView.ScaleType.CENTER_CROP);
    Bitmap found = cached.get(id);
    target.setImageBitmap(found);
    if (found != null) {
      if (!icon && found.getWidth() <= found.getHeight())
        target.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
      return;
    }
    target.setImageResource(R.drawable.mark);
    target.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
    Long last = unavailable.get(id);
    if (last != null && SystemClock.elapsedRealtime() - last < 120000) {
      target.setTag(null);
      return;
    }
    List<WeakReference<ImageView>> current = pending.get(id);
    if (current != null) {
      current.add(new WeakReference<>(target));
      return;
    }
    if (pending.size() >= 48) {
      target.setTag(null);
      return;
    }
    List<WeakReference<ImageView>> group = new ArrayList<>();
    group.add(new WeakReference<>(target));
    pending.put(id, group);
    if (client == null)
      client =
          new OkHttpClient.Builder()
              .cache(
                  new Cache(
                      new File(target.getContext().getCacheDir(), "covers"), 48L * 1024 * 1024))
              .followRedirects(false)
              .callTimeout(7, TimeUnit.SECONDS)
              .build();
    pool.execute(
        () -> {
          Bitmap bmp = fetch(game, icon);
          main.post(
              () -> {
                List<WeakReference<ImageView>> views = pending.remove(id);
                if (bmp != null) cached.put(id, bmp);
                else unavailable.put(id, SystemClock.elapsedRealtime());
                for (WeakReference<ImageView> weak : views) {
                  ImageView image = weak.get();
                  if (image == null || !Integer.valueOf(id).equals(image.getTag())) continue;
                  if (bmp == null) {
                    image.setTag(null);
                    continue;
                  }
                  image.setScaleType(
                      icon || bmp.getWidth() > bmp.getHeight()
                          ? ImageView.ScaleType.CENTER_CROP
                          : ImageView.ScaleType.CENTER_INSIDE);
                  image.setImageBitmap(bmp);
                }
              });
        });
  }

  static Bitmap fetch(Session.Game game, boolean icon) {
    for (int i : icon ? new int[] {2, 0, 1} : new int[] {0, 1, 2}) {
      if (i == 2 && !game.icon.matches("[a-fA-F0-9]{40}")) continue;
      try (Response r =
          client.newCall(new Request.Builder().url(url(game.id, i, game.icon)).build()).execute()) {
        if (!r.isSuccessful() || r.body() == null || r.body().contentLength() > 1800000) continue;
        InputStream in = r.body().byteStream();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) != -1 && out.size() < 1800000) out.write(buf, 0, n);
        if (out.size() >= 1800000) continue;
        byte[] data = out.toByteArray();
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(data, 0, data.length, opts);
        if (opts.outWidth < 24
            || opts.outHeight < 24
            || opts.outWidth > 2048
            || opts.outHeight > 1200) continue;
        opts.inJustDecodeBounds = false;
        opts.inSampleSize = 1;
        while (opts.outWidth / opts.inSampleSize > (icon ? 360 : 900)) opts.inSampleSize *= 2;
        Bitmap bmp = BitmapFactory.decodeByteArray(data, 0, data.length, opts);
        if (bmp != null) return bmp;
      } catch (Exception ignored) {
      }
    }
    return null;
  }
}
