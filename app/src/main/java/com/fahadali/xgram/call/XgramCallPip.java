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
package com.fahadali.xgram.call;

import android.app.PendingIntent;
import android.app.PictureInPictureParams;
import android.app.RemoteAction;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.util.Rational;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;

import org.thunderdog.challegram.BaseActivity;
import org.thunderdog.challegram.BuildConfig;
import org.thunderdog.challegram.Log;
import org.thunderdog.challegram.R;
import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.telegram.TdlibNotificationUtils;
import org.thunderdog.challegram.tool.Intents;
import org.thunderdog.challegram.tool.Screen;
import org.thunderdog.challegram.tool.UI;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Picture-in-picture for video calls: leaving XGram from the call screen while there is video keeps the call in Android's
 * small floating window. The app's own views are put away in it (nothing is laid out again at that size) and one video
 * view takes their place: the other side's video, or your camera until theirs comes. One per activity, main thread.
 */
public final class XgramCallPip {
  /** A call screen. */
  public interface Host {
    /** The small window came or went: whether the camera may run is decided again. */
    void xgramOnPipModeChanged ();

    // The small window's buttons

    boolean xgramPipIsMuted ();
    void xgramPipToggleMute ();
    void xgramPipToggleCamera ();
  }

  private static final String ACTION_MUTE = BuildConfig.APPLICATION_ID + ".xgram.PIP_MUTE", ACTION_CAMERA = BuildConfig.APPLICATION_ID + ".xgram.PIP_CAMERA";
  private static final int REQUEST_MUTE = 21, REQUEST_CAMERA = 22;
  /** Android 17 QPR2: a button that is there without a tap on the window. */
  private static final int SDK_OVERLAY_ACTIONS = Build.VERSION_CODES_FULL.CINNAMON_BUN_2;

  private final BaseActivity activity;

  /** The call screen that is on screen with video, and its call. */
  private @Nullable Host owner;
  private @Nullable XgramCallVideo video;
  private @Nullable View stage;
  private @Nullable String name;
  /** Leaving the app now makes the small window. */
  private boolean armed;
  private boolean inPip;

  private @Nullable FrameLayout cover;
  private @Nullable XgramVideoSurface surface;
  private @Nullable XgramVideoBackend surfaceBackend;
  private int feed;
  private int width, height;

  private @Nullable BroadcastReceiver receiver;
  /** What the window's buttons show now. */
  private boolean shownMuted, shownCamera;

  public XgramCallPip (BaseActivity activity) {
    this.activity = activity;
  }

