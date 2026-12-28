/*
 * This file is a part of Telegram X
 * Copyright © 2014 (tgx-android@pm.me)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 *
 * File created on 01/07/2024
 */
package org.thunderdog.challegram.player;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.view.animation.AnticipateOvershootInterpolator;

import androidx.annotation.NonNull;

import org.thunderdog.challegram.N;
import org.thunderdog.challegram.component.chat.Waveform;
import org.thunderdog.challegram.core.Background;
import org.thunderdog.challegram.data.TGRecord;
import org.thunderdog.challegram.theme.Theme;
import org.thunderdog.challegram.tool.Fonts;
import org.thunderdog.challegram.tool.Screen;
import org.thunderdog.challegram.tool.Strings;
import org.thunderdog.challegram.tool.UI;

import me.vkryl.android.animator.FactorAnimator;

public class VoiceWaveformView extends View implements FactorAnimator.Target {
  private final Paint textPaint;
  private final int textOffset, textRight;
  private final int waveLeft;

  private final Waveform waveform;

  public VoiceWaveformView (Context context) {
    super(context);

    textPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    textPaint.setTypeface(Fonts.getRobotoRegular());
    textPaint.setTextSize(Screen.dp(15f));
    textOffset = Screen.dp(5f);
    textRight = Screen.dp(39f);
    waveLeft = Screen.dp(10f);

    waveform = new Waveform(null, Waveform.MODE_RECT, false);

    // XGram: TalkBack plays the recording with a double tap on the row; a finger is told apart in onTouchEvent
    preview = new com.fahadali.xgram.chats.XgramVoicePreview(context, this::onPreviewChanged);
    setClickable(true);
    setContentDescription(org.thunderdog.challegram.core.Lang.getString(org.thunderdog.challegram.R.string.PlayPlay));
  }

  // XGram, as Telegram: the recording can be listened to before it is sent. The button at the start plays what is
  // between the handles, and a tap on the waveform plays from there

  private static final int ANIMATOR_WAVEFORM = 0, ANIMATOR_PLAY = 1, ANIMATOR_PLAYED = 2;
  private static final int HANDLE_START = -1, HANDLE_END = 1, SEEKING = 2;
  private static final float PLAY_SIZE = 26f, PLAY_MARGIN = 3f, PLAY_ROOM = 28f;

  private final com.fahadali.xgram.chats.XgramVoicePreview preview;
  private final me.vkryl.android.animator.BoolAnimator playAnimator = new me.vkryl.android.animator.BoolAnimator(ANIMATOR_PLAY, this, me.vkryl.android.AnimatorUtils.DECELERATE_INTERPOLATOR, 160L);
  /** The part that isn't played yet gets lighter. */
  private final me.vkryl.android.animator.BoolAnimator playedAnimator = new me.vkryl.android.animator.BoolAnimator(ANIMATOR_PLAYED, this, me.vkryl.android.AnimatorUtils.DECELERATE_INTERPOLATOR, 160L);
  private @androidx.annotation.Nullable com.fahadali.xgram.appearance.XgramExpressive.Spring playShape;
  private final android.graphics.Path playPath = new android.graphics.Path();
  private float playDrawFactor = -1f;
  private boolean canPlay, isPlayPressed;
  private float seekingTo;
  private String playedStr;
  private int playedSeconds = -1;

  private final Runnable playFrame = new Runnable() {
    @Override
    public void run () {
      preview.checkEnd();
      if (preview.isPlaying()) {
        invalidate();
        postOnAnimation(this);
      }
    }
  };

  private void onPreviewChanged () {
    final boolean isPlaying = preview.isPlaying(), isPlayed = preview.progress() != -1f;
    playAnimator.setValue(isPlaying, true);
    playedAnimator.setValue(isPlayed, isPlayed);
    setContentDescription(org.thunderdog.challegram.core.Lang.getString(isPlaying ? org.thunderdog.challegram.R.string.PlayPause : org.thunderdog.challegram.R.string.PlayPlay));
    removeCallbacks(playFrame);
    if (isPlaying) {
      postOnAnimation(playFrame);
    }
    invalidate();
  }

