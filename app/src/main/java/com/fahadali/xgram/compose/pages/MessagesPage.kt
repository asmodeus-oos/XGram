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
import com.fahadali.xgram.XgramSettings
import com.fahadali.xgram.XgramSettingsLinks
import com.fahadali.xgram.appearance.XgramR5Lists
import com.fahadali.xgram.compose.LocalXgramHost
import com.fahadali.xgram.compose.XgramPage
import com.fahadali.xgram.compose.ui.SettingsPage
import com.fahadali.xgram.compose.ui.s
import com.fahadali.xgram.compose.ui.str
import org.thunderdog.challegram.R

/**
 * Chats and messages: what happens inside a chat, only as pages, on one screen: Gestures; Message box and sending; Chat
 * menus; Groups, channels and profiles; Telegram X's Media, links and camera and its Stickers and emoji; Voice to text;
 * XDrive. The same rows as the classic page.
 */
@Composable
fun MessagesPage() {
  val host = LocalXgramHost.current
  SettingsPage(title = str(R.string.XgramMessages)) {
    val settings = XgramSettings.instance()

    group {
      link(R.id.btn_xgramGestures, s(R.string.XgramHeaderGestures), s(R.string.XgramGesturesSub), icon = R.drawable.baseline_gesture_24) {
        host.openPage(XgramPage.GESTURES)
      }
      link(R.id.btn_xgramMessageBox, s(R.string.XgramMessageBoxPage), s(R.string.XgramMessageBoxPageSub), icon = R.drawable.deproko_baseline_send_24) {
        host.openPage(XgramPage.MESSAGE_BOX)
      }
      link(R.id.btn_xgramChatMenus, s(R.string.XgramChatMenus), s(R.string.XgramChatMenusSub), icon = R.drawable.baseline_more_horiz_24) {
        host.openPage(XgramPage.CHAT_MENUS)
      }
      link(R.id.btn_xgramGroupsProfiles, s(R.string.XgramGroupsProfiles), s(R.string.XgramGroupsProfilesSub), icon = R.drawable.baseline_group_24) {
        host.openPage(XgramPage.GROUPS_PROFILES)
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
  }
}
