/*
 * This file is a part of XGram, a fork of Telegram X
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package com.fahadali.xgram.appearance;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.fahadali.xgram.XgramSettings;

import org.thunderdog.challegram.R;
import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.theme.ColorId;
import org.thunderdog.challegram.theme.Theme;
import org.thunderdog.challegram.tool.DrawAlgorithms;
import org.thunderdog.challegram.tool.Screen;

import java.util.concurrent.atomic.AtomicLongArray;

import me.vkryl.core.ColorUtils;

/**
 * The shape of message bubbles (Chat style > Bubbles): six ready ones, each with its corners, how softly these run into
 * the sides, and the room beside the words, which grows with the corners. The corner sliders change a shape's corners
 * until another shape is picked.
 */
public final class XgramBubbleShape {
  private XgramBubbleShape () { }

  /** Nothing picked: {@link #ROUND} with Expressive design, the theme's corners in the classic look. */
  public static final int NONE = 0;
  // Saved in the settings: new ones go to the end
  public static final int ROUND = 1, CORNER = 2, PILL = 3, TAIL = 4, SOFT = 5, SQUARE = 6;

  /** In the order they are offered. */
  public static final int[] ALL = {ROUND, CORNER, PILL, TAIL, SOFT, SQUARE};
  /** The same for a slider, with the theme's corners first. */
  public static final int[] WITH_THEME = {NONE, ROUND, CORNER, PILL, TAIL, SOFT, SQUARE};

  // dp, by shape
  private static final float[] RADIUS = {-1f, 20f, 20f, 26f, 18f, 12f, 6f};
  /** Where the bubbles of one sender meet. */
  private static final float[] MERGED = {-1f, 6f, 20f, 26f, 6f, 12f, 2f};
  /** The corner at the sender's side under the last message of a row; -1: as the others. */
  private static final float[] LAST = {-1f, -1f, 4f, -1f, -1f, -1f, -1f};
  /** 0: a plain arc, 1: the longest way from the side into the corner. */
  private static final float[] SMOOTH = {0f, .6f, .6f, .3f, .6f, 1f, .4f};

  /** Over and under the words, over what Telegram X leaves there: the name and the time sat close to the edges. */
  private static final float[] ROOM = {0f, 3f, 3f, 4f, 3f, 3f, 2f};

  /** What is inside a bubble (the tiles of an album, a reply's picture) never gets rounder than this. */
  private static final float INNER_MAX = 8f;

  /** The outline's widths, in tenths of a dp; 0: none. */
  public static final int[] LINES = {0, 5, 10, 15, 20, 25, 30};
  /** The width the outline comes on with when its color is picked first; the one it had, when it only just lost its color. */
  private static int lineStart = 10;

  // The outline's color. Saved in the settings: new ones go to the end
  public static final int LINE_PLAIN = 0, LINE_NONE = 1, LINE_ACCENT = 2, LINE_SECOND = 3, LINE_THIRD = 4,
    LINE_RED = 5, LINE_ORANGE = 6, LINE_YELLOW = 7, LINE_GREEN = 8, LINE_CYAN = 9, LINE_BLUE = 10, LINE_VIOLET = 11, LINE_PINK = 12;

  /** In the order they are offered. */
  public static final int[] LINE_COLORS = {
    LINE_NONE, LINE_PLAIN, LINE_ACCENT, LINE_SECOND, LINE_THIRD,
    LINE_RED, LINE_ORANGE, LINE_YELLOW, LINE_GREEN, LINE_CYAN, LINE_BLUE, LINE_VIOLET, LINE_PINK
  };
  /** The same in the classic look, whose themes have one accent. */
  public static final int[] LINE_COLORS_CLASSIC = {
    LINE_NONE, LINE_PLAIN, LINE_ACCENT,
    LINE_RED, LINE_ORANGE, LINE_YELLOW, LINE_GREEN, LINE_CYAN, LINE_BLUE, LINE_VIOLET, LINE_PINK
  };

  public static int current () {
    final int shape = XgramSettings.instance().bubbleShape();
    if (shape > NONE && shape < RADIUS.length) {
      return shape;
    }
    return XgramExpressive.isEnabled() ? ROUND : NONE;
  }

  /** The ready shape bubbles have now; {@link #NONE} when its corners were changed, or its tail. */
  public static int picked () {
    return isOwn() ? NONE : current();
  }

  /** The corners or the tail were changed by hand. */
  public static boolean isOwn () {
    final XgramSettings settings = XgramSettings.instance();
    return settings.bubbleRadius() >= 0 || settings.bubbleMergeRadius() >= 0 || settings.bubbleTail() != (current() == TAIL);
  }

