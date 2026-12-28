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

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.SystemClock;
import android.widget.Toast;

import androidx.annotation.Nullable;

import com.fahadali.xgram.XgramSettings;
import com.google.android.gms.common.moduleinstall.ModuleInstall;
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest;
import com.google.mlkit.common.MlKitException;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import org.drinkless.tdlib.TdApi;
import org.thunderdog.challegram.Log;
import org.thunderdog.challegram.R;
import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.data.TD;
import org.thunderdog.challegram.data.TGMessage;
import org.thunderdog.challegram.navigation.ViewController;
import org.thunderdog.challegram.telegram.Tdlib;
import org.thunderdog.challegram.tool.UI;
import org.thunderdog.challegram.unsorted.AppContext;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import me.vkryl.core.StringUtils;
import me.vkryl.core.lambda.RunnableData;
import tgx.td.ChatId;
import tgx.td.Td;

/**
 * The words in photos, read on the phone (ML Kit, Latin letters; Google Play services downloads the reader once) and kept in a database of
 * its own, so the search in a chat finds them. Read are photos that are downloaded already: those on the screen, and the
 * last ones of a chat that is searched. Nothing is downloaded for it and nothing sent; secret chats are left out.
 */
public final class XgramPictureText {
  private XgramPictureText () { }

  private static final int MAX_SIDE = 1600, LAST_PHOTOS = 300, MAX_FOUND = 100;

  /** One photo at a time, behind everything else the app does. */
  private static final ExecutorService worker = Executors.newSingleThreadExecutor(runnable -> {
    final Thread thread = new Thread(() -> {
      android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
      runnable.run();
    }, "XgramPictureText");
    thread.setDaemon(true);
    return thread;
  });

  /** The search doesn't wait for photos that are still being read. */
  private static final ExecutorService finder = Executors.newSingleThreadExecutor();

  // What was read

  private static final class Store extends SQLiteOpenHelper {
    Store (Context context) {
      super(context, "xgram_pictures.db", null, 1);
    }

    @Override
    public void onCreate (SQLiteDatabase db) {
      db.execSQL("CREATE TABLE pictures (account INTEGER, chat INTEGER, message INTEGER, text TEXT, PRIMARY KEY (account, chat, message))");
    }

    @Override
    public void onUpgrade (SQLiteDatabase db, int from, int to) { }
  }

  private static @Nullable Store store;

  private static synchronized SQLiteDatabase db () {
    if (store == null) {
      store = new Store(AppContext.get());
    }
    return store.getWritableDatabase();
  }

  private static String[] args (Object... values) {
    final String[] args = new String[values.length];
    for (int i = 0; i < args.length; i++) {
      args[i] = String.valueOf(values[i]);
    }
    return args;
  }

  /** The switch went off: what was read goes. */
  public static void forgetAll () {
    worker.execute(XgramPictureText::forgetNow);
  }

  /** The same at once: the app is about to start again. */
  public static synchronized void forgetNow () {
    seen.clear();
    if (store != null) {
      store.close();
      store = null;
    }
    AppContext.get().deleteDatabase("xgram_pictures.db");
  }

  private static void forget (int account, long chatId, List<Long> messageIds) {
    worker.execute(() -> {
      try {
        for (long id : messageIds) {
          db().delete("pictures", "account = ? AND chat = ? AND message = ?", args(account, chatId, id));
        }
      } catch (Throwable t) {
        Log.w("XGram: the words of deleted pictures stay", t);
      }
    });
  }

  public static void forgetAccount (int accountId) {
    worker.execute(() -> {
      try {
        if (AppContext.get().getDatabasePath("xgram_pictures.db").exists()) {
          db().delete("pictures", "account = ?", args(accountId));
        }
      } catch (Throwable t) {
        Log.w("XGram: the words of pictures stay", t);
      }
    });
  }

  // Reading

