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

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.drinkless.tdlib.TdApi;
import org.thunderdog.challegram.R;
import org.thunderdog.challegram.component.sticker.TGStickerObj;
import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.loader.ImageReceiver;
import org.thunderdog.challegram.loader.gif.GifFile;
import org.thunderdog.challegram.loader.gif.GifReceiver;
import org.thunderdog.challegram.telegram.Tdlib;
import org.thunderdog.challegram.theme.ThemeInvalidateListener;
import org.thunderdog.challegram.tool.Screen;

import java.util.ArrayList;
import java.util.List;

import me.vkryl.core.lambda.Destroyable;

/**
 * The filters of a group's topic search: Open and Closed (one or neither), then the icons the group's topics use most
 * (one or none), as Telegram's own topic search offers them. M3 filter chips, as Activity's (XgramActivityChips): 32dp
 * with 8dp corners in a row that scrolls sideways, each taking taps over the row's whole height. Tapping a chosen chip
 * takes the filter away again.
 */
@SuppressLint("ViewConstructor")
public final class XgramTopicFilterChips extends HorizontalScrollView implements Destroyable, ThemeInvalidateListener {
  public interface Listener {
    void onTopicFilterChanged (int state, long iconCustomEmojiId);
  }

  public static final int STATE_ALL = 0, STATE_OPEN = 1, STATE_CLOSED = 2;

  private static final float ROW_HEIGHT = 48f, CHIP_HEIGHT = 32f, ICON_CHIP_WIDTH = 44f, ICON = 20f, GAP = 8f, SIDE = 16f, VERTICAL = 4f;

  /** The row's height in px. */
  public static int height () {
    return Screen.dp(ROW_HEIGHT + VERTICAL * 2);
  }

  private final Tdlib tdlib;
  private final Listener listener;
  private final LinearLayout row;
  private final XgramM3Sessions.ChipView open, closed;
  private final FrameLayout openWrap, closedWrap;
  private final List<IconChip> icons = new ArrayList<>();
  private int state = STATE_ALL;
  private long iconId;

  public XgramTopicFilterChips (Context context, Tdlib tdlib, Listener listener) {
    super(context);
    this.tdlib = tdlib;
    this.listener = listener;
    setHorizontalScrollBarEnabled(false);
    setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
    setClipToPadding(false);
    final int direction = Lang.rtl() ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR;
    setLayoutDirection(direction);
    row = new LinearLayout(context);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setLayoutDirection(direction);
    row.setPadding(Screen.dp(SIDE), Screen.dp(VERTICAL), Screen.dp(SIDE), Screen.dp(VERTICAL));
    open = new XgramM3Sessions.ChipView(context, R.string.XgramTopicFilterOpen);
    openWrap = wrap(context, open, ViewGroup.LayoutParams.WRAP_CONTENT, v -> choose(state == STATE_OPEN ? STATE_ALL : STATE_OPEN, iconId));
    closed = new XgramM3Sessions.ChipView(context, R.string.XgramTopicFilterClosed);
    closedWrap = wrap(context, closed, ViewGroup.LayoutParams.WRAP_CONTENT, v -> choose(state == STATE_CLOSED ? STATE_ALL : STATE_CLOSED, iconId));
    addView(row, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
    applyStates();
  }

  /** The chip in a 48dp tall wrap that takes its taps and passes its pressed state to it (its state layer shows). */
  private FrameLayout wrap (Context context, View chip, int width, View.OnClickListener onClick) {
    FrameLayout wrap = new FrameLayout(context);
    chip.setClickable(false);
    chip.setFocusable(false);
    chip.setDuplicateParentStateEnabled(true);
    wrap.addView(chip, new FrameLayout.LayoutParams(width, Screen.dp(CHIP_HEIGHT), Gravity.CENTER_VERTICAL));
    wrap.setOnClickListener(onClick);
    wrap.setFocusable(true);
    LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Screen.dp(ROW_HEIGHT));
    if (row.getChildCount() > 0) {
      params.setMarginStart(Screen.dp(GAP));
    }
    row.addView(wrap, params);
    return wrap;
  }

  /** The icons used most in this group, after Open and Closed; they come once, when the server has answered. */
  public void setIcons (@NonNull TdApi.Sticker[] stickers) {
    if (!icons.isEmpty()) {
      return;
    }
    for (TdApi.Sticker sticker : stickers) {
      if (!(sticker.fullType instanceof TdApi.StickerFullTypeCustomEmoji)) {
        continue;
      }
      final long id = ((TdApi.StickerFullTypeCustomEmoji) sticker.fullType).customEmojiId;
      if (id == 0) {
        continue;
      }
      final IconChip chip = new IconChip(getContext(), tdlib, sticker, id);
      icons.add(chip);
      chip.wrap = wrap(getContext(), chip, Screen.dp(ICON_CHIP_WIDTH), v -> choose(state, iconId == id ? 0 : id));
      chip.wrap.setContentDescription(Lang.getString(R.string.XgramTopicIcon) + (sticker.emoji != null ? " " + sticker.emoji : ""));
      if (isShown() && !XgramMotion.reduce()) {
        chip.wrap.setAlpha(0f);
        chip.wrap.animate().alpha(1f).setDuration(XgramAppMotion.springDuration(XgramExpressive.EFFECTS_DEFAULT)).setInterpolator(XgramAppMotion.spring(XgramExpressive.EFFECTS_DEFAULT)).start();
      }
    }
    applyStates();
  }

