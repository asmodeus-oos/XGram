/*
 * This file is a part of XGram (a Telegram X fork).
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package com.fahadali.xgram.chats;

import android.content.Context;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.UiThread;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;

import org.thunderdog.challegram.Log;
import org.thunderdog.challegram.R;
import org.thunderdog.challegram.U;
import org.thunderdog.challegram.player.TGPlayerController;
import org.thunderdog.challegram.telegram.TdlibManager;
import org.thunderdog.challegram.tool.UI;

import java.io.File;

/**
 * Plays a recorded voice message that waits to be sent, from one handle of its waveform to the other
 * (VoiceWaveformView). Everything runs on the main thread.
 */
@UiThread
public final class XgramVoicePreview implements Player.Listener {
  public interface Listener {
    void onVoicePreviewChanged ();
  }

  private final Context context;
  private final Listener listener;

  private @Nullable ExoPlayer player;
  private float start = 0f, end = 1f;
  /** Where it is, 0 to 1 of the whole recording; -1 before it was played, and again once it reached the end. */
  private float at = -1f;
  /** Where to go once the player knows how long the recording is; -1: nowhere. */
  private float seekTo = -1f;

  public XgramVoicePreview (Context context, Listener listener) {
    this.context = context;
    this.listener = listener;
  }

  public boolean isPlaying () {
    return player != null && player.getPlayWhenReady() && player.getPlaybackSuppressionReason() == Player.PLAYBACK_SUPPRESSION_REASON_NONE;
  }

  /** Where it is, 0 to 1 of the whole recording, or -1 when it isn't in the middle of it. Stops at the second handle. */
  public float progress () {
    if (player != null && seekTo == -1f && at != -1f) {
      final long duration = player.getDuration();
      if (duration > 0) {
        at = Math.max(start, Math.min(1f, (float) ((double) player.getCurrentPosition() / (double) duration)));
      }
    }
    return at;
  }

  /** To be called for each frame while it plays. */
  public void checkEnd () {
    if (isPlaying() && end < 1f && progress() >= end) {
      rewind();
    }
  }

  /** Only this part plays, 0 to 1 of the whole recording. */
  public void setRange (float start, float end) {
    this.start = start;
    this.end = end;
    rewind();
  }

  /** Plays from where it is, or from [from] when that isn't -1. */
  public void play (@Nullable String path, float from) {
    if (player == null) {
      if (path == null || !new File(path).exists()) {
        UI.showToast(R.string.AudioPlaybackError, Toast.LENGTH_SHORT);
        return;
      }
      player = U.newExoPlayer(context, true);
      player.addListener(this);
      // Other sound stops for it, and it stops for other sound, a call and headphones that are pulled out
      player.setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build(), true);
      player.setHandleAudioBecomingNoisy(true);
      player.setMediaSource(U.newMediaSource(new File(path)));
      player.prepare();
    }
    TdlibManager.instance().player().pauseWithReason(TGPlayerController.PAUSE_REASON_RECORD_AUDIO_VIDEO);
    if (from != -1f || at == -1f) {
      seek(from != -1f ? Math.max(start, Math.min(end, from)) : start);
    }
    player.setPlayWhenReady(true);
    listener.onVoicePreviewChanged();
  }

  public void pause () {
    if (player != null) {
      progress(); // the place where it stopped
      player.setPlayWhenReady(false);
      listener.onVoicePreviewChanged();
    }
  }

  /** The recording is sent, deleted or goes on: its file is let go of. */
  public void stop () {
    final ExoPlayer player = this.player;
    this.player = null;
    at = seekTo = -1f;
    start = 0f;
    end = 1f;
    if (player != null) {
      player.removeListener(this);
      player.release();
      listener.onVoicePreviewChanged();
    }
  }

  private void rewind () {
    if (player != null) {
      player.setPlayWhenReady(false);
    }
    at = seekTo = -1f;
    listener.onVoicePreviewChanged();
  }

  private void seek (float to) {
    at = to;
    final long duration = player != null ? player.getDuration() : C.TIME_UNSET;
    if (duration > 0) { // C.TIME_UNSET is negative
      seekTo = -1f;
      player.seekTo((long) ((double) duration * to));
    } else {
      seekTo = to;
    }
  }

  @Override
  public void onPlaybackStateChanged (@Player.State int state) {
    if (player == null) {
      return;
    }
    if (state == Player.STATE_READY && seekTo != -1f) {
      final float to = seekTo;
      seekTo = -1f;
      final long duration = player.getDuration();
      at = to;
      if (duration > 0 && to > 0f) {
        player.seekTo((long) ((double) duration * to));
      }
    } else if (state == Player.STATE_ENDED) {
      rewind();
    }
  }

  @Override
  public void onPlayWhenReadyChanged (boolean playWhenReady, int reason) {
    listener.onVoicePreviewChanged();
  }

  @Override
  public void onPlaybackSuppressionReasonChanged (int reason) {
    listener.onVoicePreviewChanged();
  }

  @Override
  public void onPlayerError (@NonNull PlaybackException e) {
    Log.w("XGram: a recording can't be played", e);
    final float start = this.start, end = this.end;
    stop();
    this.start = start;
    this.end = end;
    UI.showToast(U.isUnsupportedFormat(e) ? R.string.AudioPlaybackUnsupported : R.string.AudioPlaybackError, Toast.LENGTH_SHORT);
  }
}
