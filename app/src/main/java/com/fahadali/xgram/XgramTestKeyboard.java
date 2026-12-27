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
package com.fahadali.xgram;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.Insets;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.WindowInsets;
import android.view.WindowInsetsAnimation;
import android.view.animation.LinearInterpolator;
import android.view.animation.PathInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;

import org.thunderdog.challegram.tool.Screen;
import org.thunderdog.challegram.unsorted.Settings;

import java.util.Collections;

/**
 * For testing, off unless {@code xgram_test_keyboard} is set: a stand-in for the keyboard, for a place that has none (the
 * simulator). F5 opens and closes it. The app gets the same calls in the same order as from Android: the animation is
 * prepared, the insets come with the keyboard in them, the animation starts right before the next frame is drawn and goes
 * on for 285 ms on Android's own curve. A line in the log says when frames were drawn meanwhile, and where the keyboard was.
 */
public final class XgramTestKeyboard {
  private XgramTestKeyboard () { }

  private static final float HEIGHT = 300f;
  private static final long DURATION = 285L;

  private static int state; // 0: not asked yet, 1: off, 2: on
  private static int height;

  private static boolean isOn () {
    if (state == 0) {
      state = Settings.instance().pmc().getBoolean("xgram_test_keyboard", false) ? 2 : 1;
    }
    return state == 2;
  }

  /** To compare: drawing stops as the keyboard comes and goes, as it did up to 0.30.0. */
  public static boolean holdsDrawing () {
    return isOn() && Settings.instance().pmc().getBoolean("xgram_test_keyboard_hold", false);
  }

  /** To compare: pages make room a frame late, as they did up to 1838.652. */
  public static boolean isLate () {
    return isOn() && Settings.instance().pmc().getBoolean("xgram_test_keyboard_late", false);
  }

  /**
   * With {@code xgram_test_keyboard_push}: Android sees the keyboard as lying over the window, not as room the window has
   * made, and pushes the window up when the field with the cursor is under it (some phones do so in every mode). Only
   * where private fields can be reached, as in the simulator.
   */
  private static void push (View root) {
    if (!Settings.instance().pmc().getBoolean("xgram_test_keyboard_push", false)) {
      return;
    }
    try {
      final Object viewRoot = root.getRootView().getParent();
      final java.lang.reflect.Field info = viewRoot.getClass().getDeclaredField("mAttachInfo");
      info.setAccessible(true);
      final Object attachInfo = info.get(viewRoot);
      final java.lang.reflect.Field visible = attachInfo.getClass().getDeclaredField("mVisibleInsets");
      visible.setAccessible(true);
      ((android.graphics.Rect) visible.get(attachInfo)).bottom = height;
    } catch (Throwable t) {
      android.util.Log.i("XgramKeyboard", "can't push", t);
    }
  }

  /** The window's insets, with the stand-in in them while it is there. */
  public static Object apply (Object insets) {
    if (height == 0 || Build.VERSION.SDK_INT < Build.VERSION_CODES.R || insets == null) {
      return insets;
    }
    return new WindowInsets.Builder((WindowInsets) insets)
      .setInsets(WindowInsets.Type.ime(), Insets.of(0, 0, 0, height))
      .setVisible(WindowInsets.Type.ime(), true)
      .build();
  }

  public static boolean onKey (@NonNull View root, @NonNull KeyEvent e) {
    if (e.getKeyCode() != KeyEvent.KEYCODE_F5 || Build.VERSION.SDK_INT < Build.VERSION_CODES.R || !isOn()) {
      return false;
    }
    if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) {
      toggle(root);
    }
    return true;
  }

  private static @Nullable ColorDrawable picture;

  @RequiresApi(Build.VERSION_CODES.R)
  private static void toggle (View root) {
    final View window = root.getRootView();
    final WindowInsets insets = root.getRootWindowInsets();
    if (insets == null) {
      return;
    }
    final boolean opens = height == 0;
    final int full = Screen.dp(HEIGHT);
    final WindowInsetsAnimation animation = new WindowInsetsAnimation(WindowInsets.Type.ime(), new PathInterpolator(.2f, 0f, 0f, 1f), DURATION);
    final long asked = SystemClock.uptimeMillis();
    final StringBuilder log = new StringBuilder(opens ? "opens:" : "closes:");
    com.fahadali.xgram.appearance.XgramFrost.testReport(); // from here on
    final android.app.Activity activity = org.thunderdog.challegram.tool.UI.getContext(root.getContext());
    if (activity != null) { // 16: the page makes room by itself; 32, or 0 on a page with no list: Android pushes the window up too
      log.append(" mode ").append(activity.getWindow().getAttributes().softInputMode & android.view.WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST).append(';');
    }
    window.dispatchWindowInsetsAnimationPrepare(animation);
    height = opens ? full : 0;
    push(root);
    root.dispatchApplyWindowInsets(insets);
    root.requestLayout();

    if (picture == null) {
      picture = new ColorDrawable(0xff5f6368);
    }
    final ColorDrawable picture = XgramTestKeyboard.picture;
    if (opens) {
      root.getOverlay().add(picture);
    }
    final ViewTreeObserver.OnDrawListener drawn = () -> log.append(' ').append(SystemClock.uptimeMillis() - asked).append("ms/").append(Math.round(animation.getInterpolatedFraction() * 100f)).append('%');
    root.getViewTreeObserver().addOnDrawListener(drawn);
    root.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
      @Override
      public boolean onPreDraw () {
        root.getViewTreeObserver().removeOnPreDrawListener(this);
        log.append(" laid out ").append(SystemClock.uptimeMillis() - asked).append("ms;");
        window.dispatchWindowInsetsAnimationStart(animation, new WindowInsetsAnimation.Bounds(Insets.NONE, Insets.of(0, 0, 0, full)));
        final ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setInterpolator(new LinearInterpolator());
        animator.setDuration(DURATION);
        animator.addUpdateListener(a -> {
          animation.setFraction((float) a.getAnimatedValue());
          final float shown = opens ? animation.getInterpolatedFraction() : 1f - animation.getInterpolatedFraction();
          picture.setBounds(0, root.getHeight() - Math.round(full * shown), root.getWidth(), root.getHeight());
          window.dispatchWindowInsetsAnimationProgress((WindowInsets) apply(insets), Collections.singletonList(animation));
        });
        animator.addListener(new AnimatorListenerAdapter() {
          @Override
          public void onAnimationEnd (Animator a) {
            window.dispatchWindowInsetsAnimationEnd(animation);
            if (!opens) {
              root.getOverlay().remove(picture);
            }
            root.postDelayed(() -> {
              root.getViewTreeObserver().removeOnDrawListener(drawn);
              final int[] at = new int[2];
              window.getLocationInWindow(at);
              log.append(" window pushed up by ").append(-at[1]).append("px;");
              android.util.Log.i("XgramKeyboard", log.append(" glass: ").append(com.fahadali.xgram.appearance.XgramFrost.testReport()).toString());
            }, 120L);
          }
        });
        animator.start();
        return true;
      }
    });
  }
}
