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
package com.fahadali.xgram.files;

import androidx.annotation.Nullable;

import org.drinkless.tdlib.TdApi;
import org.thunderdog.challegram.data.TD;
import org.thunderdog.challegram.telegram.Tdlib;
import org.thunderdog.challegram.telegram.TdlibFilesManager;

import java.util.HashMap;
import java.util.Map;

import me.vkryl.core.reference.ReferenceList;
import tgx.td.ChatId;

/**
 * Downloads: the files you tapped to download, on Telegram's own list (as in the official apps). TDLib keeps the list, tells
 * how far each file is and goes on with them after a restart. The page is compose/pages/DownloadsPage.kt.
 *
 * <p>Telegram X downloads a file with DownloadFile, which TDLib runs apart from the list. So both are asked: a tap also puts
 * the file on the list ({@link #started}), and when you stop it, wherever, it is paused there ({@link #stopped}), else the list would
 * go on loading it. Automatic downloads are not listed.
 *
 * <p>What you are sending is on the same page and in the same ring: {@link XgramUploads}.
 */
public final class XgramDownloads {
  private XgramDownloads () { }

  public interface Listener {
    /** UI thread: how far the files on their way are, or whether there are any. */
    void onDownloadsProgress (Tdlib tdlib);
  }

  /** The files on their way, all together. */
  private static final class Progress {
    long total, loaded;
    /** The button shows; a file that is here within a moment never brings it up. */
    boolean isShown;
    /** Nothing is on its way any more; the button stays a moment, in case more comes. */
    boolean isDone;
    /** Done, and all of it arrived, while the other way is still going: it stays in the ring until that is done too. */
    boolean isKept;
  }

  private static final long SETTLE_MS = 1000L;

  private static final int DOWNLOADS = 0, UPLOADS = 1;

  // By account slot and DOWNLOADS or UPLOADS, main thread. TDLib tells its counts whenever it starts, so an account that takes a
  // slot over clears it.
  private static final Map<Integer, Progress> progress = new HashMap<>();
  private static final ReferenceList<Listener> listeners = new ReferenceList<>(true);

  public static void addListener (Listener listener) {
    listeners.add(listener);
  }

  public static void removeListener (Listener listener) {
    listeners.remove(listener);
  }

  /** What a tap downloads is worth finding again: files, videos, music and GIFs. Photos and voice messages are not. */
  public static boolean isListed (int fileType) {
    return fileType == TdlibFilesManager.DOWNLOAD_FLAG_FILE || fileType == TdlibFilesManager.DOWNLOAD_FLAG_VIDEO ||
      fileType == TdlibFilesManager.DOWNLOAD_FLAG_MUSIC || fileType == TdlibFilesManager.DOWNLOAD_FLAG_GIF;
  }

  public static boolean isListed (TdApi.Message message) {
    switch (message.content.getConstructor()) {
      case TdApi.MessageDocument.CONSTRUCTOR:
      case TdApi.MessageVideo.CONSTRUCTOR:
      case TdApi.MessageAudio.CONSTRUCTOR:
      case TdApi.MessageAnimation.CONSTRUCTOR:
        return true;
    }
    return false;
  }

  /**
   * You asked for a message's file: it goes on the list. Not from secret, hidden and locked chats, whose files' names and
   * pictures stay in them. TDLib refuses what can't be there (not sent yet, self-destructing).
   */
  public static void started (Tdlib tdlib, @Nullable TdApi.File file, long chatId, long messageId, int priority) {
    if (file != null && file.id > 0 && chatId != 0 && messageId != 0 && !TD.isFileLoaded(file) &&
        !ChatId.isSecret(chatId) && !com.fahadali.xgram.chats.XgramHiddenChats.isHidden(tdlib, chatId) && !tdlib.hasPasscode(chatId)) {
      tdlib.send(new TdApi.AddFileToDownloads(file.id, chatId, messageId, priority), (result, error) -> { });
    }
  }

  /** The file's download was stopped, wherever: on the list it is paused. An error only says that it isn't there. */
  public static void stopped (Tdlib tdlib, int fileId) {
    tdlib.send(new TdApi.ToggleDownloadIsPaused(fileId, true), (ok, error) -> { });
  }

