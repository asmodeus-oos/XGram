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
 */
package com.fahadali.xgram.appearance;

import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.graphics.shapes.RoundedPolygon;

import org.thunderdog.challegram.R;
import org.thunderdog.challegram.theme.ColorId;
import org.thunderdog.challegram.theme.Theme;

/**
 * Appearance › Avatar shape: Material's shapes for the profile photos, next to the rounded corners. They are stored in the
 * same setting ({@link com.fahadali.xgram.XgramSettings#avatarCorners()}): {@link #EACH_ITS_OWN} and the numbers after it.
 * What asks for the corners only (floating buttons, the online dot's place) goes on as for a circle. Main thread only.
 */
public final class XgramAvatarShapes {
  private XgramAvatarShapes () { }

  /** Every chat has one of the shapes, always the same one. */
  public static final int EACH_ITS_OWN = 1000;

  /** The places of those the icon packs have (XgramPackLook). The last two are circles with something more ({@link #beginExtra}). */
  static final int PIXELS = 10, SOFT_SQUARE = 12, HEXAGON = 13, BLOSSOM = 14, TWO_CIRCLES = 15, RING = 16;

  /** Mixed takes the first ones: a face stays whole in them, not in the heart; what came later would change everybody's. */
  private static final int MIXED = 11;

  /** Stored by their place: only add at the end. In a class of its own: nothing is worked out for who has round photos. */
  private static final class Shapes {
    static final RoundedPolygon[] ALL = {
      XgramShapes.COOKIE_9, XgramShapes.CLOVER_4, XgramShapes.CLOVER_8, XgramShapes.SUNNY, XgramShapes.SOFT_BURST, XgramShapes.GEM,
      XgramShapes.ARCH, XgramShapes.SLANTED, XgramShapes.PENTAGON, XgramShapes.GHOSTISH, XgramShapes.PIXEL_CIRCLE, XgramShapes.HEART,
      XgramShapes.SOFT_SQUARE, XgramShapes.HEXAGON, XgramShapes.BLOSSOM, XgramShapes.CIRCLE, XgramShapes.CIRCLE
    };
  }

  private static final @StringRes int[] NAMES = {
    R.string.XgramAvatarCookie, R.string.XgramAvatarClover, R.string.XgramAvatarFlower, R.string.XgramAvatarSun, R.string.XgramAvatarBurst, R.string.XgramAvatarGem,
    R.string.XgramAvatarArch, R.string.XgramAvatarSlanted, R.string.XgramAvatarPentagon, R.string.XgramAvatarGhost, R.string.XgramAvatarPixels, R.string.XgramAvatarHeart,
    R.string.XgramAvatarSquircle, R.string.XgramAvatarHexagon, R.string.XgramAvatarBlossom, R.string.XgramAvatarTwoCircles, R.string.XgramAvatarRing
  };

  public static boolean isShape (int corners) {
    return corners >= EACH_ITS_OWN;
  }

  @StringRes
  public static int name (int corners) {
    final int index = corners - EACH_ITS_OWN - 1;
    return index >= 0 && index < NAMES.length ? NAMES[index] : R.string.XgramAvatarMixed;
  }

  /** {@code corners} and every choice after them. */
  public static int[] withShapes (@NonNull int[] corners) {
    final int[] result = java.util.Arrays.copyOf(corners, corners.length + NAMES.length + 1);
    for (int i = 0; i <= NAMES.length; i++) {
      result[corners.length + i] = EACH_ITS_OWN + i;
    }
    return result;
  }

  /** The number of the shape for the chat, user or group {@code id}, for {@link #build}. */
  public static int indexOf (int corners, long id) {
    final int index = corners - EACH_ITS_OWN - 1;
    if (index >= 0 && index < NAMES.length) {
      return index;
    }
    final long mixed = (id ^ (id >>> 29)) * 0x9E3779B97F4A7C15L; // ids next to each other get shapes that aren't
    return (int) ((mixed >>> 33) % MIXED);
  }

  // Two circles and Ring: the photo is a circle, a little smaller, with a second circle behind it or a line around it

  private static final float SECOND_SCALE = .86f, RING_SCALE = .85f, RING_WIDTH = .036f;
  private static final float SECOND_GAP = .035f;
  private static Paint extraPaint;
  private static final Path crescent = new Path();
  private static float crescentSize;

  public static boolean hasExtra (int index) {
    return index == TWO_CIRCLES || index == RING;
  }

