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
  private static int shadowRadius;

  /** {@code shape} in {@code color} with a soft shadow; with Frosted bars on, the messages under it shine through. */
  public static void draw (@NonNull Context context, @NonNull Canvas c, @NonNull Path shape, @NonNull RectF bounds, @ColorInt int color, @Nullable XgramFrost.Panel frost) {
    final int radius = Screen.dp(3f);
    if (shadowRadius != radius && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) { // below, shadows only work in software
      shadowRadius = radius;
      paint.setShadowLayer(radius, 0f, Screen.dp(1f), 0x33000000);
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
