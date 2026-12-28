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

import android.os.Build;
import android.content.Context;
import android.app.ApplicationExitInfo;
import android.app.ActivityManager;
import androidx.annotation.Nullable;

import com.fahadali.xgram.XgramSettings;

import org.drinkless.tdlib.TdApi;
import org.json.JSONArray;
import org.json.JSONObject;
import org.thunderdog.challegram.Log;
import org.thunderdog.challegram.N;
import org.thunderdog.challegram.R;
import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.telegram.Tdlib;
import org.thunderdog.challegram.tool.UI;
import org.thunderdog.challegram.unsorted.AppContext;
import org.thunderdog.challegram.unsorted.Settings;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Voice to text on the phone with TinyASR ({@link XgramTinyAsr}, its languages in {@link XgramSpeechPacks}). As measured
 * on 2026-12-27: the recording is made louder first, and every stretch of 1.5 seconds without a word is heard once more
 * by itself, because the search sometimes loses a whole sentence.
 */
public final class XgramTinySpeech {
  private XgramTinySpeech () { }

  interface Listener extends XgramLocalSpeech.Listener {
    /** Where each word of the text starts, as a share of the recording (0 to 1). Main thread, just before the whole text. */
    void onTimes (float[] starts);
  }

  private static final int RATE = XgramSpeechAudio.RATE, CHUNK = RATE / 2;
  private static final float GAP = 1.5f;
  /** Of a longer recording the beginning is heard. */
  private static final int MAX_SECONDS = 40 * 60;
  /** The pack stays in memory this long (about 90 MB): the next voice message is usually close behind. */
  private static final long KEEP = 45_000;
  /** An error inside the library ends the app. After this many in a row the engine stops by itself. */
  private static final int MAX_CRASHES = 2;

  private static @Nullable Boolean isLoaded;
  private static final ExecutorService thread = Executors.newSingleThreadExecutor(runnable -> {
    final Thread thread = new Thread(runnable, "XgramTinySpeech");
    thread.setDaemon(true);
    return thread;
  });

  private static synchronized boolean load () {
    if (isLoaded == null) {
      try {
        System.loadLibrary("xgramasr");
        isLoaded = XgramTinyAsr.version() > 0;
      } catch (Throwable t) {
        Log.w("XGram: no speech library", t);
        isLoaded = false;
      }
    }
    return isLoaded;
  }

  /** The user's engine is this one. */
  static boolean isChosen () {
    return XgramSettings.instance().speechEngine() == XgramSettings.SPEECH_TINY;
  }

  /** It can start right now, for Auto too. */
  static boolean isReady () {
    return !XgramSpeechPacks.ready().isEmpty() && !isStopped();
  }

  private static int crashes = -1;

  /**
   * How many times in a row the library took the app with it. The stored number goes up before the library works and to
   * 0 after it, so one that is left over means the app ended meanwhile: only counted when that was a crash in a library,
   * not when it was closed, updated or ended by Android.
   */
  private static synchronized int crashes () {
    if (crashes == -1) {
      crashes = Settings.instance().getInt(XgramSettings.KEY_SPEECH_RUNS, 0);
      if (crashes > 0 && !endedInLibrary()) {
        crashes--;
        Settings.instance().putInt(XgramSettings.KEY_SPEECH_RUNS, crashes);
      }
    }
    return crashes;
  }

  private static synchronized void setCrashes (int count) {
    crashes = count;
  }

  /** The user picked an engine again: another try. */
  public static void forgetCrashes () {
    setCrashes(0);
  }

