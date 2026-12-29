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

import android.content.Context;

import androidx.annotation.Nullable;

import com.fahadali.xgram.appearance.XgramExpressive;
import com.fahadali.xgram.compose.XgramComposeController;
import com.fahadali.xgram.compose.XgramPage;

import org.drinkless.tdlib.TdApi;
import org.thunderdog.challegram.R;
import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.data.AvatarPlaceholder;
import org.thunderdog.challegram.data.DoubleTextWrapper;
import org.thunderdog.challegram.navigation.ViewController;
import org.thunderdog.challegram.telegram.Tdlib;
import org.thunderdog.challegram.telegram.TdlibAccentColor;
import org.thunderdog.challegram.ui.MessagesController;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import me.vkryl.core.reference.ReferenceList;

/**
 * Saved Messages by chat (official Telegram): TDLib groups Saved Messages into topics, one per chat the messages were
 * saved from. Telegram X ignores {@code updateSavedMessagesTopic}; XGram keeps them here.
 */
public final class XgramSavedTopics {
  private XgramSavedTopics () { }

  public interface Listener {
    void onSavedTopicsChanged (Tdlib tdlib);
  }

  // Keyed by the logged in user: account slots are reused after logging out.
  private static final Map<Long, Map<Long, TdApi.SavedMessagesTopic>> topics = new ConcurrentHashMap<>();
  private static final ReferenceList<Listener> listeners = new ReferenceList<>(true);

  public static void addListener (Listener listener) {
    listeners.add(listener);
  }

  public static void removeListener (Listener listener) {
    listeners.remove(listener);
  }

  /** The page with all of them: From chats (Saved by chat without XDrive), in the design that is on. */
  public static ViewController<?> page (Context context, Tdlib tdlib) {
    return XgramExpressive.isEnabled() ? XgramComposeController.create(context, tdlib, XgramPage.SAVED_CHATS) : new XgramSavedTopicsController(context, tdlib);
  }

  /** What was saved from one chat, as a chat. Null: Saved Messages isn't loaded yet. */
  @Nullable
  public static ViewController<?> topicPage (Context context, Tdlib tdlib, long savedMessagesTopicId) {
    TdApi.Chat selfChat = tdlib.chat(tdlib.selfChatId());
    if (selfChat == null) {
      return null;
    }
    MessagesController c = new MessagesController(context, tdlib);
    c.setArguments(new MessagesController.Arguments(null, selfChat, new TdApi.MessageTopicSavedMessages(savedMessagesTopicId)));
    return c;
  }

  /** TDLib thread, {@code updateSavedMessagesTopic}. Topics with order 0 are not in the list. */
  public static void onUpdate (Tdlib tdlib, TdApi.SavedMessagesTopic topic) {
    long myUserId = tdlib.myUserId();
    if (myUserId == 0) {
      return;
    }
    Map<Long, TdApi.SavedMessagesTopic> map = topics.get(myUserId);
    if (map == null) {
      map = new ConcurrentHashMap<>();
      Map<Long, TdApi.SavedMessagesTopic> existing = topics.putIfAbsent(myUserId, map);
      if (existing != null) {
        map = existing;
      }
    }
    if (topic.order == 0) {
      map.remove(topic.id);
    } else {
      map.put(topic.id, topic);
    }
    tdlib.ui().post(() -> {
      for (Listener listener : listeners) {
        listener.onSavedTopicsChanged(tdlib);
      }
    });
  }

  /** Topics of an account, in Telegram's order. */
  public static List<TdApi.SavedMessagesTopic> list (Tdlib tdlib) {
    Map<Long, TdApi.SavedMessagesTopic> map = topics.get(tdlib.myUserId());
    List<TdApi.SavedMessagesTopic> result = map != null ? new ArrayList<>(map.values()) : new ArrayList<>();
    Collections.sort(result, (a, b) -> a.order != b.order ? Long.compare(b.order, a.order) : Long.compare(b.id, a.id));
    return result;
  }

  /** The pinned topics, in the user's order. */
  public static List<TdApi.SavedMessagesTopic> pinned (Tdlib tdlib) {
    List<TdApi.SavedMessagesTopic> result = list(tdlib);
    result.removeIf(topic -> !topic.isPinned);
    return result;
  }

  /** Pins or unpins a topic. Telegram has a limit (higher with Premium), which {@code onLimit} gets on the UI thread. */
  public static void setPinned (Tdlib tdlib, long savedMessagesTopicId, boolean isPinned, me.vkryl.core.lambda.RunnableInt onLimit) {
    if (!isPinned) {
      tdlib.send(new TdApi.ToggleSavedMessagesTopicIsPinned(savedMessagesTopicId, false), tdlib.typedOkHandler());
      return;
    }
    tdlib.send(new TdApi.GetOption("pinned_saved_messages_topic_count_max"), (value, error) -> {
      final long max = value instanceof TdApi.OptionValueInteger ? ((TdApi.OptionValueInteger) value).value : 0;
      if (max > 0 && pinned(tdlib).size() >= max) {
        tdlib.ui().post(() -> onLimit.runWithInt((int) max));
      } else {
        tdlib.send(new TdApi.ToggleSavedMessagesTopicIsPinned(savedMessagesTopicId, true), tdlib.typedOkHandler());
      }
    });
  }

