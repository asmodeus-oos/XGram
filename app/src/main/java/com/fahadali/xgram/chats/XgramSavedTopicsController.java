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
import android.view.View;
import android.widget.Toast;

import com.fahadali.xgram.history.XgramMedia;

import org.drinkless.tdlib.TdApi;
import org.thunderdog.challegram.R;
import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.navigation.ViewController;
import org.thunderdog.challegram.telegram.Tdlib;
import org.thunderdog.challegram.tool.UI;
import org.thunderdog.challegram.ui.ListItem;
import org.thunderdog.challegram.ui.RecyclerViewController;
import org.thunderdog.challegram.ui.SettingsAdapter;
import org.thunderdog.challegram.util.StringList;
import org.thunderdog.challegram.v.CustomRecyclerView;

import java.util.ArrayList;
import java.util.List;

import me.vkryl.core.collection.IntList;

/**
 * Saved by chat (From chats with XDrive) in the classic design: Saved Messages grouped by the chat they were saved from, as in
 * official Telegram. Expressive has its own page (compose/pages/SavedChatsPage.kt), {@link XgramSavedTopics#page} opens the right one.
 * Pinned ones come first, in a group of their own. A long press pins, moves a pinned one up or down, exports that topic
 * (chat export, Only this topic) and deletes what was saved from that chat.
 */
public final class XgramSavedTopicsController extends RecyclerViewController<Void> implements View.OnClickListener, View.OnLongClickListener, XgramSavedTopics.Listener {
  private SettingsAdapter adapter;
  private boolean loading = true;

  public XgramSavedTopicsController (Context context, Tdlib tdlib) {
    super(context, tdlib);
  }

  @Override
  public int getId () {
    return R.id.controller_xgramSavedTopics;
  }

  @Override
  public CharSequence getName () {
    return Lang.getString(R.string.XgramSavedByChat);
  }

  @Override
  protected void onCreateView (Context context, CustomRecyclerView recyclerView) {
    adapter = new SettingsAdapter(this);
    rebuild();
    recyclerView.setAdapter(adapter);
    XgramSavedTopics.addListener(this);
    XgramSavedTopics.loadAll(tdlib, () -> {
      if (!isDestroyed()) {
        loading = false;
        rebuild();
      }
    });
  }

  @Override
  public void onSavedTopicsChanged (Tdlib tdlib) {
    if (tdlib == this.tdlib && !isDestroyed() && !loading) {
      rebuild();
    }
  }

  private void rebuild () {
    List<TdApi.SavedMessagesTopic> topics = XgramSavedTopics.list(tdlib);
    List<ListItem> items = new ArrayList<>();
    items.add(new ListItem(ListItem.TYPE_EMPTY_OFFSET_SMALL));
    if (topics.isEmpty()) {
      items.add(new ListItem(ListItem.TYPE_DESCRIPTION, 0, 0, loading ? R.string.LoadingInformation : R.string.XgramSavedByChatEmpty));
    } else {
      final boolean anyPinned = topics.get(0).isPinned; // pinned ones come first
      if (anyPinned) {
        items.add(new ListItem(ListItem.TYPE_HEADER, 0, 0, R.string.XgramSavedPinned));
      }
      items.add(new ListItem(ListItem.TYPE_SHADOW_TOP));
      boolean inPinned = anyPinned;
      for (TdApi.SavedMessagesTopic topic : topics) {
        if (inPinned && !topic.isPinned) {
          inPinned = false;
          items.add(new ListItem(ListItem.TYPE_SHADOW_BOTTOM));
          items.add(new ListItem(ListItem.TYPE_HEADER, 0, 0, R.string.XgramSavedOther));
          items.add(new ListItem(ListItem.TYPE_SHADOW_TOP));
        }
        items.add(new ListItem(ListItem.TYPE_CHAT_SMALL, R.id.btn_xgramSavedTopic).setData(XgramSavedTopics.wrapper(tdlib, topic, preview(topic.lastMessage))).setLongId(topic.id));
      }
      items.add(new ListItem(ListItem.TYPE_SHADOW_BOTTOM));
    }
    adapter.setItems(items, false);
  }

  private static String preview (TdApi.Message message) {
    if (message == null) {
      return "";
    }
    TdApi.FormattedText text = XgramMedia.formattedTextOf(message.content);
    return text != null && !text.text.isEmpty() ? text.text.replace('\n', ' ') : Lang.getString(R.string.XgramBookmarkMedia);
  }

