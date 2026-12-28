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
package com.fahadali.xgram.chats;

import org.thunderdog.challegram.theme.ThemeManager;
import com.fahadali.xgram.appearance.XgramExpressive;
import com.fahadali.xgram.appearance.XgramAmoled;
import org.thunderdog.challegram.theme.Theme;
import android.graphics.Matrix;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.Build;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.fahadali.xgram.appearance.XgramFrost;

import org.thunderdog.challegram.tool.Screen;

/**
 * Message box and sending › Floating message box: the field and the reply above it lie on the messages, which go on under
 * them, without the bar behind (MessagesController.xgramIsBoxFloating). This draws one of those parts.
 */
public final class XgramFloatingBox {
  private XgramFloatingBox () { }

  private static final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private static final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private static final Path line = new Path();
  private static final RectF lineRect = new RectF();
  private static final Matrix lineMatrix = new Matrix();
  private static int shadowRadius;

  /**
   * {@code shape} in {@code color} with a soft shadow and a thin outline (a bubble of the same colour may lie under it, and on
   * black no shadow shows); with Frosted bars on, the messages under it shine through.
   *
   * @param joinTop    how far it has grown together with the part above it (0..1): no shadow on that one
   * @param joinBottom another part goes on right below, and draws the line between the two
   */
  public static void draw (@NonNull Context context, @NonNull Canvas c, @NonNull Path shape, @NonNull RectF bounds, @ColorInt int color, @Nullable XgramFrost.Panel frost, float joinTop, boolean joinBottom) {
    final int saved = c.save();
    final float around = Screen.dp(12f);
    c.clipRect(bounds.left - around, bounds.top - around * (1f - joinTop), bounds.right + around, bounds.bottom + (joinBottom ? 0f : around));
    drawSurface(context, c, shape, bounds, color, frost);
    final float width = Math.max(1, Screen.dp(1f)), half = width / 2f;
    lineRect.set(bounds.left + half, bounds.top + half, bounds.right - half, joinBottom ? bounds.bottom + width : bounds.bottom - half);
    if (lineRect.width() > 0f && lineRect.height() > 0f && lineMatrix.setRectToRect(bounds, lineRect, Matrix.ScaleToFit.FILL)) {
      shape.transform(lineMatrix, line);
      linePaint.setStyle(Paint.Style.STROKE);
      linePaint.setStrokeWidth(width);
      linePaint.setColor((Theme.textAccentColor() & 0xffffff) | (outlineAlpha() << 24));
      c.drawPath(line, linePaint);
    }
    c.restoreToCount(saved);
  }

  /** The floating bar's at the bottom of the main screen: the two look the same. */
  public static @ColorInt int color () {
    return !XgramExpressive.isEnabled() ? Theme.fillingColor() :
      XgramExpressive.color(XgramAmoled.floatingRole(ThemeManager.instance().isCurrentThemeDark() ? XgramExpressive.SURFACE_CONTAINER_HIGH : XgramExpressive.SURFACE_CONTAINER_LOWEST));
  }

  /** In a light theme the shadow does most of it, on black only the outline shows. */
  private static int outlineAlpha () {
    return ThemeManager.instance().isCurrentThemeDark() ? 0x24 : 0x0f; // 14%, 6%
  }

  private static void drawSurface (@NonNull Context context, @NonNull Canvas c, @NonNull Path shape, @NonNull RectF bounds, @ColorInt int color, @Nullable XgramFrost.Panel frost) {
    final int radius = Screen.dp(5f);
    if (shadowRadius != radius && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) { // below, shadows only work in software
      shadowRadius = radius;
      paint.setShadowLayer(radius, 0f, Screen.dp(1f), 0x24000000);
    }
    paint.setColor(color | 0xff000000);
    if (frost != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && XgramFrost.on(context)) {
      // The shadow only goes around it: under a see-through part it would darken the middle
      final int save = c.save();
      c.clipOutPath(shape);
      c.drawPath(shape, paint);
      c.restoreToCount(save);
      if (frost.draw(c, shape, bounds, color)) {
        return;
      }
    }
    c.drawPath(shape, paint);
  }
}