  /** Takes the shape as it is: corners set by hand go, and only {@link #TAIL} comes with a tail. */
  public static void pick (int shape) {
    final XgramSettings settings = XgramSettings.instance();
    settings.setBubbleShape(shape);
    settings.setBubbleRadius(-1);
    settings.setBubbleMergeRadius(-1);
    settings.setBubbleTail(shape == TAIL);
  }

  public static int nameOf (int shape) {
    switch (shape) {
      case ROUND:
        return R.string.XgramBubbleRound;
      case CORNER:
        return R.string.XgramBubbleCorner;
      case PILL:
        return R.string.XgramBubblePill;
      case TAIL:
        return R.string.XgramBubbleTailed;
      case SOFT:
        return R.string.XgramBubbleSoft;
      case SQUARE:
        return R.string.XgramBubbleSquare;
      default:
        return XgramExpressive.isEnabled() ? R.string.XgramBubbleOwn : R.string.XgramLookTheme;
    }
  }

  // Corners, in dp; -1: the theme's

  public static float radius () {
    final int own = XgramSettings.instance().bubbleRadius();
    return own >= 0 ? own : RADIUS[current()];
  }

  public static float merged () {
    final int own = XgramSettings.instance().bubbleMergeRadius();
    if (own >= 0) {
      return own;
    }
    final int shape = current();
    if (shape == NONE) {
      return -1f;
    }
    // The same as the others in some shapes: then it follows them
    return MERGED[shape] == RADIUS[shape] ? radius() : Math.min(MERGED[shape], radius());
  }

  /** For what is inside a bubble. */
  public static float inner () {
    return Math.min(merged(), INNER_MAX);
  }

  /** The corner at the sender's side under the last message of a row; most shapes have {@code radius} there too. */
  public static float lastOr (float radius) {
    final float last = LAST[current()];
    return last < 0f ? radius : Math.min(last, radius);
  }

  public static float smooth () {
    return SMOOTH[current()];
  }

  /** Room for the corners beside the words, over what Telegram X leaves there. */
  public static float side () {
    return current() == NONE ? 0f : radius() / 5f;
  }

  /** Room above and under the words, over what Telegram X leaves there. */
  public static float room () {
    return ROOM[current()];
  }

  /**
   * Two messages in a row as bubbles of {@code shape} ({@link #NONE}: as they are now, with corners set by hand), in the
   * middle of {@code width} and as tall as {@code height}.
   * On the UI thread; the path and the rect are the caller's, for use over and over.
   */
  public static void drawSample (Canvas c, int shape, float width, float height, Path path, RectF rect, Paint paint, Paint text) {
    final float dp = Screen.dpf(1f), first = 36f * dp, gap = (shape == PILL ? 3f : 2f) * dp, last = 52f * dp, wide = 84f * dp;
    final float scale = height / (first + gap + last);
    final boolean isOwn = shape == NONE;
    final float radius = isOwn ? Math.max(0f, radius()) : RADIUS[shape];
    final float r = radius * dp, merged = (isOwn ? Math.max(0f, merged()) : MERGED[shape]) * dp;
    final float end = (isOwn ? lastOr(radius) : LAST[shape] < 0f ? radius : LAST[shape]) * dp, smooth = isOwn ? smooth() : SMOOTH[shape];
    final boolean hasTail = isOwn ? XgramSettings.instance().bubbleTail() : shape == TAIL;
    final int save = c.save();
    if (Lang.rtl()) { // your own messages are at the left then
      c.scale(-1f, 1f, width / 2f, 0f);
    }
    c.translate((width - wide * scale) / 2f, 0f);
    c.scale(scale, scale);
    path.reset();
    rect.set(0f, 0f, wide, first);
    build(path, rect, r, r, merged, r, smooth, NO_TAIL);
    c.drawPath(path, paint);
    path.reset();
    final float narrow = 14f * dp, line = 5f * dp;
    rect.set(narrow, first + gap, wide, first + gap + last);
    build(path, rect, r, merged, end, r, smooth, hasTail ? TAIL_RIGHT : NO_TAIL);
    c.drawPath(path, paint);
    // The words
    rect.set(17f * dp, (first - line) / 2f, wide - 24f * dp, (first + line) / 2f);
    c.drawRoundRect(rect, line / 2f, line / 2f, text);
    rect.offsetTo(narrow + 17f * dp, first + gap + 17f * dp);
    rect.right = wide - 17f * dp;
    c.drawRoundRect(rect, line / 2f, line / 2f, text);
    rect.offset(0f, 13f * dp);
    rect.right = wide - 34f * dp;
    c.drawRoundRect(rect, line / 2f, line / 2f, text);
    c.restoreToCount(save);
  }

