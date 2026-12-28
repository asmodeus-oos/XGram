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

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fahadali.xgram.XgramReorder
import com.fahadali.xgram.XgramSettingDeps
import com.fahadali.xgram.XgramSettings
import com.fahadali.xgram.chats.XgramMessageMenu
import com.fahadali.xgram.compose.ui.PersonAvatar
import com.fahadali.xgram.compose.ui.PictureText
import com.fahadali.xgram.compose.ui.bubbleShape
import com.fahadali.xgram.compose.ui.chatBrush
import com.fahadali.xgram.compose.ui.from
import com.fahadali.xgram.compose.ui.s
import com.fahadali.xgram.compose.ui.settingsVersion
import com.fahadali.xgram.compose.ui.tgxIcon
import org.thunderdog.challegram.R

internal val CHAT_MENUS_PREVIEW = 252.dp

/** A private chat's bar, and a message with its menu open: the first options the menu has now, in their order. */
@Composable
internal fun ChatMenusPreview() {
  PictureText {
    settingsVersion()
    val scheme = MaterialTheme.colorScheme
    val inner = 10.dp
    val shape = RoundedCornerShape(inner, inner, 28.dp, 28.dp)
    Column(Modifier.fillMaxWidth().height(CHAT_MENUS_PREVIEW).clearAndSetSemantics { contentDescription = s(R.string.XgramChatMenusPreview) }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
      ChatBar(RoundedCornerShape(28.dp, 28.dp, inner, inner))
      Column(Modifier.weight(1f).fillMaxWidth().clip(shape).background(chatBrush()).border(1.dp, scheme.outlineVariant, shape).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          s(R.string.XgramTextIconsText1), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis,
          modifier = Modifier.from(R.id.btn_xgramSelectionMenu, bubbleShape()).background(scheme.surface, bubbleShape()).padding(horizontal = 14.dp, vertical = 8.dp)
        )
        Column(Modifier.padding(start = 10.dp).width(196.dp).from(R.id.btn_xgramMessageMenu, RoundedCornerShape(18.dp)).background(scheme.surfaceContainer).padding(vertical = 5.dp)) {
          for (option in menuOptions()) {
            Row(Modifier.fillMaxWidth().height(28.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              val isAi = option.key == SUMMARIZE
              Icon(tgxIcon(option.icon()), contentDescription = null, tint = if (isAi) scheme.primary else scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
              Text(s(option.name), style = MaterialTheme.typography.bodyMedium, color = if (isAi) scheme.primary else scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
          }
        }
      }
    }
  }
}

private const val SUMMARIZE = "summarize"

/** Four of the message menu's options: the first ones, the last of them Summarize while Telegram's AI tools are on. */
private fun menuOptions(): List<XgramMessageMenu.Option> {
  val options = XgramMessageMenu.OPTIONS.associateBy { it.key }
  val shown = XgramReorder.ordered(XgramReorder.MESSAGE_MENU, XgramMessageMenu.OPTIONS.map { it.key }.toTypedArray())
    .filter { XgramMessageMenu.isAvailable(it) && !XgramMessageMenu.isHidden(it) && !XgramMessageMenu.showsUnderMore(it) && it != XgramMessageMenu.KEY_MORE_OPTION && XgramSettingDeps.messageMenuOptionReason(it) == 0 }
    .mapNotNull { options[it] }
  val ai = shown.firstOrNull { it.key == SUMMARIZE }
  return if (ai == null) shown.take(4) else shown.filter { it !== ai }.take(3) + ai
}

@Composable
private fun ChatBar(shape: RoundedCornerShape) {
  settingsVersion()
  val scheme = MaterialTheme.colorScheme
  val motion = MaterialTheme.motionScheme
  Row(
    Modifier.fillMaxWidth().height(60.dp).clip(shape).background(scheme.surface).border(1.dp, scheme.outlineVariant, shape).padding(start = 14.dp, end = 8.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Box(Modifier.from(R.id.btn_xgramProfileMenu, CircleShape)) { PersonAvatar(38.dp) } // a profile opens from it, with a menu of its own
    Column(Modifier.weight(1f).padding(start = 12.dp)) {
      Text(s(R.string.XgramTextIconsName1), style = MaterialTheme.typography.titleMedium, color = scheme.onSurface, maxLines = 1)
      Text(s(R.string.status_Online), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1)
    }
    AnimatedVisibility(
      XgramSettings.instance().chatCallButtons(),
      enter = expandHorizontally(motion.defaultSpatialSpec()) + scaleIn(motion.defaultSpatialSpec()) + fadeIn(motion.fastEffectsSpec()),
      exit = shrinkHorizontally(motion.fastSpatialSpec()) + scaleOut(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec())
    ) { BarIcon(R.drawable.baseline_call_24, R.id.btn_xgramChatCallButtons) }
    BarIcon(R.drawable.baseline_more_vert_24, R.id.btn_xgramChatMenu)
  }
}

@Composable
private fun BarIcon(@DrawableRes icon: Int, id: Int) {
  Box(Modifier.from(id, CircleShape).size(42.dp), contentAlignment = Alignment.Center) {
    Icon(tgxIcon(icon), contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(23.dp))
  }
}
