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

import androidx.annotation.Nullable;

import com.fahadali.xgram.XgramReorder;
import com.fahadali.xgram.activity.XgramActivityUndoBar;

import org.thunderdog.challegram.R;
import org.thunderdog.challegram.component.base.SettingView;
import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.telegram.Tdlib;
import org.thunderdog.challegram.tool.UI;
import org.thunderdog.challegram.ui.ListItem;
import org.thunderdog.challegram.ui.RecyclerViewController;
import org.thunderdog.challegram.ui.SettingsAdapter;
import org.thunderdog.challegram.util.OptionDelegate;
import org.thunderdog.challegram.v.CustomRecyclerView;

import java.util.ArrayList;
import java.util.List;

/**
 * Message box and sending → Favorite chats: the first chats of the share sheet, in the user's order. The same as Expressive
 * design's page (compose/pages/FavoriteChatsPage.kt).
 */
public final class XgramShareFavoritesController extends RecyclerViewController<Void> implements View.OnClickListener {
  private SettingsAdapter adapter;
  private XgramReorder.Ui reorder;
  private boolean isLoaded;
  private final XgramActivityUndoBar undoBar = new XgramActivityUndoBar(this);

  public XgramShareFavoritesController (Context context, Tdlib tdlib) {
    super(context, tdlib);
  }

  @Override
  public int getId () {
    return R.id.controller_xgramFavoriteChats;
  }

  @Override
  public CharSequence getName () {
    return Lang.getString(R.string.XgramFavoriteChats);
  }

  @Override
  protected void onCreateView (Context context, CustomRecyclerView recyclerView) {
    adapter = new SettingsAdapter(this) {
      @Override
      protected void setValuedSetting (ListItem item, SettingView view, boolean isUpdate) {
        if (item.getId() == R.id.btn_xgramFavoriteChat) {
          final String note = XgramShareFavorites.note(tdlib, Long.parseLong((String) item.getData()));
          if (note != null) {
            view.setData(note);
          }
        }
        if (reorder != null) {
          reorder.bind(item, view);
        }
      }
    };
    rebuild();
    recyclerView.setAdapter(adapter);
    reorder = new XgramReorder.Ui(recyclerView, adapter, keys -> XgramShareFavorites.setOrder(tdlib, keys), item -> item.getId() == R.id.btn_xgramFavoriteChat ? (String) item.getData() : null);
    reorder.setRemover(key -> remove(Long.parseLong(key)));
    XgramShareFavorites.load(tdlib, () -> runOnUiThreadOptional(() -> {
      isLoaded = true;
      rebuild();
    }));
  }

  /** Swiped away: gone at once, with Undo. */
  private void remove (long chatId) {
    final Runnable undo = XgramShareFavorites.remove(tdlib, chatId);
    final int index = adapter.indexOfView(item -> item.getId() == R.id.btn_xgramFavoriteChat && Long.toString(chatId).equals(item.getData()));
    if (index != -1 && !XgramShareFavorites.shown(tdlib).isEmpty()) {
      adapter.removeItem(index);
    } else {
      rebuild(); // the last one takes the list's header along
    }
    final String text = Lang.getString(R.string.XgramFavoriteChatsRemoved);
    if (!undoBar.show(text, Lang.getString(R.string.XgramR5SheetsUndo), () -> {
      undo.run();
      if (!isDestroyed()) {
        rebuild();
      }
    }, extraBottomInset, 0)) {
      UI.showToast(text, Toast.LENGTH_SHORT);
    }
  }

  @Override
  public void destroy () {
    undoBar.destroy();
    super.destroy();
  }

  private void rebuild () {
    adapter.setItems(buildItems(tdlib, isLoaded), false);
  }

  /** Rows of this page without the chats: the settings search indexes these. */
  public static List<ListItem> buildItems () {
    return buildItems(null, false);
  }

  private static List<ListItem> buildItems (@Nullable Tdlib tdlib, boolean isLoaded) {
    final List<ListItem> items = new ArrayList<>();
    items.add(new ListItem(ListItem.TYPE_EMPTY_OFFSET_SMALL));
    items.add(new ListItem(ListItem.TYPE_SHADOW_TOP));
    items.add(new ListItem(ListItem.TYPE_SETTING, R.id.btn_xgramFavoriteChatAdd, R.drawable.baseline_add_24, R.string.XgramFavoriteChatsAdd));
    items.add(new ListItem(ListItem.TYPE_SHADOW_BOTTOM));
    final List<Long> ids = tdlib != null ? XgramShareFavorites.shown(tdlib) : new ArrayList<>();
    if (!ids.isEmpty()) {
      items.add(new ListItem(ListItem.TYPE_HEADER, 0, 0, R.string.XgramFavoriteChatsList));
      items.add(new ListItem(ListItem.TYPE_SHADOW_TOP));
      for (long id : ids) {
        final boolean hasNote = XgramShareFavorites.note(tdlib, id) != null;
        items.add(new ListItem(hasNote ? ListItem.TYPE_VALUED_SETTING_COMPACT : ListItem.TYPE_SETTING, R.id.btn_xgramFavoriteChat, XgramShareFavorites.icon(tdlib, id), XgramShareFavorites.title(tdlib, id, isLoaded), false).setData(Long.toString(id)));
      }
      items.add(new ListItem(ListItem.TYPE_SHADOW_BOTTOM));
    }
    items.add(new ListItem(ListItem.TYPE_DESCRIPTION, 0, 0, R.string.XgramFavoriteChatsInfo));
    return items;
  }

  @Override
  public void onClick (View v) {
    final int id = v.getId();
    if (id == R.id.btn_xgramFavoriteChatAdd) {
      XgramShareFavorites.pick(this, this::rebuild);
    } else if (id == R.id.btn_xgramFavoriteChat) {
      final long chatId = Long.parseLong((String) ((ListItem) v.getTag()).getData());
      final OptionDelegate onOption = (itemView, optionId) -> {
        if (optionId == R.id.btn_delete) {
          XgramShareFavorites.setFavorite(tdlib, chatId, false);
          rebuild();
        }
        return true;
      };
      showOptions(Lang.getString(R.string.XgramFavoriteChatsRemove, XgramShareFavorites.title(tdlib, chatId, isLoaded)), new int[] {R.id.btn_delete, R.id.btn_cancel},
        new String[] {Lang.getString(R.string.Remove), Lang.getString(R.string.Cancel)},
        new int[] {OptionColor.RED, OptionColor.NORMAL},
        new int[] {R.drawable.baseline_delete_24, R.drawable.baseline_cancel_24}, onOption);
    }
  }
}
