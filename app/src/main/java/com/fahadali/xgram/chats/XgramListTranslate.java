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

import android.os.SystemClock;
import android.util.LruCache;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.fahadali.xgram.XgramSettings;

import org.drinkless.tdlib.TdApi;
import org.thunderdog.challegram.data.ContentPreview;
import org.thunderdog.challegram.data.TGChat;
import org.thunderdog.challegram.data.TranslationsManager;
import org.thunderdog.challegram.telegram.Tdlib;
import org.thunderdog.challegram.tool.UI;
import org.thunderdog.challegram.unsorted.AppContext;
import org.thunderdog.challegram.unsorted.Settings;
import org.thunderdog.challegram.util.LanguageDetector;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

import me.vkryl.core.StringUtils;
import tgx.td.Td;

/**
 * The last message in the chat list, translated, in chats that are translated when they are open ({@link
 * XgramAutoTranslate}): not secret chats, not your own messages. Only rows on screen, one after the other, and only
 * once a chat has been quiet for a moment, so a busy group doesn't send a request for every message. The translation is
 * the one an open chat uses: neither place asks twice for the same text.
 */
public final class XgramListTranslate {
  private XgramListTranslate () { }

  private static final long QUIET = 1_500, FIRST_PAUSE = 10_000, MAX_PAUSE = 10 * 60_000;
  /** Without an answer the next row's turn comes. */
  private static final long TIMEOUT = 30_000;
  /** The row has space for two lines: of a long post its beginning is enough. */
  private static final int MAX_LENGTH = 400;

  private static final TdApi.FormattedText NOTHING = new TdApi.FormattedText("", new TdApi.TextEntity[0]);
  /** Language and text: its translation, or {@link #NOTHING} when it stays as it is. */
  private static final LruCache<String, TdApi.FormattedText> done = new LruCache<>(300);

  private static final class Waiting {
    final TGChat row;
    final TdApi.FormattedText text;
    final String key;
    final long since;

    Waiting (TGChat row, TdApi.FormattedText text, String key, long since) {
      this.row = row;
      this.text = text;
      this.key = key;
      this.since = since;
    }
  }

  private static final Map<TGChat, Waiting> queue = new LinkedHashMap<>();
  private static @Nullable Waiting current;
  private static long pausedUntil, pause;

  private static String key (String language, TdApi.FormattedText text) {
    return language + "\u0001" + text.text;
  }

  /** The words of the row to translate, or null: the app's own text, an own message, a chat that isn't translated. */
  private static @Nullable TdApi.FormattedText textOf (Tdlib tdlib, @Nullable TdApi.Chat chat, @Nullable ContentPreview preview) {
    if (!XgramSettings.instance().translateList() || chat == null || preview == null || preview.isTranslatable || preview.hideAuthor || Td.isEmpty(preview.formattedText)) {
      return null;
    }
    final TdApi.Message message = chat.lastMessage;
    if (message == null || message.isOutgoing || tdlib.isServiceNotificationsChat(chat.id) || !XgramAutoTranslate.isEnabled(tdlib, chat.id)) { // (login codes)
      return null;
    }
    final TdApi.FormattedText text = preview.formattedText;
    if (text.text.length() <= MAX_LENGTH) {
      return text;
    }
    final int space = text.text.lastIndexOf(' ', MAX_LENGTH);
    return Td.substring(text, 0, space > MAX_LENGTH / 2 ? space : text.text.offsetByCodePoints(0, MAX_LENGTH / 2));
  }

  /** What the row shows instead of [preview]'s text, when it is known already. */
  public static @Nullable TdApi.FormattedText find (Tdlib tdlib, @Nullable TdApi.Chat chat, @Nullable ContentPreview preview) {
    final TdApi.FormattedText text = textOf(tdlib, chat, preview);
    final TdApi.FormattedText translation = text != null ? done.get(key(XgramAutoTranslate.targetLanguage(), text)) : null;
    return translation != NOTHING ? translation : null;
  }

  /** The row is on screen, or its text changed there (main thread). */
  public static void check (TGChat row, @Nullable ContentPreview preview) {
    final TdApi.FormattedText text = textOf(row.xgramTdlib(), row.getChat(), preview);
    if (text == null) {
      queue.remove(row);
      return;
    }
    final String key = key(XgramAutoTranslate.targetLanguage(), text);
    final Waiting before = queue.get(row);
    if (before != null && before.key.equals(key) || current != null && current.row == row && current.key.equals(key)) {
      return;
    }
    queue.remove(row);
    if (done.get(key) == null) {
      queue.put(row, new Waiting(row, text, key, SystemClock.uptimeMillis()));
      pumpIn(QUIET);
    }
  }

