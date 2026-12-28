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

import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.os.Build;

import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;
import androidx.annotation.WorkerThread;

import org.thunderdog.challegram.Log;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;

/**
 * Cuts a recorded voice note (Ogg Opus) to [start, end) without re-encoding: the Opus packets in that span are copied
 * into a new Ogg file (MediaExtractor → MediaMuxer, Android 10+).
 */
public final class XgramVoiceTrim {
  private XgramVoiceTrim () { }

  public static final class Cut {
    public final File file;
    /** In seconds, 1 at least. */
    public final int duration;

    private Cut (File file, int duration) {
      this.file = file;
      this.duration = duration;
    }
  }

  /** The recording, opened: it can be read even after TDLib gave its file another name. Null when it can't be. */
  @Nullable
  public static FileInputStream open (@Nullable String sourcePath) {
    try {
      return sourcePath != null ? new FileInputStream(sourcePath) : null;
    } catch (IOException e) {
      Log.e("XGram: voice trim can't read the recording", e);
      return null;
    }
  }

  /**
   * The part from [start] to [end], 0 to 1 of the whole recording, or null when it can't be made (the caller sends the
   * whole recording then). [source] is closed. [durationUs] is only used when the file doesn't say how long it is.
   */
  @WorkerThread
  @Nullable
  public static Cut trim (@Nullable FileInputStream source, String sourcePath, float start, float end, long durationUs) {
    if (source == null) {
      return null;
    }
    try (FileInputStream in = source) {
      return Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ? trimImpl(in, new File(sourcePath), start, end, durationUs) : null;
    } catch (IOException e) {
      Log.e("XGram: voice trim failed", e);
      return null;
    }
  }

  @RequiresApi(Build.VERSION_CODES.Q)
  @Nullable
  private static Cut trimImpl (FileInputStream in, File source, float start, float end, long durationUs) {
    final File out = new File(source.getParentFile(), "trim_" + System.currentTimeMillis() + "_" + source.getName());
    MediaExtractor extractor = new MediaExtractor();
    MediaMuxer muxer = null;
    boolean ok = false;
    try {
      extractor.setDataSource(in.getFD());
      int track = -1;
      for (int i = 0; i < extractor.getTrackCount(); i++) {
        String mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME);
        if (mime != null && mime.startsWith("audio/")) {
          track = i;
          break;
        }
      }
      if (track == -1) {
        return null;
      }
      extractor.selectTrack(track);
      MediaFormat format = extractor.getTrackFormat(track);
      // The handles are places on the waveform of all of it, while a recording's own duration is in whole seconds
      if (format.containsKey(MediaFormat.KEY_DURATION) && format.getLong(MediaFormat.KEY_DURATION) > 0) {
        durationUs = format.getLong(MediaFormat.KEY_DURATION);
      }
      final long startUs = (long) (durationUs * (double) start);
      final long endUs = end > .999f ? Long.MAX_VALUE : (long) (durationUs * (double) end);
      muxer = new MediaMuxer(out.getPath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_OGG);
      final int outTrack = muxer.addTrack(format);
      muxer.start();
      extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
      final ByteBuffer buffer = ByteBuffer.allocate(256 * 1024);
      final MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
      int written = 0;
      while (true) {
        final int size = extractor.readSampleData(buffer, 0);
        if (size < 0) {
          break;
        }
        final long time = extractor.getSampleTime();
        if (time >= endUs) {
          break;
        }
        if (time >= startUs) {
          info.set(0, size, time - startUs, extractor.getSampleFlags() & MediaCodec.BUFFER_FLAG_KEY_FRAME);
          muxer.writeSampleData(outTrack, buffer, info);
          written++;
        }
        extractor.advance();
      }
      muxer.stop();
      ok = written > 0;
      return ok ? new Cut(out, Math.max(1, Math.round((Math.min(endUs, durationUs) - startUs) / 1_000_000f))) : null;
    } catch (Throwable t) {
      Log.e("XGram: voice trim failed", t);
      return null;
    } finally {
      try {
        extractor.release();
      } catch (Throwable ignored) { }
      if (muxer != null) {
        try {
          muxer.release();
        } catch (Throwable ignored) { }
      }
      if (!ok) {
        //noinspection ResultOfMethodCallIgnored
        out.delete();
      }
    }
  }
}