  /** The list's pause button: Telegram X's own download of the file stops with it. */
  public static void pause (Tdlib tdlib, TdApi.File file) {
    if (!tdlib.files().cancelDownloadOrUploadFile(file, false, true)) { // else it does both
      tdlib.send(new TdApi.CancelDownloadFile(file.id, false), (ok, error) -> { });
      stopped(tdlib, file.id);
    }
  }

  public static void resume (Tdlib tdlib, TdApi.File file) {
    tdlib.send(new TdApi.ToggleDownloadIsPaused(file.id, false), (ok, error) -> { });
    tdlib.files().downloadFile(file, com.fahadali.xgram.XgramDownloadBoost.tappedPriority(), null);
  }

  /** Off the list; one that isn't finished stops. {@code deleteFile}: what was downloaded leaves the phone too. */
  public static void remove (Tdlib tdlib, int fileId, @Nullable TdApi.File file, boolean isFinished, boolean deleteFile) {
    if (!isFinished && file != null) {
      pause(tdlib, file);
    }
    tdlib.send(new TdApi.RemoveFileFromDownloads(fileId, deleteFile), tdlib.typedOkHandler());
  }

  /** The finished ones leave the list, their files stay on the phone. */
  public static void clearFinished (Tdlib tdlib) {
    tdlib.send(new TdApi.RemoveAllFilesFromDownloads(false, true, false), tdlib.typedOkHandler());
  }

  // Old downloads can leave the phone too: the switch on the page, off by default

  private static final long CLEAN_UP_DELAY_MS = 30_000L, CLEAN_UP_EVERY_MS = 6 * 60 * 60 * 1000L;

  /** The page is silent about hidden chats and those behind a passcode of their own. */
  public static boolean isOnPage (Tdlib tdlib, long chatId) {
    return !com.fahadali.xgram.chats.XgramHiddenChats.isHidden(tdlib, chatId) && !tdlib.hasPasscode(chatId);
  }

  /** By account slot, main thread: when old files were looked for last. */
  private static final Map<Integer, Long> cleanedUp = new HashMap<>();

  /** Comes when TDLib starts and with every download: a while after the start, then a few times a day. */
  private static void cleanUpNowAndThen (Tdlib tdlib) {
    final long now = android.os.SystemClock.elapsedRealtime();
    final Long last = cleanedUp.get(tdlib.id());
    if (last == null || now - last > CLEAN_UP_EVERY_MS) {
      cleanedUp.put(tdlib.id(), now);
      tdlib.ui().postDelayed(() -> deleteOldFiles(tdlib), CLEAN_UP_DELAY_MS);
    }
  }

  /**
   * What was downloaded longer ago than it stays on the page leaves the phone, if you said yes to that. Only files that TDLib keeps
   * in its own folder: it deletes nothing outside of it. What you sent is not on its list, and chats the page doesn't show keep
   * theirs. The time is the server's, as the dates are.
   */
  public static void deleteOldFiles (Tdlib tdlib) {
    final int days = XgramSentFiles.deletesAfterDays(tdlib.id());
    if (days > 0) {
      deleteOldFiles(tdlib, tdlib.currentTimeMillis() / 1000L - days * 24L * 60L * 60L, "");
    }
  }

  private static void deleteOldFiles (Tdlib tdlib, long before, String offset) {
    tdlib.sendOptional(new TdApi.SearchFileDownloads("", false, true, offset, 100), result -> { // it doesn't wake an account that sleeps
      if (result instanceof TdApi.FoundFileDownloads) {
        final TdApi.FoundFileDownloads found = (TdApi.FoundFileDownloads) result;
        tdlib.ui().post(() -> {
          if (XgramSentFiles.deletesAfterDays(tdlib.id()) == 0) {
            return; // turned off meanwhile
          }
          for (TdApi.FileDownload download : found.files) {
            if (download.completeDate != 0 && download.completeDate < before && isOnPage(tdlib, download.message.chatId) && !org.thunderdog.challegram.telegram.TdlibManager.instance().player().isPlayingFileId(download.fileId)) {
              tdlib.sendOptional(new TdApi.RemoveFileFromDownloads(download.fileId, true), ok -> { });
            }
          }
          if (!found.nextOffset.isEmpty()) {
            deleteOldFiles(tdlib, before, found.nextOffset);
          }
        });
      }
    });
  }

  /** TDLib thread, {@code updateFileDownloads}: all zero once everything is here, or paused. */
  public static void onUpdate (Tdlib tdlib, TdApi.UpdateFileDownloads update) {
    tdlib.ui().post(() -> update(tdlib, update));
  }