  @Override
  public boolean performClick () {
    super.performClick();
    if (canPlay && record != null) {
      if (preview.isPlaying()) {
        preview.pause();
      } else {
        preview.play(record.getPath(), -1f);
      }
    }
    return true;
  }

  /** XGram: the app is left. */
  public void pausePreview () {
    preview.pause();
  }

  /** XGram: the recording is sent, deleted or goes on; it can be played again once {@link #processRecord} brings it. */
  public void stopPreview () {
    canPlay = false;
    isPlayPressed = false;
    preview.stop();
  }

  private void drawPlay (Canvas c, int centerY) {
    final boolean m3 = com.fahadali.xgram.appearance.XgramExpressive.isEnabled();
    final int back = m3 ? com.fahadali.xgram.appearance.XgramExpressive.color(com.fahadali.xgram.appearance.XgramExpressive.PRIMARY) : Theme.getColor(org.thunderdog.challegram.theme.ColorId.fillingPositive);
    final int icon = m3 ? com.fahadali.xgram.appearance.XgramExpressive.color(com.fahadali.xgram.appearance.XgramExpressive.ON_PRIMARY) : Theme.getColor(org.thunderdog.challegram.theme.ColorId.fillingPositiveContent);
    final float half = Screen.dp(PLAY_SIZE) / 2f;
    float cx = Screen.dp(PLAY_MARGIN) + half;
    if (isMirrored()) {
      cx = getMeasuredWidth() - cx;
    }
    float radius = half;
    if (m3) {
      // As every play button in Expressive: a circle that turns into a rounded square while it plays
      final float target = playAnimator.getValue() ? 1f : 0f;
      if (playShape == null) {
        playShape = new com.fahadali.xgram.appearance.XgramExpressive.Spring(com.fahadali.xgram.appearance.XgramExpressive.SPATIAL_FAST, target, (s, value) -> invalidate());
      } else if (playShape.getTarget() != target) {
        playShape.animateTo(target);
      }
      radius += (Screen.dp(8f) - half) * Math.max(0f, Math.min(1.2f, playShape.getValue()));
    }
    xgramTrack.set(cx - half, centerY - half, cx + half, centerY + half);
    xgramPaint.setColor(isPlayPressed ? me.vkryl.core.ColorUtils.compositeColor(back, me.vkryl.core.ColorUtils.alphaColor(.12f, icon)) : back);
    c.drawRoundRect(xgramTrack, radius, radius, xgramPaint);
    org.thunderdog.challegram.tool.DrawAlgorithms.drawPlayPause(c, (int) cx, centerY, Screen.dp(8f), playPath, playDrawFactor, playDrawFactor = playAnimator.getFloatValue(), 1f, icon);
  }

  private void drawWaveform (Canvas c, int startX, int centerY) {
    final float played = playedAnimator.getFloatValue();
    if (played == 0f && draggingHandle != SEEKING) {
      waveform.draw(c, 1f, startX, centerY);
      return;
    }
    final float progress = Math.max(0f, draggingHandle == SEEKING ? seekingTo : preview.progress());
    final float endX = startX + calculateWaveformWidth() * progress;
    c.saveLayerAlpha(endX, 0, getMeasuredWidth(), getMeasuredHeight(), (int) (255f * (1f - .65f * (draggingHandle == SEEKING ? 1f : played))));
    waveform.draw(c, 1f, startX, centerY);
    c.restore();
    c.save();
    c.clipRect(0, 0, endX, getMeasuredHeight());
    waveform.draw(c, 1f, startX, centerY);
    c.restore();
  }

  /** How long it is, or how much of it was played. */
  private String timeStr () {
    final float progress = draggingHandle == SEEKING ? seekingTo : preview.progress();
    if (progress == -1f || record == null || seekStr == null) {
      return seekStr;
    }
    final int seconds = (int) (Math.max(0f, progress - trimStart) * record.getDuration());
    if (playedStr == null || playedSeconds != seconds) {
      playedSeconds = seconds;
      playedStr = Strings.buildDuration(seconds);
    }
    return playedStr;
  }

