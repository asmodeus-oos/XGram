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

import org.thunderdog.challegram.unsorted.Settings;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Which files you sent, for the page Uploads and downloads: TDLib has such a list for the downloads only. Just the chats' and the
 * messages' ids, on this phone, for each account; the messages themselves are read when the page opens. The newest is the last one.
 */
public final class XgramSentFiles {
  private XgramSentFiles () { }

  public static final String PREFIX = "xgram_sent_";

  /** The oldest leave then: the page asks TDLib for all of them. */
  private static final int MAX_COUNT = 300;

  /** By account: chat, message, chat, message... */
  private static final Map<Integer, long[]> cache = new HashMap<>();

  private static String key (int accountId) {
    return PREFIX + accountId + "_ids";
  }

  /** Not to be changed. */
  public static synchronized long[] ids (int accountId) {
    long[] ids = cache.get(accountId);
    if (ids == null) {
      ids = Settings.instance().getLongArray(key(accountId));
      if (ids == null || ids.length % 2 != 0) {
        ids = new long[0];
      }
      cache.put(accountId, ids);
    }
    return ids;
  }

  private static void save (int accountId, long[] ids) {
    cache.put(accountId, ids);
    if (ids.length == 0) {
      Settings.instance().remove(key(accountId));
    } else {
      Settings.instance().putLongArray(key(accountId), ids);
    }
  }

  public static synchronized void add (int accountId, long chatId, long messageId) {
    final long[] ids = ids(accountId);
    final int from = Math.max(0, ids.length + 2 - MAX_COUNT * 2);
    final long[] now = Arrays.copyOfRange(ids, from, ids.length + 2);
    now[now.length - 2] = chatId;
    now[now.length - 1] = messageId;
    save(accountId, now);
  }

  /** Returns whether any of them was there. */
  public static synchronized boolean remove (int accountId, long chatId, long[] messageIds) {
    final long[] ids = ids(accountId);
    final long[] now = new long[ids.length];
    int count = 0;
    for (int i = 0; i < ids.length; i += 2) {
      if (ids[i] != chatId || !contains(messageIds, ids[i + 1])) {
        now[count++] = ids[i];
        now[count++] = ids[i + 1];
      }
    }
    if (count == ids.length) {
      return false;
    }
    save(accountId, Arrays.copyOf(now, count));
    return true;
  }

  private static boolean contains (long[] ids, long id) {
    for (long one : ids) {
      if (one == id) {
        return true;
      }
    }
    return false;
  }

  public static synchronized void clear (int accountId) {
    if (ids(accountId).length > 0) {
      save(accountId, new long[0]);
    }
  }

  // Downloaded files that leave the phone with the page. Not in the settings backup, and for each account: it is the number of
  // days you said yes to. Another one (a restored backup, a reset, the page of another account) deletes nothing.

  private static String deleteKey (int accountId) {
    return PREFIX + accountId + "_delete_days";
  }

  /** After how many days the account's downloaded files leave the phone, 0: they stay. */
  public static int deletesAfterDays (int accountId) {
    final int days = com.fahadali.xgram.XgramSettings.instance().transfersDays();
    return days > 0 && Settings.instance().getInt(deleteKey(accountId), 0) == days ? days : 0;
  }

  /** You said yes to {@code days}; 0: files stay. */
  public static void setDeletesAfterDays (int accountId, int days) {
    if (days > 0) {
      Settings.instance().putInt(deleteKey(accountId), days);
    } else {
      Settings.instance().remove(deleteKey(accountId));
    }
  }

  /** The account logged out, its keys are gone. */
  public static synchronized void forgetAccount (int accountId) {
    cache.remove(accountId);
  }
}
