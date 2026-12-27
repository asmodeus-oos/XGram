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

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PointF;
import android.graphics.Shader;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.PixelCopy;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.animation.PathInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;

import com.fahadali.xgram.layout.XgramSlideMenu;

import org.thunderdog.challegram.BaseActivity;
import org.thunderdog.challegram.Log;
import org.thunderdog.challegram.tool.Screen;
import org.thunderdog.challegram.tool.UI;
import org.thunderdog.challegram.unsorted.Settings;

/**
 * Between light and dark, and from one account to another, with Expressive design: the new look opens in one of Material's
 * shapes, growing and turning from where it was tapped (another account from its photo in the bar), instead of every color
 * fading by itself, or one chat list through the other. A picture of the screen as it was lies over the app, which has
 * changed at once, and the shape is cut out of it. Not with Reduce motion. Main thread only.
 * <p>
 * An account is Material's container transform: its photo, in the menu's row or in the bar, is the container that grows into
 * its chat list. Two chat lists have the same background, so the shape would only be seen by the words it cuts off: it
 * grows in the primary container's color first, and the new list opens inside that a moment later.
 */
public final class XgramReveal {
  private XgramReveal () { }

  private static final long DURATION_MS = 700L;
  private static final PathInterpolator CURVE = new PathInterpolator(.3f, 0f, .2f, 1f);
  /** The picture has to be there within that (it takes a few ms); without it the look just changes. */
  private static final long PICTURE_TIMEOUT_MS = 150L;
  /** A tap longer ago than that has nothing to do with it (the automatic night mode): from the middle then. */
  private static final long TOUCH_MS = 1500L;

  /** Then the cover goes, whatever happened. */
  private static final long LATEST_MS = 2500L;

  /** Where an account opens from: its photo as it is on the screen now. */
  public static final class Photo {
    /** On the screen. */
    final android.graphics.RectF place;
    final @Nullable android.graphics.drawable.Drawable picture;

    public Photo (android.graphics.RectF place, @Nullable android.graphics.drawable.Drawable picture) {
      this.place = place;
      this.picture = picture;
    }
  }

  /** The new list opens that long after the color it opens in. */
  private static final float BAND = 110f / DURATION_MS;
  /** The photo is gone by then. */
  private static final float PHOTO_GONE = 260f / DURATION_MS;

  private static @Nullable Cover current;

  /** 1. More makes everything here that many times slower, to look at it where a frame takes long (the simulator): no setting for it, written there by hand. */
  private static int slow () {
    return Math.max(1, Settings.instance().pmc().getInt("xgram_test_slow", 1));
  }

  /**
   * Called right before the change. True: the picture is on its way, and the caller changes everything at once, without a
   * fade of its own; the screen shows nothing of that before the picture is over it.
   *
   * @param isAccount another account, not another theme
   * @param photo where the account opens from; null: where the finger was
   */
  public static boolean begin (boolean isAccount, @Nullable Photo photo) {
    final BaseActivity activity = UI.getUiContext();
    if (!isPossible(activity)) {
      return false;
    }
    try {
      return Api26.begin(activity, (ViewGroup) activity.getWindow().getDecorView(), isAccount, photo);
    } catch (Throwable t) { // no surface yet, or no memory for the picture
      Log.w(t);
      return false;
    }
  }