  private static final Runnable pump = XgramListTranslate::pump;

  /** The app is in front again: rows whose message changed meanwhile. */
  public static void onResume () {
    if (!queue.isEmpty()) {
      pumpIn(QUIET);
    }
  }

  private static void pumpIn (long delay) {
    UI.removePendingRunnable(pump);
    UI.post(pump, Math.max(1, delay));
  }

  private static void pump () {
    if (current != null || queue.isEmpty() || UI.getUiState() != UI.State.RESUMED) { // (goes on in onResume)
      return;
    }
    final long now = SystemClock.uptimeMillis();
    if (now < pausedUntil) {
      pumpIn(pausedUntil - now);
      return;
    }
    long next = Long.MAX_VALUE;
    for (Iterator<Waiting> it = queue.values().iterator(); it.hasNext(); ) {
      final Waiting waiting = it.next();
      if (!waiting.row.xgramIsOnScreen()) {
        it.remove(); // asked again when it comes back
        continue;
      }
      final long left = waiting.since + QUIET - now;
      if (left > 0) {
        next = Math.min(next, left);
        continue;
      }
      it.remove();
      current = waiting;
      translate(waiting);
      return;
    }
    if (next != Long.MAX_VALUE) {
      pumpIn(next);
    }
  }

  /** "Haha. Nice.": the language of one or two words is a guess, so only words in other letters than one's own count. */
  private static boolean isTooShort (String text, String to) {
    final String[] words = text.trim().split("\\s+");
    if (words.length > 2) {
      return false;
    }
    final java.util.Locale target = java.util.Locale.forLanguageTag(XgramAutoTranslate.base(to));
    return script(text) == script(target.getDisplayLanguage(target));
  }

  private static @Nullable Character.UnicodeScript script (String text) {
    for (int i = 0; i < text.length(); i++) {
      if (Character.isLetter(text.charAt(i))) {
        return Character.UnicodeScript.of(text.charAt(i));
      }
    }
    return null;
  }

  private static void translate (Waiting waiting) {
    final Runnable timeout = () -> finish(waiting, null, FIRST_PAUSE);
    UI.post(timeout, TIMEOUT);
    LanguageDetector.detectLanguage(AppContext.get(), waiting.text.text, from -> UI.post(() -> {
      final String to = XgramAutoTranslate.targetLanguage();
      if (isTooShort(waiting.text.text, to) || StringUtils.isEmpty(from) || "und".equals(from) || StringUtils.isEmpty(to) || XgramAutoTranslate.sameLanguage(from, to) || Settings.instance().isNotTranslatableLanguage(from)) {
        UI.removePendingRunnable(timeout);
        finish(waiting, NOTHING, 0);
        return;
      }
      final TdApi.FormattedText[] result = new TdApi.FormattedText[1];
      final TranslationsManager manager = new TranslationsManager(waiting.row.xgramTdlib(), new TranslationsManager.Translatable() {
        @Override
        public String getOriginalMessageLanguage () {
          return from;
        }

        @Override
        public TdApi.FormattedText getTextToTranslate () {
          return waiting.text;
        }

        @Override
        public long xgramChatId () {
          return waiting.row.getChatId();
        }
      }, (status, animated) -> { }, translation -> result[0] = translation, error -> { });
      manager.xgramRequestTranslation(to, false, (error, errorText, notice, sent) -> {
        UI.removePendingRunnable(timeout);
        if (error == null) {
          pause = 0;
          finish(waiting, Td.isEmpty(result[0]) ? NOTHING : result[0], 0);
        } else if (XgramAutoTranslate.isTemporary(error)) {
          pause = pause == 0 ? FIRST_PAUSE : Math.min(MAX_PAUSE, pause * 2);
          finish(waiting, null, Math.max(pause, XgramAutoTranslate.retryAfter(error)));
        } else {
          finish(waiting, NOTHING, 0);
        }
      });
    }), error -> UI.post(() -> {
      UI.removePendingRunnable(timeout);
      finish(waiting, NOTHING, 0);
    }));
  }

  /** @param translation null: not now, the row asks again */
  private static void finish (@NonNull Waiting waiting, @Nullable TdApi.FormattedText translation, long wait) {
    if (translation != null) {
      done.put(waiting.key, translation); // (an answer after the time was up is still good)
    }
    if (current == waiting) {
      current = null;
      if (wait > 0) {
        pausedUntil = SystemClock.uptimeMillis() + wait;
      }
      if (translation == null && !queue.containsKey(waiting.row)) {
        queue.put(waiting.row, waiting);
      }
      pumpIn(wait);
    }
    if (translation != null && translation != NOTHING) {
      waiting.row.xgramCheckTranslation();
    }
  }
}
