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
 */
public final class XgramDownloads {
  private XgramDownloads () { }

  public interface Listener {
    /** UI thread: how far the list's files are, or whether there are any. */
    void onDownloadsProgress (Tdlib tdlib);
  }

  /** The files on their way, all together. */
  private static final class Progress {
    long total, loaded;
    /** The button shows; a file that is here within a moment never brings it up. */
    boolean isShown;
    /** Nothing is on its way any more; the button stays a moment, in case more comes. */
    boolean isDone;
  }

  private static final long SETTLE_MS = 1000L;

  // By account slot, main thread. TDLib tells its counts whenever it starts, so an account that takes a slot over clears it.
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

  /** TDLib thread, {@code updateFileDownloads}: all zero once everything is here, or paused. */
  public static void onUpdate (Tdlib tdlib, TdApi.UpdateFileDownloads update) {
    tdlib.ui().post(() -> update(tdlib, update));
  }

  private static void update (Tdlib tdlib, TdApi.UpdateFileDownloads update) {
    final int account = tdlib.id();
    Progress now = progress.get(account);
    if (update.totalCount > 0 && (update.totalSize == 0 || update.downloadedSize < update.totalSize)) {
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
      now.total = update.totalSize;
      now.loaded = update.downloadedSize;
    } else if (now == null || now.isDone) {
      return;
    } else {
      now.isDone = true;
      if (!now.isShown) {
        progress.remove(account);
        return;
      }
      if (update.totalCount > 0) {
        now.loaded = now.total; // the last byte, not a pause: the ring closes
      }
      final Progress last = now;
      tdlib.ui().postDelayed(() -> {
        if (progress.get(account) == last) {
          progress.remove(account);
          tell(tdlib);
        }
      }, SETTLE_MS);
    }
    if (now.isShown) {
      tell(tdlib);
    }
  }

  private static void tell (Tdlib tdlib) {
    for (Listener listener : listeners) {
      listener.onDownloadsProgress(tdlib);
    }
  }

  /** Main thread. How far the files on their way are, 0 to 1, or below 0: the button isn't needed. */
  public static float progress (Tdlib tdlib) {
    Progress now = progress.get(tdlib.id());
    return now == null || !now.isShown ? -1f : now.total > 0 ? Math.max(0f, Math.min(1f, (float) ((double) now.loaded / now.total))) : 0f;
  }
}