  /** How much further in the time over a photo is, in px: very round corners would cut into its chip otherwise. */
  public static int timeInset () {
    return Math.round(Screen.dpf(Math.max(0f, radius() - 20f)) * .3f);
  }

  /** One message of yours on its own, behind a view of any size; a tail shows as the small corner it comes out of. */
  public static Drawable background (int color) {
    final boolean isPlain = current() == NONE && XgramSettings.instance().bubbleRadius() < 0;
    final float radius = Screen.dpf(isPlain ? 16f : radius());
    final float last = XgramSettings.instance().bubbleTail() || isPlain ? Math.min(Screen.dpf(4f), radius) : Screen.dpf(lastOr(radius()));
    final float smooth = smooth();
    return new Drawable() {
      private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
      private final Path path = new Path();
      private final RectF rect = new RectF();

      {
        paint.setColor(color);
      }

      @Override
      protected void onBoundsChange (@NonNull Rect bounds) {
        rect.set(bounds);
        path.reset();
        final boolean rtl = Lang.rtl();
        build(path, rect, radius, radius, rtl ? radius : last, rtl ? last : radius, smooth, NO_TAIL);
      }

      @Override
      public void draw (@NonNull Canvas c) {
        c.drawPath(path, paint);
      }

      @Override
      public void getOutline (@NonNull Outline outline) {
        outline.setRoundRect(getBounds(), Math.min(radius, Math.min(rect.width(), rect.height()) / 2f));
      }

      @Override
      public void setAlpha (int alpha) {
        paint.setAlpha(alpha);
      }

      @Override
      public void setColorFilter (@Nullable ColorFilter filter) {
        paint.setColorFilter(filter);
      }

      @Override
      @SuppressWarnings("deprecation")
      public int getOpacity () {
        return PixelFormat.TRANSLUCENT;
      }
    };
  }

  /** The outline, in dp. */
  public static float line () {
    return XgramSettings.instance().bubbleLine() / 10f;
  }

  /**
   * The outline's color on your bubbles or on the others; 0: none there. {@link #LINE_PLAIN} is the text's, only fainter: a
   * theme's own outline color is often the one of its background, where nobody would see it.
   */
  public static int lineColor (boolean isOutgoing, int textColor) {
    return lineColor(XgramSettings.instance().bubbleLineColor(isOutgoing), isOutgoing, textColor);
  }

  public static int lineColor (int color, boolean isOutgoing, int textColor) {
    switch (color) {
      case LINE_NONE:
        return 0;
      case LINE_SECOND:
      case LINE_THIRD:
        if (XgramExpressive.isEnabled()) {
          return XgramExpressive.color(color == LINE_SECOND ? XgramExpressive.SECONDARY : XgramExpressive.TERTIARY);
        }
        // the classic look has one accent
      case LINE_ACCENT:
        // the line beside a reply, which is made to be seen on each bubble
        return Theme.getColor(isOutgoing ? ColorId.bubbleOut_chatVerticalLine : ColorId.messageVerticalLine);
      case LINE_RED:
        return accent(color, ColorId.nameRed);
      case LINE_ORANGE:
        return accent(color, ColorId.nameOrange);
      case LINE_YELLOW:
        return accent(color, ColorId.nameYellow);
      case LINE_GREEN:
        return accent(color, ColorId.nameGreen);
      case LINE_CYAN:
        return accent(color, ColorId.nameCyan);
      case LINE_BLUE:
        return accent(color, ColorId.nameBlue);
      case LINE_VIOLET:
        return accent(color, ColorId.nameViolet);
      case LINE_PINK:
        return accent(color, ColorId.namePink);
      default:
        return ColorUtils.alphaColor(.22f, textColor);
    }
  }

  /** The colors of names, which already lean towards the theme's; in Expressive as accents of the theme. */
  private static int accent (int color, int colorId) {
    final int from = Theme.getColor(colorId);
    if (!XgramExpressive.isEnabled()) {
      return from;
    }
    final boolean isDark = Theme.isDark();
    final int place = color - LINE_RED + (isDark ? ACCENTS : 0);
    final long made = accents.get(place); // asked for by each bubble, each time it is drawn
    if (made != 0 && (int) (made >>> 32) == from) {
      return (int) made;
    }
    final int accent = XgramColorSource.accentLike(from, isDark);
    accents.set(place, ((long) from << 32) | (accent & 0xffffffffL));
    return accent;
  }

  private static final int ACCENTS = 8;
  /** What a name's color (the upper half) was made into, light and dark. */
  private static final AtomicLongArray accents = new AtomicLongArray(ACCENTS * 2);