  private static void update (Tdlib tdlib, TdApi.UpdateFileDownloads update) {
    cleanUpNowAndThen(tdlib);
    follow(tdlib, DOWNLOADS, update.totalCount > 0 && (update.totalSize == 0 || update.downloadedSize < update.totalSize),
      update.totalSize, update.downloadedSize, update.totalCount > 0);
  }

  /** Main thread, {@link XgramUploads}: how far what you are sending is. */
  static void onUploads (Tdlib tdlib, boolean isRunning, long total, long sent, boolean isSent) {
    follow(tdlib, UPLOADS, isRunning, total, sent, isSent);
  }

  /** {@code isComplete}, when nothing is on its way any more: all of it arrived, it wasn't paused or stopped. */
  private static void follow (Tdlib tdlib, int kind, boolean isRunning, long total, long loaded, boolean isComplete) {
    final int account = keyOf(tdlib, kind);
    Progress now = progress.get(account);
    if (isRunning) {
      if (now == null || now.isDone) {
        final Progress next = new Progress();
        next.isShown = now != null && now.isShown;
        progress.put(account, next);
        if (!next.isShown) {
          tdlib.ui().postDelayed(() -> {
            if (progress.get(account) == next && !next.isDone) {
              next.isShown = true;
              tell(tdlib);
            }
          }, SETTLE_MS);
        }
        now = next;
      }
      now.total = total;
      now.loaded = loaded;
    } else if (now == null || now.isDone) {
      return;
    } else {
      now.isDone = true;
      if (!now.isShown) {
        progress.remove(account);
        return;
      }
      if (isComplete) {
        now.isKept = true;
        now.loaded = now.total; // the last byte, not a pause: the ring closes
      }
      final Progress last = now;
      tdlib.ui().postDelayed(() -> leave(tdlib, kind, last), SETTLE_MS);
    }
    if (now.isShown) {
      tell(tdlib);
    }
  }

  /** One way is done. Its part stays while the other way is still going, else the ring would jump back. */
  private static void leave (Tdlib tdlib, int kind, Progress last) {
    final int key = keyOf(tdlib, kind), otherKey = keyOf(tdlib, 1 - kind);
    if (progress.get(key) != last) {
      return;
    }
    final Progress other = progress.get(otherKey);
    if (last.isKept && other != null && other.isShown && !other.isDone) {
      return;
    }
    progress.remove(key);
    if (other != null && other.isDone && other.isKept) {
      progress.remove(otherKey);
    }
    tell(tdlib);
  }

  /** For Kotlin, which can't name ChatId (a file of Kotlin functions with a name for Java). */
  static boolean isSecret (long chatId) {
    return ChatId.isSecret(chatId);
  }

  private static void tell (Tdlib tdlib) {
    for (Listener listener : listeners) {
      listener.onDownloadsProgress(tdlib);
    }
  }

  private static int keyOf (Tdlib tdlib, int kind) {
    return tdlib.id() * 2 + kind;
  }

  private static boolean isShown (Tdlib tdlib, int kind) {
    final Progress now = progress.get(keyOf(tdlib, kind));
    return now != null && now.isShown;
  }

  /** Main thread. How far the files on their way are, both ways together, 0 to 1, or below 0: the button isn't needed. */
  public static float progress (Tdlib tdlib) {
    long total = 0, loaded = 0;
    boolean isShown = false;
    for (int kind = DOWNLOADS; kind <= UPLOADS; kind++) {
      if (isShown(tdlib, kind)) {
        final Progress now = progress.get(keyOf(tdlib, kind));
        isShown = true;
        total += now.total;
        loaded += now.loaded;
      }
    }
    return !isShown ? -1f : total > 0 ? Math.max(0f, Math.min(1f, (float) ((double) loaded / total))) : 0f;
  }

  /** Main thread. The button is there only for what you are sending: its arrow points up. */
  public static boolean isOnlyUploads (Tdlib tdlib) {
    if (!isShown(tdlib, UPLOADS)) {
      return false;
    }
    return !isShown(tdlib, DOWNLOADS) || (progress.get(keyOf(tdlib, DOWNLOADS)).isDone && !progress.get(keyOf(tdlib, UPLOADS)).isDone);
  }
}
