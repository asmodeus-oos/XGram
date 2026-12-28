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

import android.widget.Toast;

import androidx.annotation.DrawableRes;
import androidx.annotation.Nullable;

import org.drinkless.tdlib.TdApi;
import org.json.JSONArray;
import org.thunderdog.challegram.R;
import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.navigation.ViewController;
import org.thunderdog.challegram.telegram.RightId;
import org.thunderdog.challegram.telegram.Tdlib;
import org.thunderdog.challegram.tool.UI;
import org.thunderdog.challegram.ui.ChatsController;
import org.thunderdog.challegram.unsorted.Settings;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Favorite chats: the first ones in the share sheet, right after Saved Messages, in the user's order. Added and removed by
 * holding a chat there, or in Message box and sending. Kept on this phone for each account.
 */
public final class XgramShareFavorites {
  private XgramShareFavorites () { }

  public static final String PREFIX = "xgram_sf_";

  private static final Map<Integer, long[]> cache = new HashMap<>();

  private static String key (int accountId) {
    return PREFIX + accountId + "_ids";
  }

  /** All of them, in order. Any thread; not to be changed. */
  public static synchronized long[] ids (int accountId) {
    long[] ids = cache.get(accountId);
    if (ids == null) {
      ids = Settings.instance().getLongArray(key(accountId));
      if (ids == null) {
        ids = new long[0];
      }
      cache.put(accountId, ids);
    }
    return ids;
  }

  private static synchronized void save (int accountId, List<Long> list) {
    final long[] ids = new long[list.size()];
    for (int i = 0; i < ids.length; i++) {
      ids[i] = list.get(i);
    }
    cache.put(accountId, ids);
    if (ids.length == 0) {
      Settings.instance().remove(key(accountId));
    } else {
      Settings.instance().putLongArray(key(accountId), ids);
    }
  }

  private static List<Long> list (int accountId) {
    final List<Long> list = new ArrayList<>();
    for (long id : ids(accountId)) {
      list.add(id);
    }
    return list;
  }

  /** The keys are gone or new ones came (logout, reset, a restored backup): read again. */
  public static synchronized void reload () {
    cache.clear();
  }

  public static boolean isFavorite (Tdlib tdlib, long chatId) {
    if (chatId != 0) {
      for (long id : ids(tdlib.id())) {
        if (id == chatId) {
          return true;
        }
      }
    }
    return false;
  }

  /** A new favorite comes after the others. */
  public static synchronized void setFavorite (Tdlib tdlib, long chatId, boolean isFavorite) {
    final List<Long> list = list(tdlib.id());
    final boolean changed = isFavorite ? !list.contains(chatId) && list.add(chatId) : list.remove((Long) chatId);
    if (changed) {
      save(tdlib.id(), list);
    }
  }

  /** Takes a favorite away; the result puts it back where it was (Undo). */
  public static synchronized Runnable remove (Tdlib tdlib, long chatId) {
    final int accountId = tdlib.id();
    final List<Long> list = list(accountId);
    final int index = list.indexOf(chatId);
    if (index == -1) {
      return () -> { };
    }
    list.remove(index);
    save(accountId, list);
    return () -> putBack(accountId, chatId, index);
  }

  private static synchronized void putBack (int accountId, long chatId, int index) {
    final List<Long> list = list(accountId);
    if (!list.contains(chatId)) {
      list.add(Math.min(index, list.size()), chatId);
      save(accountId, list);
    }
  }

  /** The ones to show in the settings: a hidden chat's name stays out of them. */
  public static List<Long> shown (Tdlib tdlib) {
    final List<Long> list = list(tdlib.id());
    list.removeIf(id -> XgramHiddenChats.isHidden(tdlib, id));
    return list;
  }

  /** The {@link #shown} ones in a new order ({@code keys}: their ids). The ones left out keep being favorites, at the end. */
  public static synchronized void setOrder (Tdlib tdlib, List<String> keys) {
    final List<Long> old = list(tdlib.id()), list = new ArrayList<>();
    for (String key : keys) {
      final Long id = Long.parseLong(key);
      if (old.remove(id)) {
        list.add(id);
      }
    }
    list.addAll(old);
    save(tdlib.id(), list);
  }