  private static boolean isMirrored () {
    return org.thunderdog.challegram.core.Lang.rtl() && com.fahadali.xgram.appearance.XgramExpressive.isEnabled(); // only there the waveform is drawn mirrored
  }

  @Override
  protected void onDetachedFromWindow () {
    super.onDetachedFromWindow();
    preview.pause();
  }

  public void clearData () {
    stopPreview();
    waveform.setData(null);
    trimStart = 0f;
    trimEnd = 1f;
    draggingHandle = 0;
    invalidate();
  }

  // XGram, as Telegram: two handles on the waveform cut the start and the end off before sending (Android 10+, where
  // the voice note can be cut: XgramVoiceTrim)

  private float trimStart = 0f, trimEnd = 1f;
  private int draggingHandle; // 0: none, or HANDLE_START, HANDLE_END, SEEKING

  public static boolean canTrim () {
    return android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q;
  }

  public float getTrimStart () {
    return trimStart;
  }

  public float getTrimEnd () {
    return trimEnd;
  }

  public boolean isTrimmed () {
    return trimStart > .001f || trimEnd < .999f;
  }

  private float waveStartX () {
    return waveLeft + Screen.dp(PLAY_ROOM) + (com.fahadali.xgram.appearance.XgramExpressive.isEnabled() ? Screen.dp(4f) : 0);
  }

  private float toFraction (float x) {
    if (isMirrored()) {
      x = getMeasuredWidth() - x;
    }
    final int width = calculateWaveformWidth();
    return width > 0 ? Math.max(0f, Math.min(1f, (x - waveStartX()) / width)) : 0f;
  }

  @Override
  public boolean onTouchEvent (android.view.MotionEvent e) {
    if (!canPlay || record == null || calculateWaveformWidth() <= 0) {
      draggingHandle = 0;
      isPlayPressed = false;
      return false;
    }
    final float f = toFraction(e.getX());
    final float x = isMirrored() ? getMeasuredWidth() - e.getX() : e.getX();
    final float playEnd = waveStartX() - Screen.dp(4f);
    if (isPlayPressed) {
      switch (e.getActionMasked()) {
        case android.view.MotionEvent.ACTION_MOVE: {
          if (x > playEnd + Screen.dp(16f)) {
            isPlayPressed = false;
            invalidate();
          }
          break;
        }
        case android.view.MotionEvent.ACTION_UP: {
          isPlayPressed = false;
          invalidate();
          performClick();
          break;
        }
        case android.view.MotionEvent.ACTION_CANCEL: {
          isPlayPressed = false;
          invalidate();
          break;
        }
      }
      return true;
    }
    switch (e.getActionMasked()) {
      case android.view.MotionEvent.ACTION_DOWN: {
        if (x < playEnd) {
          isPlayPressed = true;
          invalidate();
          return true;
        }
        final float slop = Screen.dp(24f) / (float) calculateWaveformWidth();
        final float toStart = Math.abs(f - trimStart), toEnd = Math.abs(f - trimEnd);
        if (canTrim() && record.getDuration() >= 2 && Math.min(toStart, toEnd) <= slop) {
          draggingHandle = toStart < toEnd || (toStart == toEnd && f < trimStart) ? HANDLE_START : HANDLE_END;
          preview.setRange(trimStart, trimEnd); // it stops: what it plays changes
          performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
        } else if (x <= waveStartX() + calculateWaveformWidth()) {
          draggingHandle = SEEKING;
          seekingTo = Math.max(trimStart, Math.min(trimEnd, f));
          invalidate();
        } else {
          return false;
        }
        if (getParent() != null) {
          getParent().requestDisallowInterceptTouchEvent(true);
        }
        return true;
      }
      case android.view.MotionEvent.ACTION_MOVE: {
        if (draggingHandle == 0) {
          return false;
        }
        if (draggingHandle == SEEKING) {
          seekingTo = Math.max(trimStart, Math.min(trimEnd, f));
          invalidate();
          return true;
        }
        final float minGap = Math.max(.05f, 1f / record.getDuration()); // at least a second
        if (draggingHandle < 0) {
          trimStart = Math.max(0f, Math.min(f, trimEnd - minGap));
        } else {
          trimEnd = Math.min(1f, Math.max(f, trimStart + minGap));
        }
        seekStr = Strings.buildDuration(Math.max(1, Math.round(record.getDuration() * (trimEnd - trimStart))));
        invalidate();
        return true;
      }
      case android.view.MotionEvent.ACTION_UP:
      case android.view.MotionEvent.ACTION_CANCEL: {
        final int was = draggingHandle;
        draggingHandle = 0;
        if (was == SEEKING) {
          if (e.getActionMasked() == android.view.MotionEvent.ACTION_UP) {
            // at the very end there is nothing left to hear
            preview.play(record.getPath(), seekingTo < trimEnd - .01f ? seekingTo : trimStart);
          }
        } else if (was != 0) {
          preview.setRange(trimStart, trimEnd);
        }
        invalidate();
        return was != 0;
      }
    }
    return draggingHandle != 0;
  }