  private static boolean endedInLibrary () {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
      return true;
    }
    try {
      final Context context = AppContext.get();
      final ActivityManager manager = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
      for (ApplicationExitInfo exit : manager.getHistoricalProcessExitReasons(null, 0, 10)) {
        if (context.getPackageName().equals(exit.getProcessName())) {
          return exit.getReason() == ApplicationExitInfo.REASON_CRASH_NATIVE; // the newest one
        }
      }
    } catch (Throwable t) {
      Log.w("XGram: how did the app end?", t);
    }
    return false;
  }

  private static boolean isStopped () {
    return crashes() >= MAX_CRASHES;
  }

  static void transcribe (Tdlib tdlib, TdApi.File file, XgramLocalSpeech.Listener listener) {
    final List<String> languages = XgramSpeechPacks.ready();
    if (languages.isEmpty() || isStopped()) {
      final String error = Lang.getString(!languages.isEmpty() ? R.string.XgramSpeechTinyOff : XgramSpeechPacks.isLoadingAny() ? R.string.XgramSpeechTinyWait : R.string.XgramSpeechTinyNoLanguage);
      UI.post(() -> listener.onError(error));
      return;
    }
    XgramSpeechAudio.withFile(tdlib, file, path -> thread.execute(() -> {
      try {
        hear(path, languages, listener);
      } catch (Throwable t) {
        Log.w("XGram: TinyASR", t);
        UI.post(() -> listener.onError(Lang.getString(R.string.XgramTranscriptFailed)));
      }
    }), listener::onError);
  }

  // One recording at a time, on its own thread

  private static final class Word {
    final String text;
    final float start, end;
    final boolean isJoined;

    Word (String text, float start, float end, boolean isJoined) {
      this.text = text;
      this.start = start;
      this.end = end;
      this.isJoined = isJoined;
    }
  }

  private static final class Samples extends OutputStream {
    short[] data = new short[RATE];
    int count;
    private int low = -1;

    @Override
    public void write (int b) {
      if (low == -1) {
        low = b & 0xff;
        return;
      }
      if (count == data.length) {
        data = Arrays.copyOf(data, data.length + data.length / 2);
      }
      data[count++] = (short) (low | b << 8);
      low = -1;
    }

    @Override
    public void write (byte[] b, int off, int len) {
      for (int i = off; i < off + len; i++) {
        write(b[i]);
      }
    }
  }

  private static void hear (String path, List<String> languages, XgramLocalSpeech.Listener listener) throws Exception {
    if (!load()) {
      UI.post(() -> listener.onError(Lang.getString(R.string.XgramSpeechTinyMissing)));
      return;
    }
    final Samples audio = new Samples();
    final short[] opus = N.xgramDecodeOpus(path, MAX_SECONDS); // what voice messages are
    if (opus != null && opus.length > 0) {
      audio.data = opus;
      audio.count = opus.length;
    } else {
      XgramSpeechAudio.decode(path, audio, () -> audio.count >= MAX_SECONDS * RATE);
    }
    if (audio.count == 0) {
      throw new IOException("no audio");
    }
    makeLouder(audio.data, audio.count);

    // From here to the end of the finally block the library works: when it takes the app with it, the number stays
    Settings.instance().putInt(XgramSettings.KEY_SPEECH_RUNS, crashes() + 1);
    try {
      final int threads = XgramTinyAsr.pinToFastCores();
      final String language = languages.size() == 1 ? languages.get(0) : detect(audio, languages, threads);
      final long models = models(XgramSpeechPacks.packOf(language), threads);
      final List<Word> words = new ArrayList<>();
      recognize(models, language, 0, audio.data, 0, audio.count, words, () -> {
        final String text = textOf(words, null);
        UI.post(() -> listener.onText(text, false));
      });
      final float length = (float) audio.count / RATE;
      hearGaps(models, language, audio, length, words);
      final List<Float> starts = new ArrayList<>();
      final String text = textOf(words, starts);
      final float[] shares = new float[starts.size()];
      for (int i = 0; i < shares.length; i++) {
        shares[i] = Math.min(1f, starts.get(i) / length);
      }
      UI.post(() -> {
        if (listener instanceof Listener) {
          ((Listener) listener).onTimes(shares);
        }
        listener.onText(text, true);
      });
    } finally {
      setCrashes(0);
      Settings.instance().putInt(XgramSettings.KEY_SPEECH_RUNS, 0);
      UI.removePendingRunnable(release);
      UI.post(release, KEEP);
    }
  }

  /** The loudest thousandth at half of the full range, but at most 30 times as loud. */
  private static void makeLouder (short[] data, int count) {
    final int[] levels = new int[32769];
    for (int i = 0; i < count; i++) {
      levels[Math.abs((int) data[i])]++;
    }
    int peak = 32768;
    for (long above = levels[peak]; peak > 1 && above * 1000 < count; above += levels[peak]) {
      peak--;
    }
    final float gain = Math.min(16384f / peak, 30f);
    for (int i = 0; i < count; i++) {
      data[i] = (short) Math.max(-32768, Math.min(32767, (int) (data[i] * gain)));
    }
  }

  private static byte[] read (File file) throws IOException {
    try (InputStream in = new FileInputStream(file)) {
      final ByteArrayOutputStream out = new ByteArrayOutputStream((int) file.length());
      final byte[] buffer = new byte[64 * 1024];
      for (int read = in.read(buffer); read != -1; read = in.read(buffer)) {
        out.write(buffer, 0, read);
      }
      return out.toByteArray();
    }
  }

  /** Which of the picked languages it is, by its first half minute. The first one when nobody speaks. */
  private static String detect (Samples audio, List<String> languages, int threads) throws IOException {
    final long detector = XgramTinyAsr.loadDetector(read(XgramSpeechPacks.DETECTOR.file()), read(XgramSpeechPacks.VOICE.file()), threads);
    if (detector == 0) {
      return languages.get(0);
    }
    try {
      final String found = XgramTinyAsr.detect(detector, audio.data, Math.min(audio.count, 30 * RATE), android.text.TextUtils.join(",", languages), new float[1]);
      return found != null && languages.contains(found) ? found : languages.get(0);
    } finally {
      XgramTinyAsr.freeDetector(detector);
    }
  }

  private static long loadedModels;
  private static @Nullable String loadedName;
  private static final Runnable release = () -> thread.execute(XgramTinySpeech::free);

  private static void free () {
    if (loadedModels != 0) {
      XgramTinyAsr.free(loadedModels);
      loadedModels = 0;
      loadedName = null;
    }
  }

  private static long models (XgramSpeechPacks.Pack pack, int threads) throws IOException {
    if (loadedModels != 0 && pack.name.equals(loadedName)) {
      return loadedModels;
    }
    free();
    final String[] error = new String[1];
    loadedModels = XgramTinyAsr.load(pack.file().getPath(), XgramSpeechPacks.VOICE.file().getPath(), XgramSpeechPacks.PARAGRAPHS.file().getPath(), threads, error);
    if (loadedModels == 0) {
      throw new IOException(error[0]);
    }
    loadedName = pack.name;
    return loadedModels;
  }

  /** Hears a stretch of the recording; its words are added with their times in the whole one. */
  private static void recognize (long models, String language, int beam, short[] data, int from, int to, List<Word> words, @Nullable Runnable onWords) throws Exception {
    final String[] error = new String[1];
    final long file = XgramTinyAsr.open(models, language, beam, error);
    if (file == 0) {
      throw new IOException(error[0]);
    }
    try {
      final float offset = (float) from / RATE;
      final short[] chunk = new short[CHUNK];
      for (int at = from; at < to || at == from; at += CHUNK) {
        final int count = Math.min(CHUNK, to - at);
        System.arraycopy(data, at, chunk, 0, count);
        XgramTinyAsr.push(file, chunk, count);
        if (at + CHUNK >= to) {
          XgramTinyAsr.finish(file);
        }
        boolean isNew = false;
        for (byte[] found = XgramTinyAsr.next(file); found != null; found = XgramTinyAsr.next(file)) {
          final JSONArray list = new JSONArray(new String(found, StandardCharsets.UTF_8));
          for (int i = 0; i < list.length(); i++) {
            final JSONObject word = list.getJSONObject(i);
            words.add(new Word(word.getString("text"), offset + (float) word.getDouble("start"), offset + (float) word.getDouble("end"), word.optBoolean("join")));
            isNew = true;
          }
        }
        if (isNew && onWords != null) {
          onWords.run();
        }
      }
    } finally {
      XgramTinyAsr.close(file);
    }
  }

  private static void hearGaps (long models, String language, Samples audio, float length, List<Word> words) throws Exception {
    final List<Word> found = new ArrayList<>();
    float end = 0;
    for (int i = 0; i <= words.size(); i++) {
      final float start = i < words.size() ? words.get(i).start : length;
      if (start - end >= GAP) {
        final int from = Math.max(0, (int) (end * RATE)), to = Math.min(audio.count, (int) (start * RATE));
        if (from < to) {
          recognize(models, language, 1, audio.data, from, to, found, null);
        }
      }
      end = i < words.size() ? words.get(i).end : end;
    }
    if (!found.isEmpty()) {
      words.addAll(found);
      Collections.sort(words, (a, b) -> Float.compare(a.start, b.start));
    }
  }

  /** @param starts gets the time of each word between spaces, as they are counted for live captions */
  private static String textOf (List<Word> words, @Nullable List<Float> starts) {
    final StringBuilder text = new StringBuilder();
    for (Word word : words) {
      if (!word.isJoined && text.length() > 0 && !Character.isWhitespace(text.charAt(text.length() - 1))) {
        text.append(' ');
      }
      boolean inWord = text.length() > 0 && !Character.isWhitespace(text.charAt(text.length() - 1));
      for (int i = 0; i < word.text.length(); i++) {
        final boolean isSpace = Character.isWhitespace(word.text.charAt(i));
        if (!isSpace && !inWord && starts != null) {
          starts.add(word.start);
        }
        inWord = !isSpace;
      }
      text.append(word.text);
    }
    return text.toString().trim();
  }
}