  /** Photos that are read or waiting, by account, chat and message, while the app runs. */
  private static final Set<String> seen = Collections.synchronizedSet(new HashSet<>());

  private static @Nullable TdApi.File downloaded (@Nullable TdApi.Photo photo) {
    TdApi.File best = null;
    int width = 0;
    if (photo != null) {
      for (TdApi.PhotoSize size : photo.sizes) {
        if (size.width > width && size.width >= 300 && TD.isFileLoaded(size.photo)) {
          best = size.photo;
          width = size.width;
        }
      }
    }
    return best;
  }

  private static @Nullable TdApi.Photo photoOf (TdApi.Message message) {
    return message.content instanceof TdApi.MessagePhoto ? ((TdApi.MessagePhoto) message.content).photo : null;
  }

  /** The message came on the screen. */
  public static void onMessageShown (TGMessage shown) {
    if (!XgramSettings.instance().pictureText() || shown.isSecretChat() || shown.isSponsoredMessage() || shown.isEventLog()) {
      return;
    }
    for (TdApi.Message message : shown.getAllMessages()) {
      read(shown.tdlib(), message);
    }
  }

  private static void read (Tdlib tdlib, TdApi.Message message) {
    if (SystemClock.uptimeMillis() < waitUntil) {
      return;
    }
    final TdApi.File file = message.id > 0 && message.chatId != 0 && message.selfDestructType == null ? downloaded(photoOf(message)) : null;
    final String key = tdlib.id() + "_" + message.chatId + "_" + message.id;
    if (file == null || !seen.add(key)) {
      return;
    }
    final int account = tdlib.id();
    final long chat = message.chatId, id = message.id;
    final String path = file.local.path;
    worker.execute(() -> {
      if (!XgramSettings.instance().pictureText()) {
        return;
      }
      if (SystemClock.uptimeMillis() < waitUntil) {
        seen.remove(key);
        return;
      }
      try {
        try (Cursor c = db().rawQuery("SELECT 1 FROM pictures WHERE account = ? AND chat = ? AND message = ?", args(account, chat, id))) {
          if (c.moveToNext()) {
            return;
          }
        }
        final String text = recognize(path);
        if (text != null) {
          final ContentValues values = new ContentValues();
          values.put("account", account);
          values.put("chat", chat);
          values.put("message", id);
          values.put("text", text.toLowerCase(Locale.ROOT).replaceAll("\\s+", " "));
          db().insertWithOnConflict("pictures", null, values, SQLiteDatabase.CONFLICT_REPLACE);
        }
      } catch (NotReady e) {
        seen.remove(key);
        seen.remove(account + "_" + chat); // and the chat's last photos the next time it is searched
      } catch (Throwable t) {
        Log.w("XGram: a picture can't be read", t);
      }
    });
  }

  private static @Nullable TextRecognizer recognizer;

  private static TextRecognizer recognizer () {
    if (recognizer == null) {
      try {
        recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
      } catch (IllegalStateException e) {
        com.google.mlkit.common.sdkinternal.MlKitContext.zza(AppContext.get()); // as LanguageDetector starts it
        recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
      }
    }
    return recognizer;
  }

  /** The text of the picture, empty when it has none, null when it couldn't be read. On the worker's thread. */
  private static @Nullable String recognize (String path) throws InterruptedException {
    final BitmapFactory.Options options = new BitmapFactory.Options();
    options.inJustDecodeBounds = true;
    BitmapFactory.decodeFile(path, options);
    options.inSampleSize = 1;
    while (Math.max(options.outWidth, options.outHeight) / options.inSampleSize > MAX_SIDE) {
      options.inSampleSize *= 2;
    }
    options.inJustDecodeBounds = false;
    final Bitmap bitmap = BitmapFactory.decodeFile(path, options);
    if (bitmap == null) {
      return null;
    }
    final String[] result = new String[1];
    final CountDownLatch done = new CountDownLatch(1);
    final boolean[] isMissing = new boolean[1];
    recognizer().process(InputImage.fromBitmap(bitmap, 0)).addOnCompleteListener(Runnable::run, task -> {
      if (task.isSuccessful() && task.getResult() != null) {
        result[0] = task.getResult().getText();
      } else {
        final Exception error = task.getException();
        isMissing[0] = !(error instanceof MlKitException) || ((MlKitException) error).getErrorCode() == MlKitException.UNAVAILABLE;
      }
      done.countDown();
    });
    final boolean isDone = done.await(20, TimeUnit.SECONDS);
    if (isMissing[0]) {
      prepare();
      throw new NotReady();
    }
    return isDone ? result[0] : null;
  }

