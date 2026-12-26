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
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;

import com.fahadali.xgram.XgramSettings;

import org.thunderdog.challegram.theme.ColorId;
import org.thunderdog.challegram.theme.Theme;

import me.vkryl.core.ColorUtils;

/**
 * Avatars in the theme's colors (Chat style > Avatars; Appearance in the classic look), as Android's themed icons: the
 * photos of people, groups and channels keep their light and shade, from a dark to a light tone of the accent color, and lose
 * their own colors. Off at first. AvatarReceiver draws every avatar between {@link #begin} and a restore.
 */
public final class XgramAvatarTint {
  private XgramAvatarTint () { }

  public static boolean isOn () {
    return XgramSettings.instance().avatarTint();
  }

  private static final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
  private static int madeFromDark, madeFromLight;
  private static float madeFor = -1f;

  /**
   * What is drawn from here on, until the canvas is restored to the returned count, is tinted; {@code amount} 1: all of it, 0:
   * as it is (a photo that is opened gets its colors back on the way).
   */
  public static int begin (@NonNull Canvas c, float left, float top, float right, float bottom, float amount) {
    int dark, light;
    if (XgramExpressive.isEnabled()) {
      // The two tones of a themed icon, whichever is the dark one now
      dark = XgramExpressive.color(XgramExpressive.ON_PRIMARY_CONTAINER) | 0xff000000;
      light = XgramExpressive.color(XgramExpressive.PRIMARY_CONTAINER) | 0xff000000;
      if (androidx.core.graphics.ColorUtils.calculateLuminance(dark) > androidx.core.graphics.ColorUtils.calculateLuminance(light)) {
        // At night the container isn't dark enough for a photo's shadows, and what lies on it has hardly any color
        dark = ColorUtils.fromToArgb(light, 0xff000000, .5f);
        light = XgramExpressive.color(XgramExpressive.PRIMARY) | 0xff000000;
      } else {
        light = ColorUtils.fromToArgb(light, 0xffffffff, .25f); // and by day not light enough for its lights
      }
    } else {
      final int accent = Theme.getColor(ColorId.iconActive) | 0xff000000;
      dark = ColorUtils.fromToArgb(accent, 0xff000000, .65f);
      light = ColorUtils.fromToArgb(accent, 0xffffffff, .55f);
    }
    if (madeFromDark != dark || madeFromLight != light || madeFor != amount) {
      madeFromDark = dark;
      madeFromLight = light;
      madeFor = amount;
      paint.setColorFilter(filter(dark, light, amount));
    }
    return c.saveLayer(left, top, right, bottom, paint);
  }

  /** Black becomes {@code dark}, white {@code light}, and what is between lies between them. */
  private static ColorMatrixColorFilter filter (@ColorInt int dark, @ColorInt int light, float amount) {
    final float[] m = new float[20];
    // How bright red, green and blue look
    final float[] luma = {.2126f, .7152f, .0722f};
    for (int row = 0; row < 3; row++) {
      final int shift = 16 - row * 8;
      final float from = (dark >> shift) & 0xff, to = (light >> shift) & 0xff;
      for (int column = 0; column < 3; column++) {
        m[row * 5 + column] = (to - from) / 255f * luma[column] * amount + (row == column ? 1f - amount : 0f);
      }
      m[row * 5 + 4] = from * amount;
    }
    m[18] = 1f;
    return new ColorMatrixColorFilter(new ColorMatrix(m));
  }
}