  /** No filter, without telling the listener (the search is closing, or looks at one person's messages now). */
  public void clear () {
    state = STATE_ALL;
    iconId = 0;
    applyStates();
    scrollTo(Lang.rtl() ? Math.max(0, row.getWidth() - getWidth()) : 0, 0);
  }

  private void choose (int state, long iconId) {
    this.state = state;
    this.iconId = iconId;
    applyStates();
    listener.onTopicFilterChanged(state, iconId);
  }

  private void applyStates () {
    open.setChecked(state == STATE_OPEN, false);
    openWrap.setSelected(state == STATE_OPEN);
    closed.setChecked(state == STATE_CLOSED, false);
    closedWrap.setSelected(state == STATE_CLOSED);
    for (IconChip chip : icons) {
      chip.setChecked(chip.id == iconId);
      if (chip.wrap != null) {
        chip.wrap.setSelected(chip.id == iconId);
      }
    }
  }

  /** The chips' colours are read when drawn: a theme change only repaints them. */
  @Override
  public void onThemeInvalidate (boolean isTempUpdate) {
    open.invalidate();
    closed.invalidate();
    for (IconChip chip : icons) {
      chip.invalidate();
    }
  }

  @Override
  public void performDestroy () {
    for (IconChip chip : icons) {
      chip.performDestroy();
    }
  }

  /** An icon as a filter chip: outlined, or on the chosen container; the icon says what it is, so there is no check. */
  private static final class IconChip extends View implements Destroyable {
    final long id;
    @Nullable FrameLayout wrap;
    private final TGStickerObj sticker;
    private final ImageReceiver image;
    private final GifReceiver gif;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final XgramExpressive.Spring spring = new XgramExpressive.Spring(XgramExpressive.EFFECTS_FAST, 0f, (s, value) -> invalidate());
    private boolean checked;

    IconChip (Context context, Tdlib tdlib, TdApi.Sticker sticker, long id) {
      super(context);
      this.id = id;
      this.sticker = new TGStickerObj(tdlib, sticker, null, sticker.fullType);
      this.sticker.setPreviewOptimizationMode(GifFile.OptimizationMode.EMOJI_PREVIEW);
      image = new ImageReceiver(this, 0);
      gif = new GifReceiver(this);
      image.requestFile(this.sticker.getImage());
      gif.requestFile(this.sticker.getPreviewAnimation());
      setForeground(XgramAppMotion.ThemedRipple.ofRole(XgramExpressive.ON_SURFACE_VARIANT, null, new XgramExpressive.MorphDrawable(0xff000000, XgramExpressive.CORNER_S, Float.NaN)));
    }

    void setChecked (boolean checked) {
      if (this.checked == checked) {
        return;
      }
      this.checked = checked;
      if (getWindowToken() != null && getWidth() > 0) {
        spring.animateTo(checked ? 1f : 0f);
      } else {
        spring.setValue(checked ? 1f : 0f);
      }
      invalidate();
    }

    @Override
    protected void onSizeChanged (int w, int h, int oldw, int oldh) {
      super.onSizeChanged(w, h, oldw, oldh);
      final int size = Screen.dp(ICON), left = (w - size) / 2, top = (h - size) / 2;
      image.setBounds(left, top, left + size, top + size);
      gif.setBounds(left, top, left + size, top + size);
    }

    @Override
    protected void onAttachedToWindow () {
      super.onAttachedToWindow();
      image.attach();
      gif.attach();
    }

    @Override
    protected void onDetachedFromWindow () {
      super.onDetachedFromWindow();
      image.detach();
      gif.detach();
    }

    @Override
    public void performDestroy () {
      image.destroy();
      gif.destroy();
    }

    @Override
    protected void onDraw (@NonNull Canvas c) {
      final float on = Math.max(0f, Math.min(1f, spring.getValue()));
      final float radius = Screen.dpf(XgramExpressive.CORNER_S);
      if (on < 1f) {
        final float stroke = Screen.dpf(1f);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(stroke);
        paint.setColor(XgramExpressive.withAlpha(XgramExpressive.color(XgramExpressive.OUTLINE_VARIANT), 1f - on));
        rect.set(stroke / 2f, stroke / 2f, getWidth() - stroke / 2f, getHeight() - stroke / 2f);
        c.drawRoundRect(rect, radius - stroke / 2f, radius - stroke / 2f, paint);
      }
      if (on > 0f) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(XgramExpressive.withAlpha(XgramExpressive.color(XgramExpressive.SECONDARY_CONTAINER), on));
        rect.set(0, 0, getWidth(), getHeight());
        c.drawRoundRect(rect, radius, radius, paint);
      }
      if (sticker.needThemedColorFilter()) {
        final int tint = XgramExpressive.color(checked ? XgramExpressive.ON_SECONDARY_CONTAINER : XgramExpressive.ON_SURFACE_VARIANT);
        image.setPorterDuffColorFilter(tint);
        gif.setPorterDuffColorFilter(tint);
      }
      if (gif.needPlaceholder()) {
        image.draw(c);
      }
      gif.draw(c);
    }

    @Override
    public void onInitializeAccessibilityNodeInfo (AccessibilityNodeInfo info) {
      super.onInitializeAccessibilityNodeInfo(info);
      info.setCheckable(true);
      info.setChecked(checked);
    }
  }
}
