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

import android.net.Uri;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;

import org.json.JSONObject;
import org.thunderdog.challegram.BaseActivity;
import org.thunderdog.challegram.Log;
import org.thunderdog.challegram.component.preview.PreviewLayout;
import org.thunderdog.challegram.data.EmbeddedService;
import org.thunderdog.challegram.navigation.ViewController;
import org.thunderdog.challegram.player.TGPlayerController;
import org.thunderdog.challegram.telegram.TdlibManager;
import org.thunderdog.challegram.tool.Screen;
import org.thunderdog.challegram.tool.UI;

import me.vkryl.core.MathUtils;
import me.vkryl.core.StringUtils;
import me.vkryl.core.reference.ReferenceList;

/**
 * A song of YouTube Music that goes on after its player was swiped away: its page stays, out of sight, and the bar on
 * top that also has Telegram's own music shows it (HeaderFilling). A tap on the bar brings the player back, × ends it.
 *
 * Telegram's own music comes first: while it plays, the song waits, and the bar is Telegram's until it is closed.
 * Everything here runs on the main thread, except the two notes from the player.
 */
public final class XgramWebMusic {
  private XgramWebMusic () { }

  public interface Listener {
    /** The bar has another song now, or none. */
    void onWebMusicChanged ();
    /** The song went on, or it was paused. */
    void onWebMusicProgress ();
  }

  private static final long LOOK_EVERY = 1000L, LOOK_SOON = 400L, WAIT = 1500L, PAUSED_ITSELF = 4000L;
  private static final float OUT_OF_SIGHT = -20000f;
  private static final String NO_NAME = "YouTube Music";

  // The page is YouTube's own small player: its video, and the names it gives to the system
  private static final String STATE = "(function(){var v=document.querySelector('video');if(!v)return null;" +
    "var p=document.getElementById('movie_player'),d=p&&p.getVideoData?p.getVideoData():null," +
    "m=navigator.mediaSession&&navigator.mediaSession.metadata;" +
    "return {plays:!v.paused&&!v.ended,at:v.currentTime||0,of:isFinite(v.duration)?v.duration:0," +
    "title:(m&&m.title)||(d&&d.title)||document.title||'',artist:(m&&m.artist)||(d&&d.author)||''};})()";
  private static final String PLAY = "(function(){var p=document.getElementById('movie_player'),v=document.querySelector('video');" +
    "if(p&&p.playVideo)p.playVideo();else if(v)v.play();})()";
  private static final String PAUSE = "(function(){var p=document.getElementById('movie_player'),v=document.querySelector('video');" +
    "if(p&&p.pauseVideo)p.pauseVideo();else if(v)v.pause();})()";

  private static final ReferenceList<Listener> listeners = new ReferenceList<>();

  private static volatile @Nullable WebView web;
  private static @Nullable EmbeddedService song;
  private static @Nullable BaseActivity activity;

  /** The page said that it plays: until then, the song may have been paused before the swipe. */
  private static boolean isOn;
  private static boolean isInFront, isPlaying;
  /** It goes on when Telegram's own music is closed. */
  private static boolean isWaiting;
  private static int pausedBy;
  /** The song's, or the name of the service while the page doesn't say it. */
  private static String title = "", artist = "";
  private static float progress;
  /** When the page last said that it plays; 0 once it was paused here. */
  private static long playedAt;

  public static void addListener (Listener listener) {
    listeners.add(listener);
  }

  public static void removeListener (Listener listener) {
    listeners.remove(listener);
  }

  public static boolean isSong (@Nullable EmbeddedService service) {
    return service != null && service.type == EmbeddedService.TYPE_YOUTUBE && service.viewUrl != null &&
      "music.youtube.com".equalsIgnoreCase(Uri.parse(service.viewUrl).getHost());
  }

  /** The page that plays, out of sight in its window. */
  public static boolean isPage (View view) {
    return view == web;
  }

  // For the bar

  /** The bar on top is the song's. */
  public static boolean isInFront () {
    return web != null && isOn && isInFront;
  }

  public static boolean isPlaying () {
    return isPlaying;
  }