  private void drawTrim (Canvas c, int centerY, int height) {
    if (!canTrim() || record == null || record.getDuration() < 2) {
      return;
    }
    final float left = waveStartX(), width = calculateWaveformWidth();
    final float xs = left + width * trimStart, xe = left + width * trimEnd;
    final float half = Math.min(height, Screen.dp(32f)) / 2f;
    final boolean m3 = com.fahadali.xgram.appearance.XgramExpressive.isEnabled();
    final int track = m3 ? com.fahadali.xgram.appearance.XgramExpressive.color(com.fahadali.xgram.appearance.XgramExpressive.SECONDARY_CONTAINER) : Theme.fillingColor();
    final int handle = m3 ? com.fahadali.xgram.appearance.XgramExpressive.color(com.fahadali.xgram.appearance.XgramExpressive.PRIMARY) : Theme.getColor(org.thunderdog.challegram.theme.ColorId.fillingPositive);
    xgramPaint.setColor(me.vkryl.core.ColorUtils.alphaColor(.7f, track));
    if (trimStart > 0f) {
      c.drawRect(left - Screen.dp(2f), centerY - half, xs, centerY + half, xgramPaint);
    }
    if (trimEnd < 1f) {
      c.drawRect(xe, centerY - half, left + width + Screen.dp(2f), centerY + half, xgramPaint);
    }
    xgramPaint.setColor(handle);
    final float w = Screen.dp(draggingHandle == HANDLE_START || draggingHandle == HANDLE_END ? 4f : 3f), r = w / 2f;
    xgramTrack.set(xs - w, centerY - half + Screen.dp(4f), xs, centerY + half - Screen.dp(4f));
    c.drawRoundRect(xgramTrack, r, r, xgramPaint);
    xgramTrack.set(xe, centerY - half + Screen.dp(4f), xe + w, centerY + half - Screen.dp(4f));
    c.drawRoundRect(xgramTrack, r, r, xgramPaint);
  }

  private TGRecord record;
  private String seekStr;

  public void processRecord (final TGRecord record) {
    this.record = record;
    this.seekStr = Strings.buildDuration(record.getDuration());
    this.trimStart = 0f; // XGram
    this.trimEnd = 1f;
    this.draggingHandle = 0;
    stopPreview();
    this.canPlay = true;
    invalidate();

    Background.instance().post(() -> {
      final byte[] waveform = record.getWaveform() != null ? record.getWaveform() : N.getWaveform(record.getPath());
      if (waveform != null) {
        UI.post(() -> setWaveform(record, waveform));
      }
    });
  }

  private final FactorAnimator waveformAnimator = new FactorAnimator(ANIMATOR_WAVEFORM, this, overshoot, OPEN_DURATION);