  /** Google Play services doesn't have the reader yet, or there is none on this phone. */
  private static final class NotReady extends RuntimeException { }

  /** No photo is tried before this time (uptime): the reader is on its way. */
  private static volatile long waitUntil;

  /** Asks Google Play services for the reader. */
  private static void prepare () {
    waitUntil = SystemClock.uptimeMillis() + 60_000;
    try {
      ModuleInstall.getClient(AppContext.get()).installModules(ModuleInstallRequest.newBuilder().addApi(recognizer()).build())
        .addOnFailureListener(error -> Log.w("XGram: no text reader", error));
    } catch (Throwable t) {
      Log.w("XGram: no text reader", t);
    }
  }

  /** The switch went on: the reader is there when the first photo is. */
  public static void start () {
    worker.execute(() -> {
      prepare();
      waitUntil = 0; // (it may be there already)
    });
  }

  // The search in a chat

  /** The search is open: the chat's last photos are read, as far as they are on the phone. */
  public static void onSearch (Tdlib tdlib, long chatId) {
    if (!XgramSettings.instance().pictureText() || ChatId.isSecret(chatId) || !seen.add(tdlib.id() + "_" + chatId)) {
      return;
    }
    readBefore(tdlib, chatId, 0, 0);
  }

  private static void readBefore (Tdlib tdlib, long chatId, long fromMessageId, int count) {
    tdlib.send(new TdApi.SearchChatMessages(chatId, null, "", null, fromMessageId, 0, 100, new TdApi.SearchMessagesFilterPhoto()), (found, error) -> {
      if (found == null || found.messages.length == 0) {
        return;
      }
      for (TdApi.Message message : found.messages) {
        read(tdlib, message);
      }
      if (found.nextFromMessageId != 0 && count + found.messages.length < LAST_PHOTOS) {
        readBefore(tdlib, chatId, found.nextFromMessageId, count + found.messages.length);
      }
    });
  }

