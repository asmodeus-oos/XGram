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

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.thunderdog.challegram.R;
import org.thunderdog.challegram.tool.Drawables;
import org.thunderdog.challegram.tool.Screen;

/**
 * The unread reactions badge's icon (chat and topic rows): the newest reaction itself in its own colours once known
 * (XgramUnreadReaction), else Telegram X's heart. New votes on your polls use the same badge with a poll icon when
 * there is no unread reaction. The heart and the poll icon take the badge's tint.
 */
public final class XgramReactionBadgeDrawable extends Drawable {
  private static final float SIZE_DP = 16f, EMOJI_DP = 14f;

  private final Drawable heart = Drawables.get(R.drawable.baseline_favorite_14);
  private @Nullable Drawable poll;
  private boolean showsPoll;
  private @Nullable Drawable emoji;
  private @Nullable String emojiCode;
  private @Nullable ColorFilter colorFilter;
  private int alpha = 255;

  /** True when the icon changed (the row redraws). */
  public boolean setEmoji (@Nullable String code) {
    if (java.util.Objects.equals(code, emojiCode)) {
      return false;
    }
    emojiCode = code;
    emoji = code != null ? Drawables.emojiDrawable(code) : null;
    return true;
  }

  /** New poll votes instead of a reaction. True when the icon changed (the row redraws). */
  public boolean setPoll (boolean showsPoll) {
    if (this.showsPoll == showsPoll) {
      return false;
    }
    this.showsPoll = showsPoll;
    if (showsPoll && poll == null) {
      poll = Drawables.get(R.drawable.baseline_poll_16);
    }
    return true;
  }

  @Override
  public int getMinimumWidth () {
    return Screen.dp(SIZE_DP);
  }

  @Override
  public int getMinimumHeight () {
    return Screen.dp(SIZE_DP);
  }

  @Override
  public void draw (@NonNull Canvas c) {
    final int box = Screen.dp(SIZE_DP);
    final Drawable glyph = showsPoll ? poll : heart;
    if (emoji != null && !showsPoll) {
      final int size = Screen.dp(EMOJI_DP), inset = (box - size) / 2;
      emoji.setBounds(inset, inset, inset + size, inset + size);
      emoji.setAlpha(alpha);
      emoji.draw(c);
    } else if (glyph != null) {
      final int w = showsPoll ? Screen.dp(EMOJI_DP) : glyph.getMinimumWidth(), h = showsPoll ? w : glyph.getMinimumHeight();
      final int left = (box - w) / 2, top = (box - h) / 2;
      glyph.setBounds(left, top, left + w, top + h);
      glyph.setColorFilter(colorFilter);
      glyph.setAlpha(alpha);
      glyph.draw(c);
    }
  }

  @Override
  public void setAlpha (int alpha) {
    this.alpha = alpha;
  }

  @Override
  public int getAlpha () {
    return alpha;
  }

  @Override
  public void setColorFilter (@Nullable ColorFilter colorFilter) {
    this.colorFilter = colorFilter; // the badge's tint: the heart and the poll icon, an emoji keeps its colours
  }

  @Nullable
  @Override
  public ColorFilter getColorFilter () {
    return colorFilter;
  }

  @Override
  @SuppressWarnings("deprecation")
  public int getOpacity () {
    return PixelFormat.TRANSLUCENT;
  }
}
