package com.reqal.session;

import android.content.Context;
import android.graphics.*;
import android.view.View;

final class Dial extends View {
  private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);

  Dial(Context c) {
    super(c);
  }

  @Override
  protected void onDraw(Canvas canvas) {
    super.onDraw(canvas);
    float w = getWidth(), h = getHeight();
    pen.setStyle(Paint.Style.FILL);
    pen.setShader(
        new LinearGradient(
            0,
            0,
            w,
            h,
            new int[] {0xff142336, 0xff153445, 0xff10423f},
            null,
            Shader.TileMode.CLAMP));
    canvas.drawRoundRect(0, 0, w, h, h * .12f, h * .12f, pen);
    pen.setShader(null);
    canvas.save();
    canvas.clipRect(0, 0, w, h);
    canvas.translate(w * .72f, h * .52f);
    float r = Math.min(w * .24f, h * .42f);
    pen.setStrokeCap(Paint.Cap.ROUND);
    pen.setStyle(Paint.Style.STROKE);
    for (int i = 0; i < 5; i++) {
      pen.setStrokeWidth(1.5f);
      pen.setColor(0x2457edca);
      canvas.drawCircle(0, 0, r * (1.18f + i * .24f), pen);
    }
    pen.setStrokeWidth(r * .075f);
    pen.setColor(0x3042bfaf);
    canvas.drawCircle(0, 0, r, pen);
    pen.setColor(0xff62efc5);
    canvas.drawArc(-r, -r, r, r, -90, 234, false, pen);
    for (int angle = 0; angle < 60; angle++) {
      pen.setStrokeWidth(angle % 5 == 0 ? r * .025f : r * .012f);
      pen.setColor(angle % 5 == 0 ? 0xffd4fff5 : 0x8872bfb5);
      canvas.drawLine(0, -r * .84f, 0, -r * (angle % 5 == 0 ? .72f : .8f), pen);
      canvas.rotate(6);
    }
    pen.setColor(0xffecfffb);
    pen.setStrokeWidth(r * .065f);
    canvas.drawLine(-r * .32f, -r * .25f, 0, 0, pen);
    canvas.drawLine(0, 0, r * .46f, -r * .4f, pen);
    pen.setStyle(Paint.Style.FILL);
    pen.setColor(0xff62efc5);
    canvas.drawCircle(0, 0, r * .075f, pen);
    canvas.restore();
    pen.setColor(0xff69f2ca);
    for (int i = 0; i < 14; i++) {
      float x = w * .085f + i * w * .024f;
      float dy =
          (float) (h * (.04 + .11 * Math.pow(Math.sin(i * .86), 2) + .06 * Math.sin(i * .32)));
      pen.setStrokeWidth(w * .011f);
      canvas.drawLine(x, h * .53f - dy, x, h * .53f + dy, pen);
    }
  }
}