  /**
   * Draws what goes with the photo and makes the canvas smaller for the photo itself; restore it to the returned count
   * afterwards. {@code amount} 1: all of it, 0: only the photo, as large as {@code left} to {@code bottom} (a photo that opens).
   */
  public static int beginExtra (@NonNull Canvas c, int index, float left, float top, float right, float bottom, float amount, @ColorInt int color) {
    final int saveCount = c.save();
    final float size = right - left;
    if (extraPaint == null) {
      extraPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    }
    if (index == RING) {
      final float line = Math.max(1f, size * RING_WIDTH);
      extraPaint.setStyle(Paint.Style.STROKE);
      extraPaint.setStrokeWidth(line);
      extraPaint.setColor(XgramExpressive.withAlpha(color, amount * android.graphics.Color.alpha(color) / 255f));
      c.drawCircle((left + right) / 2f, (top + bottom) / 2f, (size - line) / 2f, extraPaint);
      final float scale = 1f - (1f - RING_SCALE) * amount;
      c.scale(scale, scale, (left + right) / 2f, (top + bottom) / 2f);
    } else {
      if (crescentSize != size) {
        // What the photo leaves of the second circle, with a gap between them: a photo of the same color doesn't run into it
        crescentSize = size;
        final float radius = size * SECOND_SCALE / 2f;
        final Path photo = new Path();
        photo.addCircle(radius, radius, radius + size * SECOND_GAP, Path.Direction.CW);
        crescent.rewind();
        crescent.addCircle(size - radius, size - radius, radius, Path.Direction.CW);
        crescent.op(photo, Path.Op.DIFFERENCE);
      }
      extraPaint.setStyle(Paint.Style.FILL);
      extraPaint.setColor(XgramExpressive.withAlpha(color, amount * android.graphics.Color.alpha(color) / 255f));
      c.translate(left, top);
      c.drawPath(crescent, extraPaint);
      c.translate(-left, -top);
      final float scale = 1f - (1f - SECOND_SCALE) * amount;
      c.scale(scale, scale, left, top);
    }
    return saveCount;
  }

  /** The color of the second circle and of the ring: a light accent (half see-through it looked like a shadow), or a quiet line (an accent ring is an unseen story). */
  public static @ColorInt int extraColor (int index) {
    if (XgramExpressive.isEnabled()) {
      return XgramExpressive.color(index == RING ? XgramExpressive.OUTLINE : XgramExpressive.PRIMARY_CONTAINER) | 0xff000000;
    }
    return index == RING ? Theme.getColor(ColorId.icon) | 0xff000000 : androidx.core.graphics.ColorUtils.blendARGB(Theme.getColor(ColorId.iconActive), Theme.getColor(ColorId.filling), .45f) | 0xff000000;
  }

  /** How far the photo's middle is up and to the left of the avatar's, in parts of its size. */
  public static float middle (int index) {
    return index == TWO_CIRCLES ? (1f - SECOND_SCALE) / 2f : 0f;
  }

  /** The shape with what goes with it, all in {@code paint}'s color: a sample to pick from. */
  public static void drawSample (@NonNull Canvas c, int index, @NonNull RectF rect, @NonNull Path path, @NonNull Paint paint) {
    build(index, rect, 1f, path);
    final int saveCount = hasExtra(index) ? beginExtra(c, index, rect.left, rect.top, rect.right, rect.bottom, 1f, index == RING ? paint.getColor() : XgramExpressive.withAlpha(paint.getColor(), .45f)) : -1;
    c.drawPath(path, paint);
    if (saveCount != -1) {
      c.restoreToCount(saveCount);
    }
  }

  private static final Path[] UNIT = new Path[NAMES.length];
  private static final RectF[] UNIT_BOUNDS = new RectF[NAMES.length];
  private static final RectF to = new RectF();
  private static final Matrix matrix = new Matrix();

  /** The shape as large as {@code rect}, away from the main thread (home screen widgets): shares nothing with {@link #build}. */
  public static Path build (int index, @NonNull RectF rect) {
    final Path unit = new Path(), out = new Path();
    final RectF bounds = new RectF();
    XgramShapes.toPath(Shapes.ALL[index], unit);
    unit.computeBounds(bounds, true);
    final Matrix matrix = new Matrix();
    matrix.setRectToRect(bounds, rect, Matrix.ScaleToFit.FILL);
    unit.transform(matrix, out);
    return out;
  }

  /** The shape as large as {@code rect}, times {@code scale} around its middle (from about 1.7 on it covers all of it). */
  public static void build (int index, @NonNull RectF rect, float scale, @NonNull Path out) {
    if (UNIT[index] == null) {
      UNIT[index] = new Path();
      UNIT_BOUNDS[index] = new RectF();
      XgramShapes.toPath(Shapes.ALL[index], UNIT[index]);
      UNIT[index].computeBounds(UNIT_BOUNDS[index], true);
    }
    final float dx = rect.width() * (scale - 1f) / 2f, dy = rect.height() * (scale - 1f) / 2f;
    to.set(rect.left - dx, rect.top - dy, rect.right + dx, rect.bottom + dy);
    matrix.setRectToRect(UNIT_BOUNDS[index], to, Matrix.ScaleToFit.FILL);
    out.rewind();
    UNIT[index].transform(matrix, out);
  }
}