  /** Whether {@link #begin} would open a shape now. */
  public static boolean isPossible (@Nullable BaseActivity activity) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || !XgramExpressive.isEnabled() || XgramMotion.reduce() || Looper.myLooper() != Looper.getMainLooper()) {
      return false;
    }
    if (activity == null || activity.isFinishing() || activity.getWindow() == null || UI.getUiState() != UI.State.RESUMED) {
      return false;
    }
    final View decor = activity.getWindow().getDecorView();
    return decor instanceof ViewGroup && decor.isAttachedToWindow() && decor.isHardwareAccelerated() && decor.getWidth() > 0 && decor.getHeight() > 0;
  }

  @RequiresApi(Build.VERSION_CODES.O)
  private static final class Api26 {
    static boolean begin (BaseActivity activity, ViewGroup decor, boolean isAccount, @Nullable Photo photo) {
      final Bitmap picture = Bitmap.createBitmap(decor.getWidth(), decor.getHeight(), Bitmap.Config.ARGB_8888);
      final PointF from = new PointF(decor.getWidth() / 2f, decor.getHeight() / 2f);
      final int[] location = new int[2];
      decor.getLocationOnScreen(location);
      if (photo != null) {
        from.set(photo.place.centerX(), photo.place.centerY());
      }
      if (photo != null || XgramSlideMenu.lastTouch(from, TOUCH_MS)) {
        from.offset(-location[0], -location[1]);
      }
      final int color = isAccount ? XgramExpressive.color(XgramExpressive.PRIMARY_CONTAINER) : 0; // the old theme's: read before it changes
      final Handler handler = new Handler(Looper.getMainLooper());
      // No frame in the new colors before the picture lies over it
      final Hold hold = new Hold(decor);
      final boolean[] late = new boolean[1];
      final Runnable timeout = () -> {
        late[0] = true;
        hold.release();
      };
      PixelCopy.request(activity.getWindow(), picture, result -> {
        handler.removeCallbacks(timeout);
        if (result == PixelCopy.SUCCESS && !late[0] && decor.isAttachedToWindow()) {
          final Cover before = current;
          final Cover cover = new Cover(decor.getContext(), decor, picture, from, color, photo);
          cover.start();
          if (before != null) {
            before.finish(); // switched back before it was all open: it is in the picture
          }
        } else {
          picture.recycle();
        }
        hold.release();
      }, handler);
      hold.start();
      handler.postDelayed(timeout, PICTURE_TIMEOUT_MS * slow());
      return true;
    }
  }

  private static final class Hold implements ViewTreeObserver.OnPreDrawListener {
    private final View view;
    private boolean isOn;

    Hold (View view) {
      this.view = view;
    }

    void start () {
      isOn = true;
      view.getViewTreeObserver().addOnPreDrawListener(this);
    }

    void release () {
      if (isOn) {
        isOn = false;
        view.getViewTreeObserver().removeOnPreDrawListener(this);
        view.invalidate();
      }
    }

    @Override
    public boolean onPreDraw () {
      return !isOn;
    }
  }

  /** The old look, with a growing hole. */
  private static final class Cover extends View {
    private final ViewGroup decor;
    private final Bitmap picture;
    private final PointF from;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path shape = new Path(), rest = new Path();
    /** 0: the new look opens in the old one with nothing between them. */
    private final int color;
    private final @Nullable Photo photo;
    private final float photoSize;
    private final Matrix matrix = new Matrix();
    private final Path ring = new Path();
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    /** The shape's size once every corner is inside it. */
    private final float full;
    private float open;
    private @Nullable ValueAnimator animator;
    private boolean isDrawn, isOver;

    Cover (Context context, ViewGroup decor, Bitmap picture, PointF from, int color, @Nullable Photo photo) {
      super(context);
      this.decor = decor;
      this.picture = picture;
      this.from = from;
      this.color = color;
      this.photo = photo;
      this.photoSize = photo != null ? Math.max(photo.place.width(), photo.place.height()) : 0f;
      this.paint.setShader(new BitmapShader(picture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
      final float dx = Math.max(from.x, picture.getWidth() - from.x), dy = Math.max(from.y, picture.getHeight() - from.y);
      this.full = (float) Math.hypot(dx, dy) * 2f / .8f; // the notches of the shape reach in to about .82 of it
    }

    void start () {
      current = this;
      layout(0, 0, picture.getWidth(), picture.getHeight());
      decor.getOverlay().add(this);
      animator = ValueAnimator.ofFloat(0f, 1f);
      animator.setDuration(DURATION_MS * slow());
      animator.setInterpolator(null); // CURVE, for each of the shapes
      animator.addUpdateListener(a -> {
        open = (float) a.getAnimatedValue();
        invalidate();
      });
      animator.addListener(new AnimatorListenerAdapter() {
        @Override
        public void onAnimationEnd (Animator animation) {
          finish();
        }
      });
      decor.postDelayed(this::finish, (DURATION_MS + LATEST_MS) * slow()); // never drawn (another app came in front): it doesn't stay
    }

    /** The first frame in the new colors is a heavy one, and would take the start of the animation with it: it grows from the next on. */
    private void grow () {
      if (!isOver && animator != null && !animator.isStarted()) {
        animator.start();
      }
    }

    void finish () {
      if (isOver) {
        return;
      }
      isOver = true;
      if (current == this) {
        current = null;
      }
      if (animator != null) {
        animator.cancel();
      }
      decor.getOverlay().remove(this);
      decor.post(picture::recycle); // the last frame may still be drawing it (this view is gone: its own post would wait for ever)
    }

    /** The shape, as large as it is at {@code open}: it starts as large as the photo it grows from. */
    private void place (float open) {
      XgramShapes.toPath(XgramShapes.COOKIE_9, shape);
      XgramShapes.fit(shape, from.x, from.y, photoSize + (full - photoSize) * open, 90f * open, matrix);
    }

    /** The old look, without the shape. */
    private void cut (Canvas c, float open, Paint paint) {
      rest.rewind();
      rest.setFillType(Path.FillType.EVEN_ODD);
      rest.addRect(0f, 0f, picture.getWidth(), picture.getHeight(), Path.Direction.CW);
      if (open > 0f) {
        place(open);
        rest.addPath(shape);
      } else {
        shape.rewind();
      }
      c.drawPath(rest, paint);
    }

    /** The photo stays where it was, grows a little with the color around it and fades as the list opens. */
    private void drawPhoto (Canvas c) {
      final android.graphics.drawable.Drawable d = photo != null ? photo.picture : null;
      if (d == null || open <= 0f || open >= PHOTO_GONE) {
        return;
      }
      final float t = open / PHOTO_GONE, scale = 1f + .5f * t, half = photoSize / 2f;
      final int save = c.save();
      c.translate(from.x, from.y);
      c.scale(scale, scale);
      final int alpha = d.getAlpha();
      d.setBounds(Math.round(-half), Math.round(-half), Math.round(half), Math.round(half));
      d.setAlpha(Math.round(255f * Math.min(1f, (1f - t) * 1.6f)));
      d.draw(c);
      d.setAlpha(alpha);
      c.restoreToCount(save);
    }

    @Override
    protected void onDraw (@NonNull Canvas c) {
      if (isOver || picture.isRecycled()) {
        return;
      }
      if (color == 0) {
        cut(c, CURVE.getInterpolation(open), paint);
      } else {
        // The old list, with the color growing in it; then the color, with the new list growing in it
        cut(c, CURVE.getInterpolation(open), paint);
        fill.setColor(color);
        final int save = c.save();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          ring.set(shape);
          final float inner = CURVE.getInterpolation(Math.max(0f, (open - BAND) / (1f - BAND)));
          if (inner > 0f) {
            place(inner);
            c.clipOutPath(shape);
          }
          c.drawPath(ring, fill);
        }
        c.restoreToCount(save);
        drawPhoto(c);
      }
      if (!isDrawn) {
        isDrawn = true;
        postOnAnimation(() -> postOnAnimation(this::grow));
      }
    }
  }
}