  /** The photos of the chat with all the words of {@code query} in them, newest first (any thread but this one's). */
  public static void find (Tdlib tdlib, long chatId, @Nullable TdApi.MessageTopic topic, String query, RunnableData<List<TdApi.Message>> after) {
    if (!XgramSettings.instance().pictureText() || ChatId.isSecret(chatId) || query.trim().length() < 2) {
      after.runWithData(Collections.emptyList());
      return;
    }
    finder.execute(() -> {
      final List<Long> ids = new ArrayList<>();
      try {
        final StringBuilder where = new StringBuilder("account = ? AND chat = ?");
        final List<Object> values = new ArrayList<>(Arrays.asList(tdlib.id(), chatId));
        for (String word : query.trim().toLowerCase(Locale.ROOT).split("\\s+")) {
          where.append(" AND text LIKE ? ESCAPE '!'");
          values.add("%" + word.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%");
        }
        try (Cursor c = db().query("pictures", new String[] {"message"}, where.toString(), args(values.toArray()), null, null, "message DESC", Integer.toString(MAX_FOUND))) {
          while (c.moveToNext()) {
            ids.add(c.getLong(0));
          }
        }
      } catch (Throwable t) {
        Log.w("XGram: the words of pictures can't be searched", t);
      }
      if (ids.isEmpty()) {
        after.runWithData(Collections.emptyList());
        return;
      }
      final long[] messageIds = new long[ids.size()];
      for (int i = 0; i < messageIds.length; i++) {
        messageIds[i] = ids.get(i);
      }
      tdlib.send(new TdApi.GetMessages(chatId, messageIds), (messages, error) -> {
        final List<TdApi.Message> found = new ArrayList<>();
        if (messages != null) {
          final List<Long> deleted = new ArrayList<>();
          for (int i = 0; i < messages.messages.length; i++) {
            final TdApi.Message message = messages.messages[i];
            if (message == null) {
              if (i < messageIds.length) {
                deleted.add(messageIds[i]);
              }
            } else if ((topic == null || Td.equalsTo(message.topicId, topic)) && !isInCaption(message, query)) {
              found.add(message);
            }
          }
          if (!deleted.isEmpty()) {
            forget(tdlib.id(), chatId, deleted);
          }
        }
        after.runWithData(found);
      });
    });
  }

  /** Telegram's own search finds this one: it would be counted twice. */
  private static boolean isInCaption (TdApi.Message message, String query) {
    final TdApi.FormattedText caption = Td.textOrCaption(message.content);
    if (Td.isEmpty(caption)) {
      return false;
    }
    final String text = caption.text.toLowerCase(Locale.ROOT);
    for (String word : query.trim().toLowerCase(Locale.ROOT).split("\\s+")) {
      if (!text.contains(word)) {
        return false;
      }
    }
    return true;
  }

  /**
   * A page of the chat's search with the photos that belong between its messages.
   *
   * @param below the page's messages are older than this one (0: the newest page)
   * @param isLast nothing older comes after it
   */
  public static TdApi.Message[] merge (@Nullable TdApi.Message[] page, List<TdApi.Message> photos, long below, boolean isLast) {
    final List<TdApi.Message> merged = new ArrayList<>();
    final Set<Long> ids = new HashSet<>();
    long oldest = 0;
    if (page != null) {
      for (TdApi.Message message : page) {
        merged.add(message);
        ids.add(message.id);
        oldest = message.id;
      }
    }
    for (TdApi.Message photo : photos) {
      if (!ids.contains(photo.id) && (below == 0 || photo.id < below) && (isLast || photo.id > oldest)) {
        merged.add(photo);
      }
    }
    Collections.sort(merged, (a, b) -> Long.compare(b.id, a.id));
    return merged.toArray(new TdApi.Message[0]);
  }

  // One picture: its text to copy

  /** The photo of the message as far as it is on the phone; null for albums, whose menu doesn't say which was pressed, and where copying isn't allowed. */
  static @Nullable TdApi.File photoOf (TGMessage message) {
    return message.getAllMessages().length == 1 && !message.isSecretChat() && message.canBeSaved() && message.getMessage().selfDestructType == null ? downloaded(photoOf(message.getMessage())) : null;
  }

  public static boolean canCopy (@Nullable TdApi.File file) {
    return TD.isFileLoaded(file);
  }

  public static void show (ViewController<?> c, TdApi.File file) {
    final String path = file.local.path;
    worker.execute(() -> {
      String text = null;
      try {
        text = recognize(path);
      } catch (NotReady e) {
        UI.showToast(R.string.XgramPictureTextWait, Toast.LENGTH_LONG);
        return;
      } catch (Throwable t) {
        Log.w("XGram: a picture can't be read", t);
      }
      final String result = text;
      UI.post(() -> {
        if (StringUtils.isEmptyOrBlank(result)) {
          UI.showToast(R.string.XgramPictureTextNone, Toast.LENGTH_SHORT);
        } else if (!c.isDestroyed()) {
          XgramAiTools.showText(c, Lang.getString(R.string.XgramPictureTextCopy), result);
        }
      });
    });
  }
}