  /** Something can be sent there now (as ShareController.accept: the share sheet lists no other chats). */
  public static boolean canShareTo (Tdlib tdlib, @Nullable TdApi.Chat chat) {
    if (chat == null || !tdlib.chatAvailable(chat)) {
      return false;
    }
    final Tdlib.RestrictionStatus status = tdlib.getRestrictionStatus(chat, RightId.SEND_BASIC_MESSAGES);
    return status == null || !status.isGlobal() || tdlib.canSendSendSomeMedia(chat, true);
  }

  /**
   * TDLib may not have met a chat since the app started: it is read from TDLib's own database (no network). Then
   * {@code after}, on TDLib's thread.
   */
  public static void load (Tdlib tdlib, Runnable after) {
    tdlib.runOnTdlibThread(() -> {
      final List<Long> missing = list(tdlib.id());
      missing.removeIf(id -> tdlib.chat(id) != null);
      if (missing.isEmpty()) {
        after.run();
        return;
      }
      final int[] left = {missing.size()};
      for (long id : missing) {
        tdlib.chat(id, chat -> {
          if (--left[0] == 0) {
            after.run();
          }
        });
      }
    });
  }

  // Rows of the settings pages

  /** {@code isLoaded}: after {@link #load}, so a chat that isn't there now can't be opened any more. */
  public static String title (Tdlib tdlib, long chatId, boolean isLoaded) {
    final TdApi.Chat chat = tdlib.chat(chatId);
    return chat != null ? tdlib.chatTitle(chat) : isLoaded ? Lang.getString(R.string.XgramFavoriteChatsGone) : "…";
  }

  /** Why a favorite isn't in the share sheet now, or null. */
  @Nullable
  public static String note (Tdlib tdlib, long chatId) {
    final TdApi.Chat chat = tdlib.chat(chatId);
    return chat != null && !canShareTo(tdlib, chat) ? Lang.getString(R.string.YouCantSendMessages) : null;
  }

  @DrawableRes
  public static int icon (Tdlib tdlib, long chatId) {
    return tdlib.isChannel(chatId) ? R.drawable.baseline_bullhorn_24 : tdlib.isMultiChat(chatId) ? R.drawable.baseline_group_24 : tdlib.isBotChat(chatId) ? R.drawable.deproko_baseline_bots_24 : R.drawable.baseline_person_24;
  }

  /** Add a chat: the chat list to pick it from. {@code onAdded} on the main thread. */
  public static void pick (ViewController<?> context, Runnable onAdded) {
    final Tdlib tdlib = context.tdlib();
    final ChatsController picker = new ChatsController(context.context(), tdlib);
    picker.setArguments(new ChatsController.Arguments(new ChatsController.PickerDelegate() {
      @Override
      public boolean onChatPicked (TdApi.Chat chat, Runnable onDone) {
        if (tdlib.isSelfChat(chat)) {
          UI.showToast(R.string.XgramFavoriteChatsSaved, Toast.LENGTH_SHORT);
          return false;
        }
        if (!canShareTo(tdlib, chat)) {
          UI.showToast(R.string.YouCantSendMessages, Toast.LENGTH_SHORT);
          return false;
        }
        setFavorite(tdlib, chat.id, true);
        onAdded.run();
        picker.navigateBack();
        return false; // true would open the chat
      }

      @Override
      public int getTitleStringRes () {
        return R.string.XgramFavoriteChatsAdd;
      }
    }));
    context.navigateTo(picker);
  }

  // Backup

  public static JSONArray exportAccount (int accountId) {
    final JSONArray ids = new JSONArray();
    for (long id : ids(accountId)) {
      ids.put(id);
    }
    return ids;
  }

  /** Replaces the account's favorites with a backup's. */
  public static void importAccount (int accountId, @Nullable JSONArray ids) {
    final List<Long> list = new ArrayList<>();
    for (int i = 0; ids != null && i < ids.length(); i++) {
      final long id = ids.optLong(i);
      if (id != 0 && !list.contains(id)) {
        list.add(id);
      }
    }
    save(accountId, list);
  }
}