  @Override
  public void onClick (View v) {
    Object tag = v.getTag();
    if (!(tag instanceof ListItem) || ((ListItem) tag).getId() != R.id.btn_xgramSavedTopic) {
      return;
    }
    long savedMessagesTopicId = ((ListItem) tag).getLongId();
    ViewController<?> c = XgramSavedTopics.topicPage(context, tdlib, savedMessagesTopicId);
    if (c != null) {
      navigateTo(c);
    }
  }

  /** The topic's own view has no ⋮ (a search preview), so everything about a topic is here. */
  @Override
  public boolean onLongClick (View v) {
    Object tag = v.getTag();
    if (!(tag instanceof ListItem) || ((ListItem) tag).getId() != R.id.btn_xgramSavedTopic) {
      return false;
    }
    final long savedMessagesTopicId = ((ListItem) tag).getLongId();
    final long selfChatId = tdlib.selfChatId();
    final TdApi.SavedMessagesTopic topic = XgramSavedTopics.find(tdlib, savedMessagesTopicId);
    if (topic == null) {
      return false;
    }
    final boolean isPinned = topic.isPinned;
    final IntList ids = new IntList(5);
    final StringList titles = new StringList(5);
    final IntList colors = new IntList(5);
    final IntList icons = new IntList(5);
    add(ids, titles, colors, icons, R.id.btn_xgramSavedPin, isPinned ? R.string.Unpin : R.string.Pin, isPinned ? R.drawable.deproko_baseline_pin_undo_24 : R.drawable.deproko_baseline_pin_24, false);
    if (isPinned) {
      final List<TdApi.SavedMessagesTopic> pinned = XgramSavedTopics.pinned(tdlib);
      if (pinned.size() > 1 && pinned.get(0).id != savedMessagesTopicId) {
        add(ids, titles, colors, icons, R.id.btn_xgramSavedUp, R.string.XgramComposeMoveUp, R.drawable.baseline_arrow_upward_24, false);
      }
      if (pinned.size() > 1 && pinned.get(pinned.size() - 1).id != savedMessagesTopicId) {
        add(ids, titles, colors, icons, R.id.btn_xgramSavedDown, R.string.XgramComposeMoveDown, R.drawable.baseline_arrow_downward_24, false);
      }
    }
    add(ids, titles, colors, icons, R.id.btn_xgramExportChat, R.string.XgramExportChat, R.drawable.baseline_file_download_24, false);
    add(ids, titles, colors, icons, R.id.btn_xgramSavedDelete, R.string.XgramInboxDelete, R.drawable.baseline_delete_24, true);
    showOptions(XgramSavedTopics.title(tdlib, topic), ids.get(), titles.get(), colors.get(), icons.get(), (itemView, id) -> {
      if (id == R.id.btn_xgramSavedPin) {
        XgramSavedTopics.setPinned(tdlib, savedMessagesTopicId, !isPinned, max -> UI.showToast(Lang.getString(R.string.XgramSavedPinLimit, Integer.toString(max)), Toast.LENGTH_LONG));
      } else if (id == R.id.btn_xgramSavedUp || id == R.id.btn_xgramSavedDown) {
        XgramSavedTopics.movePinned(tdlib, savedMessagesTopicId, id == R.id.btn_xgramSavedUp);
      } else if (id == R.id.btn_xgramExportChat) {
        com.fahadali.xgram.export.XgramExport.prompt(this, selfChatId, new TdApi.MessageTopicSavedMessages(savedMessagesTopicId));
      } else if (id == R.id.btn_xgramSavedDelete) {
        confirmDelete(topic);
      }
      return true;
    });
    return true;
  }

  private static void add (IntList ids, StringList titles, IntList colors, IntList icons, int id, int titleRes, int icon, boolean isDestructive) {
    ids.append(id);
    titles.append(titleRes);
    colors.append(isDestructive ? OptionColor.RED : OptionColor.NORMAL);
    icons.append(icon);
  }

  /** Everything saved from one chat, for good and on every device: asked first, and XDrive's files are named. */
  private void confirmDelete (TdApi.SavedMessagesTopic topic) {
    showOptions(XgramSavedTopics.deleteQuestion(tdlib, topic), new int[] {R.id.btn_delete, R.id.btn_cancel},
      new String[] {Lang.getString(R.string.XgramInboxDelete), Lang.getString(R.string.Cancel)},
      new int[] {OptionColor.RED, OptionColor.NORMAL},
      new int[] {R.drawable.baseline_delete_24, R.drawable.baseline_cancel_24}, (itemView, id) -> {
        if (id == R.id.btn_delete) {
          XgramSavedTopics.delete(tdlib, topic.id);
        }
        return true;
      });
  }

  @Override
  public void destroy () {
    super.destroy();
    XgramSavedTopics.removeListener(this);
  }
}