  public static @StringRes int nameOfLine (int color) {
    switch (color) {
      case LINE_NONE:
        return R.string.XgramNone;
      case LINE_ACCENT:
        return R.string.XgramStyleAccentLine;
      case LINE_SECOND:
        return R.string.XgramAccentSecond;
      case LINE_THIRD:
        return R.string.XgramAccentThird;
      case LINE_RED:
        return R.string.XgramColorRed;
      case LINE_ORANGE:
        return R.string.XgramColorOrange;
      case LINE_YELLOW:
        return R.string.XgramColorYellow;
      case LINE_GREEN:
        return R.string.XgramColorGreen;
      case LINE_CYAN:
        return R.string.XgramColorCyan;
      case LINE_BLUE:
        return R.string.XgramColorBlue;
      case LINE_VIOLET:
        return R.string.XgramColorViolet;
      case LINE_PINK:
        return R.string.XgramColorPink;
      default:
        return R.string.XgramStyleLineStandard;
    }
  }

  // An outline that is off, and one without a color on both sides, are the same thing: the settings show and make it so

  /** The color your bubbles or the others have now. */
  public static int pickedLineColor (boolean isOutgoing) {
    final XgramSettings settings = XgramSettings.instance();
    return settings.bubbleLine() == 0 ? LINE_NONE : settings.bubbleLineColor(isOutgoing);
  }

  /** Picks the color of one side; an outline that is off comes on there, and only there. */
  public static void pickLineColor (boolean isOutgoing, int color) {
    final XgramSettings settings = XgramSettings.instance();
    if (settings.bubbleLine() == 0) {
      if (color == LINE_NONE) {
        return;
      }
      settings.setBubbleLineColor(!isOutgoing, LINE_NONE);
      settings.setBubbleLineColor(isOutgoing, color);
      settings.setBubbleLine(lineStart);
      return;
    }
    settings.setBubbleLineColor(isOutgoing, color);
    if (color == LINE_NONE && settings.bubbleLineColor(!isOutgoing) == LINE_NONE) {
      lineStart = settings.bubbleLine();
      settings.setBubbleLine(0);
    }
  }

  /** Picks the width; with no color on either side, both get the standard one. */
  public static void pickLine (int tenths) {
    final XgramSettings settings = XgramSettings.instance();
    if (tenths > 0 && settings.bubbleLineColor(false) == LINE_NONE && settings.bubbleLineColor(true) == LINE_NONE) {
      settings.setBubbleLineColor(false, LINE_PLAIN);
      settings.setBubbleLineColor(true, LINE_PLAIN);
    }
    settings.setBubbleLine(tenths);
  }

  /** Changes with everything about the shape that the corners alone don't tell. */
  public static int key () {
    final XgramSettings settings = XgramSettings.instance();
    return (current() * 2 + (settings.bubbleTail() ? 1 : 0)) * 100 + settings.bubbleLine();
  }

  // The path

  public static final int NO_TAIL = 0, TAIL_LEFT = -1, TAIL_RIGHT = 1;

  /** From the corner a tail is at: how far up the side and along the bottom it goes. A bubble has to have that much. */
  private static final float TAIL_UP = 13f, TAIL_ALONG = 18f;

  /** What the content of a bubble with a tail keeps clear of there: rounder than this, a photo stays inside the tail's curve. */
  public static final float TAIL_CORNER = 18f;

  /**
   * The tail at the right, clockwise from the side: out to its soft tip, back under it, and into the bottom edge. In dp from
   * the corner; three points for each curve, after the first one.
   */
  private static final float[] TAIL_CURVE = {
    0f, -13f,
    0f, -6.5f, 1.8f, -2.8f, 5.6f, -.8f,
    6.5f, -.3f, 6.3f, 0f, 5.4f, .05f,
    .5f, .2f, -4f, -1.2f, -7.2f, -4f,
    -10f, -1.3f, -13.6f, 0f, -18f, 0f
  };

  private static final RectF oval = new RectF();

  /** Whether there is room for a tail. */
  public static boolean fitsTail (float width, float height) {
    return height >= Screen.dp(TAIL_UP) * 2f && width >= Screen.dp(TAIL_ALONG) * 2f;
  }