  public static String title () {
    return title;
  }

  public static String artist () {
    return artist;
  }

  public static float progress () {
    return progress;
  }

  public static void playPause () {
    if (web != null) {
      pausedBy = 0;
      play(!isPlaying);
    }
  }

  /** The player again, with the song where it is. */
  public static void open (@Nullable ViewController<?> c) {
    if (c != null && song != null) {
      show(c, song);
    }
  }

  /** A tap on a link: plays it here, in the player it already has when it's the song of the bar. */
  public static boolean open (ViewController<?> c, Uri uri) {
    final EmbeddedService service = EmbeddedService.parseUrl(uri.toString());
    return service != null && show(c, service);
  }

  private static boolean show (ViewController<?> c, EmbeddedService service) {
    return c.tdlib() != null && PreviewLayout.show(c, service, false);
  }

  /** The end: ×, "Open in browser", or its window is gone. Telegram's music that the song had paused goes on. */
  public static void stop () {
    drop();
    TdlibManager.instance().player().setPauseReason(TGPlayerController.PAUSE_REASON_OPEN_WEB_VIDEO, false);
  }

  // For the player

  /** The page of the bar's song for the player that opens it, or null: another one opens, the bar's ends or waits. */
  public static @Nullable WebView take (EmbeddedService service) {
    final WebView view = web;
    if (view == null || song == null) {
      return null;
    }
    if (!isSong(service)) {
      if (isPlaying) {
        play(false);
      }
      return null;
    }
    if (!StringUtils.equalsOrBothEmpty(song.embedUrl, service.embedUrl)) {
      drop();
      return null;
    }
    release(view);
    view.setTranslationX(0f);
    view.setFocusable(true);
    view.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
    return view;
  }

  /** The player was closed. Its song goes on in the bar when it was playing, otherwise the page ends too. */
  public static void keep (BaseActivity context, @NonNull WebView view, EmbeddedService service) {
    drop();
    final ViewGroup content = context.findViewById(android.R.id.content);
    if (content == null || context.isFinishing() || context.isDestroyed()) {
      view.destroy();
      stop();
      return;
    }
    web = view;
    song = service;
    activity = context;
    view.setWebChromeClient(null);
    view.setWebViewClient(new WebViewClient() {
      @Override
      public boolean shouldOverrideUrlLoading (WebView v, String url) {
        return true;
      }

      @Override
      @RequiresApi(Build.VERSION_CODES.O)
      public boolean onRenderProcessGone (WebView v, RenderProcessGoneDetail detail) {
        if (web == v) {
          stop(); // the system took its memory back; without this XGram would close with it
        } else {
          v.destroy();
        }
        return true;
      }
    });
    view.setFocusable(false);
    view.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
    view.setTranslationX(OUT_OF_SIGHT); // still a visible view: a hidden page stops playing
    content.addView(view, 0, new FrameLayout.LayoutParams(Screen.dp(320f), Screen.dp(180f)));
    look();
    UI.post(() -> {
      if (web == view && !isOn) {
        stop(); // no answer
      }
    }, WAIT);
  }

  // From the player of Telegram's music, any thread

  public static void onPlayerChanged (boolean hasTrack, boolean plays) {
    if (web == null) {
      return;
    }
    UI.execute(() -> {
      if (web == null || !isOn) {
        return;
      }
      if (hasTrack && plays) {
        if (isInFront) {
          isInFront = false;
          // Telegram's music takes the sound first, and the page may have paused itself for that already
          isWaiting = isPlaying || (playedAt != 0 && SystemClock.uptimeMillis() - playedAt < PAUSED_ITSELF);
          if (isPlaying) {
            play(false);
          }
          notifyChanged();
        }
      } else if (!hasTrack && !isInFront) {
        isInFront = true;
        if (isWaiting) {
          play(true);
        }
        notifyChanged();
      }
    });
  }

