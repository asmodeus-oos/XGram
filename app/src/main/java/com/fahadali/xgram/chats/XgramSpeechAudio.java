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

import org.drinkless.tdlib.TdApi;
import org.thunderdog.challegram.R;
import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.telegram.Tdlib;
import org.thunderdog.challegram.tool.UI;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import me.vkryl.core.lambda.RunnableData;

/** A voice message as the speech engines on the phone take it: 16 kHz, mono, 16-bit samples. */
final class XgramSpeechAudio {
  private XgramSpeechAudio () { }

  static final int RATE = 16000;

  interface Stop {
    boolean now ();
  }

  /** Writes the audio of the file into {@code out}, least significant byte first, until its end or {@code stop}. */
  static void decode (String path, OutputStream out, Stop stop) throws IOException {
    final MediaExtractor extractor = new MediaExtractor();
    MediaCodec codec = null;
    try {
      extractor.setDataSource(path);
      MediaFormat format = null;
      for (int i = 0; i < extractor.getTrackCount(); i++) {
        MediaFormat f = extractor.getTrackFormat(i);
        String mime = f.getString(MediaFormat.KEY_MIME);
        if (mime != null && mime.startsWith("audio/")) {
          extractor.selectTrack(i);
          format = f;
          break;
        }
      }
      if (format == null) {
        throw new IOException("no audio");
      }
      codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME));
      codec.configure(format, null, null, 0);
      codec.start();
      int rate = format.containsKey(MediaFormat.KEY_SAMPLE_RATE) ? format.getInteger(MediaFormat.KEY_SAMPLE_RATE) : 48000;
      int channels = format.containsKey(MediaFormat.KEY_CHANNEL_COUNT) ? format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) : 1;
      final MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
      boolean inputDone = false, outputDone = false;
      long sum = 0;
      int count = 0;
      double position = 0; // in source frames, where the next 16 kHz sample ends
      long sourceFrame = 0;
      byte[] chunk = new byte[8192];
      int chunkSize = 0;
      while (!outputDone && !stop.now()) {
        if (!inputDone) {
          int in = codec.dequeueInputBuffer(10000);
          if (in >= 0) {
            ByteBuffer buffer = codec.getInputBuffer(in);
            int size = buffer != null ? extractor.readSampleData(buffer, 0) : -1;
            if (size < 0) {
              codec.queueInputBuffer(in, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
              inputDone = true;
            } else {
              codec.queueInputBuffer(in, 0, size, extractor.getSampleTime(), 0);
              extractor.advance();
            }
          }
        }
        int outIndex = codec.dequeueOutputBuffer(info, 10000);
        if (outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
          MediaFormat f = codec.getOutputFormat();
          rate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE);
          channels = Math.max(1, f.getInteger(MediaFormat.KEY_CHANNEL_COUNT));
        } else if (outIndex >= 0) {
          ByteBuffer buffer = codec.getOutputBuffer(outIndex);
          if (buffer != null && info.size > 0) {
            buffer.position(info.offset);
            buffer.limit(info.offset + info.size);
            java.nio.ShortBuffer samples = buffer.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer();
            final double step = (double) rate / RATE;
            while (samples.remaining() >= channels) {
              int mixed = 0;
              for (int c = 0; c < channels; c++) {
                mixed += samples.get();
              }
              sum += mixed / channels;
              count++;
              sourceFrame++;
              if (sourceFrame >= position + step) {
                position += step;
                int value = (int) (sum / count);
                sum = 0;
                count = 0;
                chunk[chunkSize++] = (byte) (value & 0xff);
                chunk[chunkSize++] = (byte) ((value >> 8) & 0xff);
                if (chunkSize == chunk.length) {
                  out.write(chunk, 0, chunkSize);
                  chunkSize = 0;
                }
              }
            }
          }
          codec.releaseOutputBuffer(outIndex, false);
          if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
            outputDone = true;
          }
        }
      }
      if (chunkSize > 0) {
        out.write(chunk, 0, chunkSize);
      }
    } finally {
      if (codec != null) {
        try {
          codec.stop();
        } catch (Throwable ignored) { }
        codec.release();
      }
      extractor.release();
    }
  }

  /** Downloads the file if needed. Both answers come on the main thread. */
  static void withFile (Tdlib tdlib, TdApi.File file, RunnableData<String> onPath, RunnableData<String> onError) {
    if (file.local != null && file.local.isDownloadingCompleted) {
      UI.post(() -> onPath.runWithData(file.local.path));
      return;
    }
    tdlib.send(new TdApi.DownloadFile(file.id, 32, 0, 0, true), (downloaded, error) -> UI.post(() -> {
      if (downloaded != null && downloaded.local != null && downloaded.local.isDownloadingCompleted) {
        onPath.runWithData(downloaded.local.path);
      } else {
        onError.runWithData(error != null ? error.message : Lang.getString(R.string.XgramTranscriptFailed));
      }
    }));
  }
}