  private void setWaveform (final TGRecord record, byte[] waveform) {
    if (this.record == null || !this.record.equals(record)) {
      return;
    }
    record.setWaveform(waveform);
    this.waveform.setData(waveform);
    waveformAnimator.forceFactor(0f);
    waveformAnimator.setStartDelay(80L);
    waveformAnimator.animateTo(1f);
    invalidate();
  }

  @Override
  public void onFactorChanged (int id, float factor, float fraction, FactorAnimator callee) {
    if (id == ANIMATOR_WAVEFORM) {
      waveform.setExpand(factor);
    }
    invalidate();
  }


  private int calculateWaveformWidth () {
    return getMeasuredWidth() - waveLeft - Screen.dp(PLAY_ROOM) - Screen.dp(110f) + Screen.dp(55f);
  }

  @Override
  protected void onMeasure (int widthMeasureSpec, int heightMeasureSpec) {
    super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    if (getMeasuredWidth() != 0) {
      waveform.layout(calculateWaveformWidth());
    }
  }

  @Override
  protected void onDraw (@NonNull Canvas c) {
    int width = getMeasuredWidth();
    int height = getMeasuredHeight();
    int centerY = (int) ((float) height * .5f);
    final String timeStr = timeStr(); // XGram

    if (com.fahadali.xgram.appearance.XgramExpressive.isEnabled()) {
      // XGram M3E: the waveform in primary on a secondaryContainer track (a 32dp pill), the duration in labelLarge
      // onSurfaceVariant with tabular figures at the track's end
      final float trackHeight = Math.min(height, Screen.dp(32f));
      xgramTrack.set(0, centerY - trackHeight / 2f, width, centerY + trackHeight / 2f);
      xgramPaint.setColor(com.fahadali.xgram.appearance.XgramExpressive.color(com.fahadali.xgram.appearance.XgramExpressive.SECONDARY_CONTAINER));
      c.drawRoundRect(xgramTrack, trackHeight / 2f, trackHeight / 2f, xgramPaint);
      if (timeStr != null) {
        final android.text.TextPaint label = com.fahadali.xgram.appearance.XgramM3Content.labelLargeEndPaint(com.fahadali.xgram.appearance.XgramExpressive.color(com.fahadali.xgram.appearance.XgramExpressive.ON_SURFACE_VARIANT));
        final String features = label.getFontFeatureSettings();
        label.setFontFeatureSettings("'tnum'");
        final boolean rtl = org.thunderdog.challegram.core.Lang.rtl();
        final float baseline = centerY - (label.ascent() + label.descent()) / 2f;
        if (rtl) {
          label.setTextAlign(Paint.Align.LEFT);
          c.drawText(timeStr, Screen.dp(12f), baseline, label);
          label.setTextAlign(Paint.Align.RIGHT);
        } else {
          c.drawText(timeStr, width - Screen.dp(12f), baseline, label);
        }
        label.setFontFeatureSettings(features);
      }
      final int saveCount = c.save();
      if (org.thunderdog.challegram.core.Lang.rtl()) {
        c.scale(-1f, 1f, width / 2f, centerY);
      }
      drawWaveform(c, (int) waveStartX(), centerY);
      drawTrim(c, centerY, height); // XGram
      c.restoreToCount(saveCount);
      drawPlay(c, centerY);
      return;
    }

    if (timeStr != null) {
      textPaint.setColor(Theme.textAccentColor());
      c.drawText(timeStr, width - textRight, centerY + textOffset, textPaint);
    }

    drawWaveform(c, (int) waveStartX(), centerY);
    drawTrim(c, centerY, height); // XGram
    drawPlay(c, centerY);
  }

  private final Paint xgramPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final android.graphics.RectF xgramTrack = new android.graphics.RectF();

  private static final AnticipateOvershootInterpolator overshoot = new AnticipateOvershootInterpolator(3.0f);

  private static final long OPEN_DURATION = 350L;
}