  /** What pauses Telegram's music pauses the song: a call, headphones pulled out, a video, a recording. */
  public static void onPauseReason (int reason, boolean isActive) {
    if (web == null) {
      return;
    }
    switch (reason) {
      case TGPlayerController.PAUSE_REASON_OPEN_WEB_VIDEO: // this is the song itself
      case TGPlayerController.PAUSE_REASON_FOCUS: // the song took the sound from Telegram's music
      case TGPlayerController.PAUSE_REASON_PROXIMITY: // a voice message at the ear
        return;
    }
    UI.execute(() -> {
      if (web == null || !isOn) {
        return;
      }
      if (isActive) {
        if (isPlaying) {
          play(false);
          pausedBy = reason;
        }
      } else if (pausedBy == reason) {
        pausedBy = 0;
        if (isInFront) {
          play(true);
        }
      }
    });
  }

  public static void onActivityDestroy (BaseActivity context) {
    if (activity == context) {
      stop();
    }
  }

  // The page

  private static void play (boolean play) {
    final WebView view = web;
    if (view == null) {
      return;
    }
    isWaiting = isWaiting && !play;
    isPlaying = play;
    playedAt = 0;
    view.evaluateJavascript(play ? PLAY : PAUSE, null);
    schedule(LOOK_SOON);
    for (Listener listener : listeners) {
      listener.onWebMusicProgress();
    }
  }

  private static final Runnable look = XgramWebMusic::look;

  private static void schedule (long delay) {
    UI.removePendingRunnable(look);
    UI.post(look, delay);
  }

  private static void look () {
    final WebView view = web;
    if (view == null) {
      return;
    }
    if (isOn) {
      schedule(LOOK_EVERY);
      if (activity == null || activity.getActivityState() != UI.State.RESUMED) {
        return; // nobody sees the bar
      }
    }
    view.evaluateJavascript(STATE, json -> {
      if (web == view) {
        onState(json);
      }
    });
  }

  private static void onState (@Nullable String json) {
    JSONObject state = null;
    try {
      if (json != null && json.startsWith("{")) {
        state = new JSONObject(json);
      }
    } catch (Throwable t) {
      Log.w("XGram: can't read the state of a song", t);
    }
    final boolean plays = state != null && state.optBoolean("plays");
    if (state == null || (!isOn && !plays)) {
      stop();
      return;
    }
    final double length = state.optDouble("of", 0);
    progress = length > 0 ? MathUtils.clamp((float) (state.optDouble("at", 0) / length)) : 0f;
    isPlaying = plays;
    if (plays) {
      playedAt = SystemClock.uptimeMillis();
    }
    final String page = without(state.optString("title"), " - YouTube");
    final String newTitle = page.isEmpty() ? NO_NAME : page, newArtist = without(state.optString("artist"), " - Topic");
    final boolean isNew = !isOn || !newTitle.equals(title) || !newArtist.equals(artist);
    title = newTitle;
    artist = newArtist;
    if (!isOn) {
      isOn = isInFront = true;
      schedule(LOOK_EVERY);
    }
    if (isNew) {
      notifyChanged();
    } else {
      for (Listener listener : listeners) {
        listener.onWebMusicProgress();
      }
    }
  }

  private static String without (String text, String end) {
    final String trimmed = text.trim();
    return trimmed.endsWith(end) ? trimmed.substring(0, trimmed.length() - end.length()).trim() : trimmed;
  }

  private static void notifyChanged () {
    for (Listener listener : listeners) {
      listener.onWebMusicChanged();
    }
  }

  private static void drop () {
    final WebView view = web;
    if (view != null) {
      release(view);
      view.destroy();
    }
  }

  /** The page leaves its place out of sight, and the bar goes. */
  private static void release (WebView view) {
    UI.removePendingRunnable(look);
    final ViewParent parent = view.getParent();
    if (parent instanceof ViewGroup) {
      ((ViewGroup) parent).removeView(view);
    }
    final boolean wasOn = isOn;
    web = null;
    song = null;
    activity = null;
    isOn = isInFront = isPlaying = isWaiting = false;
    pausedBy = 0;
    playedAt = 0;
    title = artist = "";
    progress = 0f;
    if (wasOn) {
      notifyChanged();
    }
  }
}