  private boolean isSupported () {
    return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity.getPackageManager().hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE);
  }

  public boolean isInPip () {
    return inPip;
  }

  /** The call screen {@code owner} shows in the small window: its camera stays on. */
  public boolean isShowing (Host owner) {
    return inPip && this.owner == owner;
  }

  /**
   * The call screen's state changed. {@code active}: it is the screen in front, with a call that is connected.
   * {@code stage}: the view the video is in, which the small window grows out of.
   */
  public void update (Host owner, @Nullable XgramCallVideo video, boolean active, @Nullable View stage, @Nullable String name) {
    if (!isSupported()) {
      return;
    }
    if (inPip) {
      if (this.owner != owner) {
        return;
      }
      if (!active || video == null || video.isReleased()) {
        close();
      } else {
        this.video = video;
        bind();
        if (shownMuted != owner.xgramPipIsMuted() || shownCamera != video.isCameraOn()) {
          applyParams();
        }
      }
      return;
    }
    final boolean arm = active && video != null && !video.isReleased() && (video.isRemoteShown() || video.isLocalShown()) && !XgramCallOverLock.isKeyguardLocked(activity);
    if (!arm && this.owner != owner) {
      return; // another call screen's
    }
    if (!arm && video != null && !video.isReleased() && activity.getActivityState() != UI.State.RESUMED) {
      return; // leaving the app right now: the passcode lock or a lost focus on the way out changes nothing
    }
    this.owner = arm ? owner : null;
    this.video = arm ? video : null;
    this.stage = arm ? stage : null;
    this.name = name;
    if (armed != arm) {
      armed = arm;
      applyParams();
    }
  }

  @RequiresApi(Build.VERSION_CODES.O)
  private PictureInPictureParams params () {
    final PictureInPictureParams.Builder b = new PictureInPictureParams.Builder();
    // Android takes 1:2.39 to 2.39:1
    final int w = width > 0 && height > 0 ? width : 9, h = width > 0 && height > 0 ? height : 16;
    final float ratio = (float) w / h;
    b.setAspectRatio(ratio < .42f ? new Rational(42, 100) : ratio > 2.38f ? new Rational(238, 100) : new Rational(w, h));
    if (!inPip && stage != null && stage.isShown()) {
      final Rect rect = new Rect();
      if (stage.getGlobalVisibleRect(rect) && !rect.isEmpty()) {
        b.setSourceRectHint(rect);
      }
    }
    setButtons(b);
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      b.setAutoEnterEnabled(armed);
      b.setSeamlessResizeEnabled(true);
    }
    return b.build();
  }

  /** Mute, camera, End call; the last one always, the others while there is room (a phone shows three). */
  @RequiresApi(Build.VERSION_CODES.O)
  private void setButtons (PictureInPictureParams.Builder b) {
    shownMuted = owner != null && owner.xgramPipIsMuted();
    shownCamera = video != null && video.isCameraOn();
    final RemoteAction end = button(R.drawable.baseline_call_end_24, R.string.XgramPipEndCall, Intents.ACTION_END_CALL, Intents.REQUEST_CODE_CALL_END);
    final int room = activity.getMaxNumPictureInPictureActions();
    final ArrayList<RemoteAction> actions = new ArrayList<>(3);
    RemoteAction mute = null;
    if (owner != null && room >= 2) {
      mute = button(shownMuted ? R.drawable.baseline_mic_off_24 : R.drawable.baseline_mic_24, shownMuted ? R.string.Unmute : R.string.Mute, ACTION_MUTE, REQUEST_MUTE);
      if (mute != null) {
        actions.add(mute);
      }
    }
    // No permission can be asked for from in there
    if (video != null && room >= 3 && XgramCallVideo.cameraGranted()) {
      final RemoteAction camera = button(shownCamera ? R.drawable.baseline_videocam_24 : R.drawable.baseline_videocam_off_24, shownCamera ? R.string.XgramPipCameraOff : R.string.XgramPipCameraOn, ACTION_CAMERA, REQUEST_CAMERA);
      if (camera != null) {
        actions.add(camera);
      }
    }
    if (end != null) {
      actions.add(end);
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA && Build.VERSION.SDK_INT_FULL >= SDK_OVERLAY_ACTIONS) {
      Newest.setButtons(b, actions, end, mute);
    } else {
      b.setActions(actions);
    }
  }

  /** Android 17 QPR2: End call leads the window's menu, and Mute is on the video without opening that. */
  @RequiresApi(Build.VERSION_CODES.BAKLAVA)
  private static final class Newest {
    static void setButtons (PictureInPictureParams.Builder b, List<RemoteAction> actions, @Nullable RemoteAction primary, @Nullable RemoteAction overlay) {
      b.setActions(actions, primary);
      b.setOverlayActions(overlay != null ? Collections.singletonList(overlay) : null, null);
    }
  }

  @RequiresApi(Build.VERSION_CODES.O)
  private @Nullable RemoteAction button (@DrawableRes int icon, @StringRes int titleRes, String action, int requestCode) {
    final Intent intent = new Intent();
    Intents.secureIntent(intent, false);
    intent.setAction(action);
    final PendingIntent click = TdlibNotificationUtils.newBroadcastIntent(requestCode, intent, Intents.mutabilityFlags(false));
    if (click == null) {
      return null;
    }
    final String title = Lang.getString(titleRes);
    return new RemoteAction(Icon.createWithResource(activity, icon), title, title, click);
  }

  /** Mute and camera come back as broadcasts, only from this app, and only while the window is there. */
  private void listen (boolean on) {
    if (on == (receiver != null)) {
      return;
    }
    if (!on) {
      activity.unregisterReceiver(receiver);
      receiver = null;
      return;
    }
    receiver = new BroadcastReceiver() {
      @Override
      public void onReceive (Context context, Intent intent) {
        if (!inPip || owner == null || intent.getAction() == null) {
          return;
        }
        switch (intent.getAction()) {
          case ACTION_MUTE:
            owner.xgramPipToggleMute();
            break;
          case ACTION_CAMERA:
            owner.xgramPipToggleCamera();
            break;
        }
      }
    };
    final IntentFilter filter = new IntentFilter(ACTION_MUTE);
    filter.addAction(ACTION_CAMERA);
    ContextCompat.registerReceiver(activity, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED);
  }

  private void applyParams () {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
      return;
    }
    try {
      activity.setPictureInPictureParams(params());
    } catch (Throwable t) {
      Log.w(Log.TAG_VOIP, "XGram: cannot set up picture-in-picture", t);
    }
  }

  /** Home before Android 12; newer Androids do it by themselves (setAutoEnterEnabled). */
  public void onUserLeaveHint () {
    if (!armed || inPip || Build.VERSION.SDK_INT < Build.VERSION_CODES.O || Build.VERSION.SDK_INT >= Build.VERSION_CODES.S || XgramCallOverLock.isKeyguardLocked(activity)) {
      return;
    }
    try {
      activity.enterPictureInPictureMode(params());
    } catch (Throwable t) {
      Log.w(Log.TAG_VOIP, "XGram: no picture-in-picture", t);
    }
  }

  // The small window

  /** Android made the small window, or it is gone (opened again, or closed). */
  public void onModeChanged (boolean inPip) {
    if (this.inPip == inPip) {
      return;
    }
    this.inPip = inPip;
    listen(inPip);
    final View root = activity.xgramRootView();
    if (inPip) {
      if (root != null) {
        root.setVisibility(View.GONE);
      }
      show();
      applyParams(); // the buttons as they are now
    } else {
      hide();
      if (root != null) {
        root.setVisibility(View.VISIBLE);
      }
    }
    if (owner != null) {
      owner.xgramOnPipModeChanged();
    }
  }

  private void show () {
    final ViewGroup content = activity.findViewById(android.R.id.content);
    if (content == null) {
      return;
    }
    cover = new FrameLayout(activity);
    cover.setBackgroundColor(Color.BLACK);
    // Under the video: who it is, while there is none (their camera is off)
    final TextView label = new TextView(activity);
    label.setText(name);
    label.setTextColor(Color.WHITE);
    label.setTextSize(14f);
    label.setGravity(Gravity.CENTER);
    label.setPadding(Screen.dp(12f), 0, Screen.dp(12f), 0);
    cover.addView(label, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    content.addView(cover, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    bind();
  }

  private void bind () {
    if (cover == null || video == null || video.isReleased()) {
      return;
    }
    final int feed = video.isRemoteShown() ? XgramVideoBackend.FEED_REMOTE : video.isLocalShown() ? XgramVideoBackend.FEED_LOCAL : 0;
    if (feed == this.feed) {
      return;
    }
    unbind();
    if (feed == 0) {
      return;
    }
    this.feed = feed;
    surfaceBackend = video.backend();
    surface = surfaceBackend.createSurface(activity);
    surface.setScaleMode(XgramVideoSurface.SCALE_FILL);
    surface.setMirror(feed == XgramVideoBackend.FEED_LOCAL && video.isFront());
    surface.setFrameListener(new XgramVideoSurface.FrameListener() {
      @Override
      public void onFirstFrame (XgramVideoSurface s) { }

      @Override
      public void onFrameSize (XgramVideoSurface s, int rotatedWidth, int rotatedHeight) {
        if (s == surface && rotatedWidth > 0 && rotatedHeight > 0 && (width != rotatedWidth || height != rotatedHeight)) {
          width = rotatedWidth;
          height = rotatedHeight;
          if (inPip) {
            applyParams(); // the window takes the video's shape
          }
        }
      }
    });
    cover.addView(surface.view(), new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    surfaceBackend.setTarget(feed, surface, true);
  }

  private void unbind () {
    if (surface != null) {
      if (surfaceBackend != null) {
        surfaceBackend.setTarget(feed, surface, false);
      }
      surface.setFrameListener(null);
      if (cover != null) {
        cover.removeView(surface.view());
      }
      surface.release();
    }
    surface = null;
    surfaceBackend = null;
    feed = 0;
  }

  private void hide () {
    unbind();
    if (cover != null) {
      if (cover.getParent() instanceof ViewGroup) {
        ((ViewGroup) cover.getParent()).removeView(cover);
      }
      cover = null;
    }
  }

  /** The call ended in the small window: it goes, and XGram stays in the background. */
  private void close () {
    unbind();
    armed = false;
    owner = null;
    video = null;
    stage = null;
    applyParams();
    try {
      activity.moveTaskToBack(true);
    } catch (Throwable t) {
      Log.w(Log.TAG_VOIP, "XGram: cannot close picture-in-picture", t);
    }
  }

  public void destroy () {
    listen(false);
    hide();
    owner = null;
    video = null;
    stage = null;
  }
}