  /**
   * Adds the bubble to {@code path} as one line around it, tail included.
   *
   * @param smooth 0: arcs, as Telegram X has them
   */
  public static void build (Path path, RectF rect, float topLeft, float topRight, float bottomRight, float bottomLeft, float smooth, int tail) {
    final float budget = Math.max(0f, Math.min(rect.width(), rect.height()) / 2f);
    final boolean isEven = topLeft == topRight && topLeft == bottomRight && topLeft == bottomLeft;
    if (tail == NO_TAIL && (smooth <= 0f || (isEven && topLeft >= budget))) { // a capsule has nothing to smooth
      DrawAlgorithms.buildPath(path, rect, Math.min(topLeft, budget), Math.min(topRight, budget), Math.min(bottomRight, budget), Math.min(bottomLeft, budget));
      return;
    }
    synchronized (oval) {
      addCorner(path, rect.right, rect.top, 0, topRight, smooth, budget);
      if (tail == TAIL_RIGHT) {
        addTail(path, rect.right, rect.bottom, false);
      } else {
        addCorner(path, rect.right, rect.bottom, 1, bottomRight, smooth, budget);
      }
      if (tail == TAIL_LEFT) {
        addTail(path, rect.left, rect.bottom, true);
      } else {
        addCorner(path, rect.left, rect.bottom, 2, bottomLeft, smooth, budget);
      }
      addCorner(path, rect.left, rect.top, 3, topLeft, smooth, budget);
      path.close();
    }
  }

  private static void addTail (Path path, float x, float y, boolean isLeft) {
    final float[] at = TAIL_CURVE;
    final float dp = Screen.dpf(1f);
    if (isLeft) { // the same curves from their other end
      final int last = at.length - 2;
      path.lineTo(x - at[last] * dp, y + at[last + 1] * dp);
      for (int i = last - 2; i >= 4; i -= 6) {
        path.cubicTo(x - at[i] * dp, y + at[i + 1] * dp, x - at[i - 2] * dp, y + at[i - 1] * dp, x - at[i - 4] * dp, y + at[i - 3] * dp);
      }
    } else {
      path.lineTo(x + at[0] * dp, y + at[1] * dp);
      for (int i = 2; i < at.length; i += 6) {
        path.cubicTo(x + at[i] * dp, y + at[i + 1] * dp, x + at[i + 2] * dp, y + at[i + 3] * dp, x + at[i + 4] * dp, y + at[i + 5] * dp);
      }
    }
  }

  /**
   * One corner, clockwise: the side bends into it a while before the arc starts, so there is no point where a straight line
   * turns into a circle (the "corner smoothing" of design programs).
   *
   * @param turn 0: top right, where the path starts, 1: bottom right, 2: bottom left, 3: top left
   * @param budget how much of a side one corner may take
   */
  private static void addCorner (Path path, float x, float y, int turn, float radius, float smooth, float budget) {
    // Along the side that comes in, and along the one that goes out
    final int inX = turn == 0 ? 1 : turn == 2 ? -1 : 0, inY = turn == 1 ? 1 : turn == 3 ? -1 : 0;
    final int outX = -inY, outY = inX;
    final float r = Math.min(radius, budget);
    if (r <= 0f) {
      if (turn == 0) {
        path.moveTo(x, y);
      } else {
        path.lineTo(x, y);
      }
      return;
    }
    float length = (1f + smooth) * r;
    if (length > budget) {
      smooth = Math.max(0f, budget / r - 1f);
      length = budget;
    }
    final double sweep = Math.PI / 2 * (1f - smooth);
    final float chord = (float) (Math.sin(sweep / 2) * r * Math.sqrt(2));
    final double bend = Math.PI / 4 * smooth;
    final float handle = (float) (r * Math.tan((Math.PI / 2 - sweep) / 4));
    final float c = (float) (handle * Math.cos(bend)), d = (float) (c * Math.tan(bend));
    final float b = (length - chord - c - d) / 3f, a = b * 2f;

    final float startX = x - length * inX, startY = y - length * inY;
    if (turn == 0) {
      path.moveTo(startX, startY);
    } else {
      path.lineTo(startX, startY);
    }
    if (smooth > 0f) {
      final float p = a - length, q = a + b - length, s = a + b + c - length;
      path.cubicTo(x + p * inX, y + p * inY, x + q * inX, y + q * inY, x + s * inX + d * outX, y + s * inY + d * outY);
    }
    if (smooth < 1f) {
      final float centerX = x + r * (outX - inX), centerY = y + r * (outY - inY);
      oval.set(centerX - r, centerY - r, centerX + r, centerY + r);
      path.arcTo(oval, -90f + 45f * smooth + 90f * turn, 90f * (1f - smooth));
    }
    if (smooth > 0f) {
      final float p = length - a, q = length - a - b;
      path.cubicTo(x + q * outX, y + q * outY, x + p * outX, y + p * outY, x + length * outX, y + length * outY);
    }
  }
}
