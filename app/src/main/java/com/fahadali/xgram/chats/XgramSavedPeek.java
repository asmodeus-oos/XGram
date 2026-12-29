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

import android.graphics.RectF;
import android.view.View;

import androidx.annotation.Nullable;

import com.fahadali.xgram.appearance.XgramM3Preview;

import org.drinkless.tdlib.TdApi;
import org.thunderdog.challegram.BaseActivity;
import org.thunderdog.challegram.R;
import org.thunderdog.challegram.config.Config;
import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.navigation.ViewController;
import org.thunderdog.challegram.telegram.Tdlib;
import org.thunderdog.challegram.tool.UI;
import org.thunderdog.challegram.tool.Views;
import org.thunderdog.challegram.ui.MessagesController;
import org.thunderdog.challegram.unsorted.Settings;
import org.thunderdog.challegram.widget.BaseView;
import org.thunderdog.challegram.widget.ForceTouchView;

import java.util.ArrayList;
import java.util.List;

import me.vkryl.core.lambda.RunnableInt;

/**
 * From chats, both designs: a long press on a chat opens what you saved from it as a card over the page, with the menu's
 * actions under it. It is the chat list's own preview, and follows its settings (Chat previews, Long press on a chat): without
 * previews, or with quick actions, the pages keep their menu.
 */
public final class XgramSavedPeek {
  private XgramSavedPeek () { }

  public static boolean isOn () {
    return Config.FORCE_TOUCH_ENABLED && Settings.instance().needPreviewChatOnHold() && XgramChatLongPress.mode() != XgramChatLongPress.MODE_QUICK;
  }

  /** The one whose messages are being read; it opens as soon as they are there. */
  @Nullable private static ViewController<?> pending;

  /** What the menu of a chat offers. {@code canMove}: all pinned ones are in sight, so one place up or down means something. */
  public static ArrayList<BaseView.ActionItem> actions (Tdlib tdlib, TdApi.SavedMessagesTopic topic, boolean canMove) {
    final ArrayList<BaseView.ActionItem> items = new ArrayList<>(5);
    items.add(new BaseView.ActionItem(R.id.btn_xgramSavedPin, topic.isPinned ? R.drawable.deproko_baseline_pin_undo_24 : R.drawable.deproko_baseline_pin_24, Lang.getString(topic.isPinned ? R.string.Unpin : R.string.Pin)));
    if (topic.isPinned && canMove) {
      final List<TdApi.SavedMessagesTopic> pinned = XgramSavedTopics.pinned(tdlib);
      if (pinned.size() > 1 && pinned.get(0).id != topic.id) {
        items.add(new BaseView.ActionItem(R.id.btn_xgramSavedUp, R.drawable.baseline_arrow_upward_24, Lang.getString(R.string.XgramComposeMoveUp)));
      }
      if (pinned.size() > 1 && pinned.get(pinned.size() - 1).id != topic.id) {
        items.add(new BaseView.ActionItem(R.id.btn_xgramSavedDown, R.drawable.baseline_arrow_downward_24, Lang.getString(R.string.XgramComposeMoveDown)));
      }
    }
    items.add(new BaseView.ActionItem(R.id.btn_xgramExportChat, R.drawable.baseline_file_download_24, Lang.getString(R.string.XgramExportChat)));
    items.add(new BaseView.ActionItem(R.id.btn_xgramSavedDelete, R.drawable.baseline_delete_24, Lang.getString(R.string.XgramInboxDelete)));
    return items;
  }

  /**
   * Opens it over {@code page}, out of {@code source}, or out of {@code row} with corners of {@code corner} where that is no
   * view of its own. {@code subtitle}: under the chat's name. {@code onOpened}: it is there, or won't come after all.
   * {@code onAction} gets the id of the button that was picked. False: it can't open, the page shows its menu.
   */
  public static boolean open (ViewController<?> page, View source, @Nullable ForceTouchView.ForceTouchContext.XgramRow row, float corner, TdApi.SavedMessagesTopic topic, @Nullable String subtitle, boolean canMove, Runnable onOpened, RunnableInt onAction) {
    if (!isOn()) {
      return false;
    }
    if (pending != null) {
      onOpened.run();
      return true; // one at a time
    }
    final Tdlib tdlib = page.tdlib();
    final ViewController<?> c = XgramSavedTopics.topicPage(page.context(), tdlib, topic.id);
    if (!(c instanceof MessagesController)) {
      return false;
    }
    pending = c;
    c.setInForceTouchMode(true);
    page.context().hideSoftwareKeyboard();
    // Runs when the messages are there, or after a moment without them: whichever comes first
    c.scheduleAnimation(() -> {
      if (pending != c) {
        return;
      }
      pending = null;
      if (page.isDestroyed() || !source.isAttachedToWindow() || !show(page, source, row, corner, (MessagesController) c, topic, subtitle, canMove, onAction)) {
        c.destroy();
        onOpened.run();
      } else {
        UI.post(onOpened, XgramM3Preview.HOLD_RELEASE_MS); // the card is over the row by then
      }
    }, 600L);
    c.getValue();
    return true;
  }

  private static boolean show (ViewController<?> page, View source, @Nullable ForceTouchView.ForceTouchContext.XgramRow row, float corner, MessagesController c, TdApi.SavedMessagesTopic topic, @Nullable String subtitle, boolean canMove, RunnableInt onAction) {
    final Tdlib tdlib = page.tdlib();
    final BaseActivity activity = page.context();
    final ForceTouchView.ForceTouchContext context = new ForceTouchView.ForceTouchContext(tdlib, source, c.getValue(), c);
    context.setStateListener(c);
    c.onPrepareForceTouchContext(context);
    final RectF at = new RectF();
    if (row == null || !row.read(at)) {
      final int[] location = Views.getLocationOnScreen(source);
      at.set(location[0], location[1], location[0] + source.getWidth(), location[1] + source.getHeight());
    }
    context.setAnimationSourcePoint(Math.round(at.centerX()), Math.round(at.centerY()));
    if (row != null) {
      context.xgramSetRow(row, corner);
    }
    // Whose messages they are, not Saved Messages
    final String title = XgramSavedTopics.title(tdlib, topic);
    if (topic.type.getConstructor() == TdApi.SavedMessagesTopicTypeSavedFromChat.CONSTRUCTOR) {
      context.xgramSetHeader(title, subtitle, new TdApi.MessageSenderChat(((TdApi.SavedMessagesTopicTypeSavedFromChat) topic.type).chatId), null);
    } else {
      context.xgramSetHeader(title, subtitle, null, XgramSavedTopics.placeholder(tdlib, topic));
    }
    context.setMaximizeListener((target, animateToWhenReady, arg) -> MessagesController.maximizeFrom(tdlib, activity, target, animateToWhenReady, (MessagesController) arg, null));
    context.setButtons(new ForceTouchView.ActionListener() {
      @Override
      public void onForceTouchAction (ForceTouchView.ForceTouchContext context, int actionId, Object arg) {
        if (!page.isDestroyed()) {
          onAction.runWithInt(actionId);
        }
      }
    }, c, actions(tdlib, topic, canMove));
    if (!activity.openForceTouch(context)) {
      return false;
    }
    activity.xgramHoldForceTouch();
    return true;
  }
}
