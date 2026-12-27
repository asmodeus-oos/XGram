/*
 * This file is a part of XGram, a fork of Telegram X
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 *
 * The motion follows androidx.compose.material3 LoadingIndicator (Apache License 2.0,
 * Copyright The Android Open Source Project): seven expressive shapes morph into each other,
 * each morph driven by a spring (damping 0.6, stiffness 200, visibility threshold 0.1) every 650 ms,
 * while the whole indicator turns once every 4666 ms.
 */
package com.fahadali.xgram.appearance;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;

import androidx.graphics.shapes.Morph;

/** Material 3 Expressive indeterminate loading indicator, drawn straight on a Canvas (main thread only). */
public final class XgramLoadingIndicator {
  public static final long MORPH_INTERVAL_MS = 650L;
  public static final long GLOBAL_ROTATION_MS = 4666L;
  /** Active indicator 38dp inside its 48dp container. */
  public static final float ACTIVE_INDICATOR_SCALE = 38f / 48f;

  private static final float MORPH_STIFFNESS = 200f;
  private static final float MORPH_DAMPING = .6f;
  private static final float MORPH_VISIBILITY_THRESHOLD = .1f;
  /** Time after which Compose considers the morph spring settled and snaps it to 1 (estimateAnimationDurationMillis). */
  private static final float MORPH_SETTLE_SECONDS = settleSeconds(MORPH_STIFFNESS, MORPH_DAMPING, MORPH_VISIBILITY_THRESHOLD);

  private static final Path path = new Path();
  private static final Matrix matrix = new Matrix();
  private static Paint paint;

  private XgramLoadingIndicator () { }

  /**
   * @param activeSizePx size of the active indicator (38dp in a 48dp container)
   * @param elapsedMs time since the indicator started
   */
  public static void draw (Canvas c, float cx, float cy, float activeSizePx, int color, long elapsedMs) {
    draw(c, cx, cy, activeSizePx, color, elapsedMs, XgramLoadingShapes.current());
  }

  /** In the shapes of {@code set} ({@link XgramLoadingShapes}). */
  public static void draw (Canvas c, float cx, float cy, float activeSizePx, int color, long elapsedMs, int set) {
    if (activeSizePx <= 0f || Color.alpha(color) == 0) {
      return;
    }
    final Morph[] morphs = XgramLoadingShapes.morphs(set);
    if (morphs == null || morphs.length == 0) {
      return;
    }
    final long t = Math.max(0L, elapsedMs);
    if (set == XgramLoadingShapes.PIXELS) {
      drawPixels(c, cx, cy, activeSizePx, color, t);
      return;
    }
    if (set == XgramLoadingShapes.TWO_CIRCLES) {
      drawTwoCircles(c, cx, cy, activeSizePx, color, t);
      return;
    }
    final long cycle = t / MORPH_INTERVAL_MS;
    final float local = (float) (t % MORPH_INTERVAL_MS) / 1000f;
    final float progress = local >= MORPH_SETTLE_SECONDS ? 1f : XgramExpressive.springProgress(MORPH_STIFFNESS, MORPH_DAMPING, local);
    final Morph morph = morphs[(int) (cycle % morphs.length)];
    final float rotation = 90f * progress + (float) ((90L * cycle) % 360L) + 360f * ((float) (t % GLOBAL_ROTATION_MS) / (float) GLOBAL_ROTATION_MS);

    final boolean outline = set == XgramLoadingShapes.OUTLINES;
    final float line = outline ? Math.max(1f, activeSizePx * .09f) : 0f;
    XgramShapes.toPath(morph, progress, path);
    XgramShapes.fit(path, cx, cy, activeSizePx * XgramLoadingShapes.scale(set) - line, rotation, matrix);

    final Paint paint = paint(color);
    if (outline) {
      paint.setStyle(Paint.Style.STROKE);
      paint.setStrokeWidth(line);
      c.drawPath(path, paint);
      paint.setStyle(Paint.Style.FILL);
    } else {
      c.drawPath(path, paint);
    }
  }

