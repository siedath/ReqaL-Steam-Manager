package com.reqal.session;

final class Progress {
  final int id, baseline;
  final String name;
  final long start, stop;
  final int current;

  Progress(int id, String name, int baseline, long start) {
    this(id, name, baseline, start, -1, -1);
  }

  private Progress(int id, String name, int baseline, long start, long stop, int current) {
    this.id = id;
    this.name = name;
    this.baseline = baseline;
    this.start = start;
    this.stop = stop;
    this.current = current;
  }

  Progress finish(long now) {
    return new Progress(id, name, baseline, start, now, current);
  }

  Progress sample(int minutes) {
    return new Progress(id, name, baseline, start, stop, minutes);
  }

  long seconds(long now) {
    return Math.max(0, (stop < 0 ? now : stop) - start) / 1000;
  }

  String delta() {
    if (current < 0 || baseline < 0) return "Süre verisi bekleniyor";
    int d = current - baseline;
    if (d == 0) return "Henüz artış görünmüyor";
    return (d > 0 ? "+" : "") + d + " dk";
  }

  static Wire play(int app) {
    return app == 0 ? new Wire() : new Wire().msg(1, new Wire().fixed(2, app));
  }
}
