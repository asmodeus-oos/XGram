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
import com.fahadali.xgram.XgramSettingDeps
import com.fahadali.xgram.XgramSettings
import com.fahadali.xgram.XgramSettingsLinks
import com.fahadali.xgram.appearance.XgramR5Lists
import com.fahadali.xgram.chats.XgramForwardOptions
import com.fahadali.xgram.compose.ChoiceSpec
import com.fahadali.xgram.compose.LocalXgramHost
import com.fahadali.xgram.compose.XgramPage
import com.fahadali.xgram.compose.ui.SettingsPage
import com.fahadali.xgram.compose.ui.s
import com.fahadali.xgram.compose.ui.str
import org.thunderdog.challegram.R
import org.thunderdog.challegram.unsorted.Settings

/**
 * Chats and messages: what happens inside a chat. Its own pages first (Gestures; Message box and sending; Telegram X's Media, links
 * and camera; its Stickers and emoji; Voice to text; XDrive), then the menus, forwarding and deleting, groups and
 * channels, profiles and Telegram's AI tools. The same rows as the classic page.
 */
@Composable
fun MessagesPage() {
  val host = LocalXgramHost.current
  SettingsPage(title = str(R.string.XgramMessages), pinnedHeight = MESSAGES_PREVIEW, pinned = { MessagesPreview() }) {
    val settings = XgramSettings.instance()
    // Worked out once per build of the page, not while rows are drawn.
    val hidden = XgramComposeBridge.messageMenuHiddenCount()

    group {
      link(R.id.btn_xgramGestures, s(R.string.XgramHeaderGestures), s(R.string.XgramGesturesSub), icon = R.drawable.baseline_gesture_24) {
        host.openPage(XgramPage.GESTURES)
      }
      link(R.id.btn_xgramMessageBox, s(R.string.XgramMessageBoxPage), s(R.string.XgramMessageBoxPageSub), icon = R.drawable.deproko_baseline_send_24) {
        host.openPage(XgramPage.MESSAGE_BOX)
      }
      link(R.id.btn_xgramLinkChatOptions, s(R.string.XgramChatOptions), s(R.string.XgramChatOptionsSub), icon = R.drawable.baseline_image_24) {
        XgramSettingsLinks.open(host.controller, R.id.btn_xgramLinkChatOptions)
      }
      link(
        R.id.btn_xgramLinkStickers, XgramR5Lists.label(R.string.StickersAndEmoji), s(R.string.XgramStickersEmojiSub),
        icon = R.drawable.deproko_baseline_stickers_filled_24
      ) {
        XgramSettingsLinks.open(host.controller, R.id.btn_xgramLinkStickers)
      }
      // Voice to text: which engine turns voice messages into text (Telegram, the phone, Gemini with your key)
      value(R.id.btn_xgramSpeech, s(R.string.XgramSpeechTitle), speechEngineName(settings.speechEngine()), icon = R.drawable.baseline_mic_24) {
        host.openPage(XgramPage.VOICE_TO_TEXT)
      }
      link(R.id.btn_xgramXDrivePage, s(R.string.XgramXDrive), s(R.string.XgramXDrivePageSub), icon = R.drawable.baseline_cloud_24) {
        host.openPage(XgramPage.XDRIVE_SETTINGS)
      }
    }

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
      // Next to ⋮, in private chats
      switch(R.id.btn_xgramChatCallButtons, s(R.string.XgramChatCallButtons), s(R.string.XgramChatCallButtonsSub), checked = settings.chatCallButtons()) {
        settings.setChatCallButtons(it)
      }
    }

    header(R.string.XgramHeaderForwardDelete)
    group {
      // Sender in forwards: whether the forward sheet starts with Show sender or Hide sender, or as the last forward did
      val forwardSender = settings.forwardSender()
      value(R.id.btn_xgramForwardSender, s(R.string.XgramFwdSetting), XgramForwardOptions.defaultName(forwardSender)) {
        host.choose(
          ChoiceSpec(
            title = s(R.string.XgramFwdSetting),
            info = s(R.string.XgramFwdSettingInfo),
            options = XgramForwardOptions.DEFAULTS.map { XgramForwardOptions.defaultName(it) to it },
            selected = forwardSender
          ) { picked ->
            settings.setForwardSender(picked)
          }
        )
      }
      // What holding Send shows in the share sheet, in the user's order
      value(
        R.id.btn_xgramShareOptions, s(R.string.XgramShareOptions),
        s(if (XgramReorder.hasOrder(XgramReorder.SHARE_OPTIONS)) R.string.XgramOrderCustom else R.string.XgramOrderDefault)
      ) {
        host.openPage(XgramPage.SHARE_OPTIONS)
      }
      switch(
        R.id.btn_xgramDeleteForEveryone, s(R.string.XgramDeleteForEveryone), s(R.string.XgramCheckedByDefault),
        checked = settings.deleteForEveryoneByDefault()
      ) {
        settings.setDeleteForEveryoneByDefault(it)
      }
    }

    header(R.string.XgramHeaderGroupsChannels)
    group {
      switch(
        R.id.btn_xgramR7ChannelReactions, s(R.string.XgramR7ChReactTitle), s(R.string.XgramR7ChReactSub),
        checked = settings.channelReactions()
      ) {
        // Open chats follow at once: MessagesController listens for the key.
        settings.setChannelReactions(it)
      }
    }
    description(R.string.XgramR7ChReactInfo)

    group {
      switch(R.id.btn_xgramChannelForwardButton, s(R.string.XgramChannelForwardButton), s(R.string.XgramChannelForwardButtonSub), checked = settings.channelForwardButton()) {
        settings.setChannelForwardButton(it)
      }
      switch(R.id.btn_xgramPullToNext, s(R.string.XgramPullToNext), s(R.string.XgramPullToNextSub), checked = settings.pullToNext()) {
        settings.setPullToNext(it)
      }
      // Join requests: the add button asks first, until "Approve, and don't ask again" is picked once
      switch(R.id.btn_xgramApproveAlways, s(R.string.XgramJoinRequestConfirm), s(R.string.XgramJoinRequestConfirmInfo), checked = !settings.joinRequestApproveDirectly()) {
        settings.setJoinRequestApproveDirectly(!it)
      }
    }

    header(R.string.XgramHeaderProfiles)
    group {
      switch(R.id.btn_xgramShowPeerIds, s(R.string.XgramShowPeerIds), s(R.string.XgramShowPeerIdsSub), checked = settings.showPeerIds()) {
        settings.setShowPeerIds(it)
      }
      switch(R.id.btn_xgramProfileLocalTime, s(R.string.XgramProfileLocalTime), s(R.string.XgramProfileLocalTimeSub), checked = settings.profileLocalTime()) {
        settings.setProfileLocalTime(it)
      }
      // The shared media tab a profile opens on; a profile without it opens its first tab
      val profileTab = settings.profileTab()
      value(R.id.btn_xgramProfileTab, s(R.string.XgramProfileTab), s(XgramSettingDeps.profileTabName(profileTab))) {
        val choices = XgramSettingDeps.PROFILE_TAB_CHOICES.toList()
        host.choose(
          ChoiceSpec(
            title = s(R.string.XgramProfileTab),
            info = s(R.string.XgramProfileTabInfo),
            options = choices.map { s(XgramSettingDeps.profileTabName(it)) to it },
            selected = profileTab
          ) { settings.setProfileTab(it) }
        )
      }
      // Telegram X's: photos and videos as two shared media tabs (it was on Media, links and camera)
      switch(R.id.btn_separateMedia, XgramR5Lists.label(R.string.SeparateMediaTab), checked = Settings.instance().needSeparateMediaTab()) {
        Settings.instance().setNeedSeparateMediaTab(it)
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