  private static Paint paint (int color) {
    if (paint == null) {
      paint = new Paint(Paint.ANTI_ALIAS_FLAG);
      paint.setStyle(Paint.Style.FILL);
      paint.setStrokeJoin(Paint.Join.ROUND);
    }
    paint.setColor(color);
    return paint;
  }

  // Pixels: eight of them in a ring, a bright one going round with a tail behind it. In steps, as pixels do

  private static final long PIXEL_STEP_MS = 95L;
  private static final int[] PIXEL_X = {0, 1, 2, 2, 2, 1, 0, 0}, PIXEL_Y = {0, 0, 0, 1, 2, 2, 2, 1};
  private static final float[] PIXEL_TAIL = {1f, .8f, .62f, .46f, .32f, .22f, .22f, .22f};

  private static void drawPixels (Canvas c, float cx, float cy, float size, int color, long t) {
    final float whole = size * .84f; // three to a side
    final float gap = Math.max(1f, Math.round(whole * .07f)), pixel = Math.max(1f, Math.round((whole - 2f * gap) / 3f));
    final float left = Math.round(cx - (3f * pixel + 2f * gap) / 2f), top = Math.round(cy - (3f * pixel + 2f * gap) / 2f);
    final int head = (int) (t / PIXEL_STEP_MS % PIXEL_X.length);
    final float alpha = Color.alpha(color) / 255f;
    for (int i = 0; i < PIXEL_X.length; i++) {
      final int behind = (head - i + PIXEL_X.length) % PIXEL_X.length;
      final float x = left + PIXEL_X[i] * (pixel + gap), y = top + PIXEL_Y[i] * (pixel + gap);
      c.drawRect(x, y, x + pixel, y + pixel, paint(XgramExpressive.withAlpha(color, alpha * PIXEL_TAIL[behind])));
    }
  }

  // Two circles: they trade places half a turn at a time, on the spring the shapes change on; the one behind is lighter

  private static void drawTwoCircles (Canvas c, float cx, float cy, float size, int color, long t) {
    final long cycle = t / MORPH_INTERVAL_MS;
    final float local = (float) (t % MORPH_INTERVAL_MS) / 1000f;
    final float progress = local >= MORPH_SETTLE_SECONDS ? 1f : XgramExpressive.springProgress(MORPH_STIFFNESS, MORPH_DAMPING, local);
    final double angle = Math.toRadians(180f * progress + 180f * (cycle % 2) + 360f * ((float) (t % GLOBAL_ROTATION_MS) / (float) GLOBAL_ROTATION_MS) + 45f);
    // Together in the middle of a turn, apart at its ends
    final float apart = size * (.19f - .09f * (float) Math.sin(Math.PI * Math.max(0f, Math.min(1f, progress))));
    final float dx = (float) Math.cos(angle) * apart, dy = (float) Math.sin(angle) * apart;
    final float radius = size * .31f;
    c.drawCircle(cx + dx, cy + dy, radius, paint(XgramExpressive.withAlpha(color, .45f * Color.alpha(color) / 255f)));
    c.drawCircle(cx - dx, cy - dy, radius, paint(color));
  }

  /** Port of the under-damped branch of Compose's spring duration estimate (unit displacement, no velocity). */
  private static float settleSeconds (float stiffness, float dampingRatio, float threshold) {
    final double w = Math.sqrt(stiffness);
    if (dampingRatio >= 1f) {
      return Float.MAX_VALUE;
    }
    final double r = -dampingRatio * w;
    final double wd = w * Math.sqrt(1.0 - dampingRatio * dampingRatio);
    final double c2 = -r / wd;
    final double amplitude = Math.sqrt(1.0 + c2 * c2);
    return (float) (Math.log(threshold / amplitude) / r);
  }
}
