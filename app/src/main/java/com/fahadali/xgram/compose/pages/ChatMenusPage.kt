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
package com.fahadali.xgram.compose.pages

import androidx.compose.runtime.Composable
import com.fahadali.xgram.XgramComposeBridge
import com.fahadali.xgram.XgramReorder
import com.fahadali.xgram.XgramSettings
import com.fahadali.xgram.compose.LocalXgramHost
import com.fahadali.xgram.compose.XgramPage
import com.fahadali.xgram.compose.ui.SettingsPage
import com.fahadali.xgram.compose.ui.s
import com.fahadali.xgram.compose.ui.str
import org.thunderdog.challegram.R

/**
 * Chats and messages > Chat menus: what the menus of a message, a chat and a profile show, the call button next to a chat's
 * menu, and Telegram's AI tools in them, under a chat with its menu open.
 */
@Composable
fun ChatMenusPage() {
  val host = LocalXgramHost.current
  SettingsPage(title = str(R.string.XgramChatMenus), pinnedHeight = CHAT_MENUS_PREVIEW, pinned = { ChatMenusPreview() }) {
    val settings = XgramSettings.instance()
    // Worked out once per build of the page, not while rows are drawn.
    val hidden = XgramComposeBridge.messageMenuHiddenCount()

    // No header over this group: the rows say what they are.
    group {
      value(
        R.id.btn_xgramMessageMenu, s(R.string.XgramMessageMenu),
        if (hidden > 0) {
          s(R.string.XgramHiddenCount, hidden)
        } else {
          s(if (XgramReorder.hasOrder(XgramReorder.MESSAGE_MENU)) R.string.XgramOrderCustom else R.string.XgramOrderDefault)
        }
      ) {
        host.openPage(XgramPage.MESSAGE_MENU)
      }
      // The chat's ⋮ menu, trimmed the same way
      val chatMenuHidden = com.fahadali.xgram.chats.XgramChatMenu.hiddenCount()
      value(
        R.id.btn_xgramChatMenu, s(R.string.XgramChatMenu),
        if (chatMenuHidden > 0) {
          s(R.string.XgramHiddenCount, chatMenuHidden)
        } else {
          s(if (XgramReorder.hasOrder(XgramReorder.CHAT_MENU)) R.string.XgramOrderCustom else R.string.XgramOrderDefault)
        }
      ) {
        host.openPage(XgramPage.CHAT_MENU)
      }
      val profileMenuHidden = com.fahadali.xgram.chats.XgramListMenu.PROFILE.hiddenCount()
      value(
        R.id.btn_xgramProfileMenu, s(com.fahadali.xgram.chats.XgramListMenu.PROFILE.title),
        if (profileMenuHidden > 0) {
          s(R.string.XgramHiddenCount, profileMenuHidden)
        } else {
          s(if (com.fahadali.xgram.chats.XgramListMenu.PROFILE.hasOrder()) R.string.XgramOrderCustom else R.string.XgramOrderDefault)
        }
      ) {
        host.openPage(XgramPage.PROFILE_MENU)
      }
      val selectionMenuHidden = com.fahadali.xgram.chats.XgramListMenu.SELECTION.hiddenCount()
      value(
        R.id.btn_xgramSelectionMenu, s(com.fahadali.xgram.chats.XgramListMenu.SELECTION.title),
        if (selectionMenuHidden > 0) {
          s(R.string.XgramHiddenCount, selectionMenuHidden)
        } else {
          s(if (com.fahadali.xgram.chats.XgramListMenu.SELECTION.hasOrder()) R.string.XgramOrderCustom else R.string.XgramOrderDefault)
        }
      ) {
        host.openPage(XgramPage.SELECTION_MENU)
      }
      // Next to ⋮, in private chats
      switch(R.id.btn_xgramChatCallButtons, s(R.string.XgramChatCallButtons), s(R.string.XgramChatCallButtonsSub), checked = settings.chatCallButtons()) {
        settings.setChatCallButtons(it)
      }
    }

    header(R.string.XgramHeaderTelegramAi)
    group {
      switch(R.id.btn_xgramAiTools, s(R.string.XgramAiTools), s(R.string.XgramAiToolsSub), checked = settings.aiTools()) {
        settings.setAiTools(it)
      }
    }
    description(R.string.XgramAiToolsInfo)
  }
}