  /** Moves a pinned topic one place up or down. */
  public static void movePinned (Tdlib tdlib, long savedMessagesTopicId, boolean up) {
    List<TdApi.SavedMessagesTopic> pinned = pinned(tdlib);
    long[] ids = new long[pinned.size()];
    int index = -1;
    for (int i = 0; i < ids.length; i++) {
      ids[i] = pinned.get(i).id;
      if (ids[i] == savedMessagesTopicId) {
        index = i;
      }
    }
    int target = up ? index - 1 : index + 1;
    if (index == -1 || target < 0 || target >= ids.length) {
      return;
    }
    ids[index] = ids[target];
    ids[target] = savedMessagesTopicId;
    tdlib.send(new TdApi.SetPinnedSavedMessagesTopics(ids), tdlib.typedOkHandler());
  }

  @Nullable
  public static TdApi.SavedMessagesTopic find (Tdlib tdlib, long savedMessagesTopicId) {
    Map<Long, TdApi.SavedMessagesTopic> map = topics.get(tdlib.myUserId());
    return map != null ? map.get(savedMessagesTopicId) : null;
  }

  /** Loads every topic; they arrive as updates. {@code after} runs on the UI thread once TDLib has sent them all. */
  public static void loadAll (Tdlib tdlib, @Nullable Runnable after) {
    loadAll(tdlib, after, 5);
  }

  private static void loadAll (Tdlib tdlib, @Nullable Runnable after, int triesLeft) {
    tdlib.send(new TdApi.LoadSavedMessagesTopics(100), (ok, error) -> {
      if (error == null) {
        loadAll(tdlib, after, triesLeft);
      } else if (error.code != 404 && triesLeft > 0) {
        // Not the end of them, just no answer: "Nothing saved yet" would be wrong
        tdlib.ui().postDelayed(() -> loadAll(tdlib, after, triesLeft - 1), 3000);
      } else if (after != null) {
        // 404: everything is loaded.
        tdlib.ui().post(after);
      }
    });
  }

  /** What deleting everything saved from a chat asks: it is for good and on every device, and XDrive's files are named. */
  public static String deleteQuestion (Tdlib tdlib, TdApi.SavedMessagesTopic topic) {
    String text = Lang.getString(R.string.XgramSavedDeleteConfirm, title(tdlib, topic));
    return com.fahadali.xgram.XgramSettings.instance().xdrive() ? text + "\n\n" + Lang.getString(R.string.XgramSavedDeleteDrive) : text;
  }

  public static void delete (Tdlib tdlib, long savedMessagesTopicId) {
    tdlib.send(new TdApi.DeleteSavedMessagesTopicHistory(savedMessagesTopicId), tdlib.typedOkHandler());
  }

  /** A row's name, second line and picture: the chat's own, or a sign for your notes and for people who hide who they are. */
  public static DoubleTextWrapper wrapper (Tdlib tdlib, TdApi.SavedMessagesTopic topic, String subtitle) {
    if (topic.type.getConstructor() == TdApi.SavedMessagesTopicTypeSavedFromChat.CONSTRUCTOR) {
      TdApi.Chat chat = tdlib.chat(((TdApi.SavedMessagesTopicTypeSavedFromChat) topic.type).chatId);
      if (chat != null) {
        DoubleTextWrapper wrapper = new DoubleTextWrapper(tdlib, chat, false, false);
        wrapper.setForcedSubtitle(subtitle);
        return wrapper;
      }
    }
    return new DoubleTextWrapper(tdlib, title(tdlib, topic), subtitle, placeholder(tdlib, topic));
  }

  /** The sign of your notes, and of people who hide who they are. */
  public static AvatarPlaceholder.Metadata placeholder (Tdlib tdlib, TdApi.SavedMessagesTopic topic) {
    boolean isMine = topic.type.getConstructor() == TdApi.SavedMessagesTopicTypeMyNotes.CONSTRUCTOR;
    return new AvatarPlaceholder.Metadata(tdlib.accentColor(isMine ? TdlibAccentColor.InternalId.SAVED_MESSAGES : TdlibAccentColor.InternalId.INACTIVE), isMine ? R.drawable.baseline_edit_24 : R.drawable.baseline_person_24);
  }

  public static String title (Tdlib tdlib, @Nullable TdApi.SavedMessagesTopic topic) {
    if (topic == null) {
      return Lang.getString(R.string.SavedMessages);
    }
    switch (topic.type.getConstructor()) {
      case TdApi.SavedMessagesTopicTypeMyNotes.CONSTRUCTOR:
        return Lang.getString(R.string.XgramMyNotes);
      case TdApi.SavedMessagesTopicTypeAuthorHidden.CONSTRUCTOR:
        return Lang.getString(R.string.XgramAuthorHidden);
      case TdApi.SavedMessagesTopicTypeSavedFromChat.CONSTRUCTOR:
      default: {
        long chatId = ((TdApi.SavedMessagesTopicTypeSavedFromChat) topic.type).chatId;
        String title = tdlib.chatTitle(chatId);
        return title != null ? title : "";
      }
    }
  }
}
