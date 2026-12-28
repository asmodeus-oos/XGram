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
import android.text.TextDirectionHeuristics;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.loader.ComplexReceiver;
import org.thunderdog.challegram.util.text.Text;

/**
 * Right to left (Urdu, Arabic, Persian, Hebrew) for views that Telegram X draws itself. Their positions are counted from
 * the start; Telegram X mirrored the icons and photos, but not the texts.
 */
public final class XgramRtl {
  private XgramRtl () { }

  /** Draws a text that starts at {@code x}, counted from the start of a view {@code viewWidth} wide. */
  public static void draw (@NonNull Canvas c, @NonNull Text text, int x, int y, float alpha, @Nullable ComplexReceiver receiver, int viewWidth) {
    if (Lang.rtl()) {
      final int end = viewWidth - x;
      text.xgramSetAlignRight(true);
      text.draw(c, end - Math.max(1, text.getWidth()), end, 0, y, null, alpha, receiver);
    } else {
      text.draw(c, x, y, null, alpha, receiver);
    }
  }

  /** A left to right text inside an Urdu line: its first and last sign ("@", "!", "?") stay on their own side. */
  public static @NonNull String mark (@NonNull String text) {
    return Lang.rtl() && !text.isEmpty() && isLtr(text) ? LRM + text + LRM : text;
  }

  public static boolean isLtr (@NonNull String text) {
    return !TextDirectionHeuristics.FIRSTSTRONG_LTR.isRtl(text, 0, text.length());
  }

  public static final String LRM = "\u200E";

  /** From here on everything is drawn mirrored; {@link #unflip} each text and picture. The caller restores the canvas. */
  public static boolean flip (@NonNull Canvas c, int viewWidth) {
    if (Lang.rtl()) {
      c.scale(-1f, 1f, viewWidth / 2f, 0f);
      return true;
    }
    return false;
  }

  /** Back to normal for one thing at {@code left}, {@code width} wide: it stays in its mirrored place, readable. */
  public static int unflip (@NonNull Canvas c, boolean isFlipped, float left, float width) {
    if (!isFlipped) {
      return -1;
    }
    final int saveCount = c.save();
    c.scale(-1f, 1f, left + width / 2f, 0f);
    return saveCount;
  }

  public static void restore (@NonNull Canvas c, int saveCount) {
    if (saveCount != -1) {
      c.restoreToCount(saveCount);
    }
  }
}
