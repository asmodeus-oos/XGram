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

import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.AnnotatedString
import com.fahadali.xgram.compose.ui.Appear
import com.fahadali.xgram.XgramSettings
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.layout.layout
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fahadali.xgram.XgramReorder
import com.fahadali.xgram.XgramSettingDeps
import com.fahadali.xgram.chats.XgramChatActionsController
import com.fahadali.xgram.chats.XgramChatMenu
import com.fahadali.xgram.chats.XgramListMenu
import com.fahadali.xgram.chats.XgramMessageMenu
import com.fahadali.xgram.chats.XgramMessageQuick
import com.fahadali.xgram.chats.XgramShareOptionsController
import com.fahadali.xgram.compose.ui.PersonAvatar
import com.fahadali.xgram.compose.ui.Picture
import com.fahadali.xgram.compose.ui.bubbleShape
import com.fahadali.xgram.compose.ui.chatBrush
import com.fahadali.xgram.compose.ui.from
import com.fahadali.xgram.compose.ui.s
import com.fahadali.xgram.compose.ui.settingsVersion
import com.fahadali.xgram.compose.ui.tgxIcon
import org.thunderdog.challegram.R

internal val MENU_PREVIEW = 252.dp
internal val MESSAGE_MENU_PREVIEW = 292.dp
internal val ATTACH_TABS_PREVIEW = 168.dp
internal val SELECTION_MENU_PREVIEW = 148.dp

private class MenuEntry(val key: String, val name: String, @param:DrawableRes val icon: Int)

/** The message menu as it opens now. */
@Composable
internal fun MessageMenuPreview() {
  settingsVersion()
  val shown = XgramReorder.ordered(XgramReorder.MESSAGE_MENU, XgramMessageMenu.OPTIONS.map { it.key }.toTypedArray())
    .filter { XgramMessageMenu.isAvailable(it) && !XgramMessageMenu.isHidden(it) && !XgramMessageMenu.showsUnderMore(it) && it != XgramMessageMenu.KEY_MORE_OPTION && XgramSettingDeps.messageMenuOptionReason(it) == 0 }
    .mapNotNull { key -> XgramMessageMenu.OPTIONS.firstOrNull { it.key == key } }
  val (buttons, rows) = shown.partition { option -> XgramMessageMenu.showsIcons() && option.ids.any { XgramMessageQuick.isButton(it, true) } }
  // Names as in the menu: without the note some have in the settings ("Approve or decline (suggested posts)")
  fun entry(option: XgramMessageMenu.Option, name: String) = MenuEntry(option.key, name.substringBefore(" ("), option.icon())
  val settings = XgramSettings.instance()
  val isPopup = settings.messagePopup()
  MenuPicture(
    R.id.btn_xgramMenuItem, buttons.map { entry(it, s(it.name)) }, rows.map { entry(it, s(it.name)) }, XgramMessageMenu.hasOptionsUnderMore(),
    height = MESSAGE_MENU_PREVIEW, isSheet = !isPopup, reactions = settings.reactionBar()
  ) {
    if (isPopup) Appear(settings.reactionBar() != XgramSettings.REACTION_BAR_OFF) { Reactions(Modifier.background(MaterialTheme.colorScheme.surfaceContainer, CircleShape)) }
    Text(
      s(R.string.XgramTextIconsText1), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis,
      modifier = Modifier.background(MaterialTheme.colorScheme.surface, bubbleShape()).padding(horizontal = 14.dp, vertical = 8.dp)
    )
  }
}

/** The quick reactions: over the message with the popup menu, in the sheet with the other one. */
@Composable
private fun Reactions(modifier: Modifier) {
  Row(modifier.from(R.id.btn_xgramReactionBar, CircleShape).height(36.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    for (emoji in arrayOf("\u2764\uFE0F", "\uD83D\uDC4D", "\uD83D\uDD25", "\uD83D\uDE01", "\uD83D\uDE22")) Text(emoji, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
  }
}

/** The chat's own menu as it opens now. */
@Composable
internal fun ChatMenuPreview() {
  settingsVersion()
  val canFold = XgramSettingDeps.shortMenusReason() == 0
  val all = XgramReorder.ordered(XgramReorder.CHAT_MENU, XgramChatMenu.defaultKeys()).filter { XgramChatMenu.isAvailable(it) && !XgramChatMenu.isHidden(it) }
  val shown = all.filter { !(canFold && XgramChatMenu.isUnderMore(it)) }.mapNotNull { key -> XgramChatMenu.OPTIONS.firstOrNull { it.key == key } }
  val (buttons, rows) = shown.partition { XgramChatMenu.showsAsIcon(it.key) }
  MenuPicture(R.id.btn_xgramChatMenuItem, buttons.map { MenuEntry(it.key, s(it.name), it.icon) }, rows.map { MenuEntry(it.key, s(it.name), it.icon) }, all.size > shown.size) { ChatRow(R.drawable.baseline_more_vert_24) }
}

/** The menu of a chat in the list, or of a profile. */
@Composable
internal fun ListMenuPreview(menu: XgramListMenu) {
  settingsVersion()
  if (menu === XgramListMenu.ATTACH) {
    AttachTabsPreview(menu)
    return
  }
  if (menu === XgramListMenu.SELECTION) {
    SelectionMenuPreview()
    return
  }
  val canFold = menu.canFold && XgramSettingDeps.shortMenusReason() == 0
  val all = menu.ordered().filter { !menu.canHide || !menu.isHidden(it.key) }
  val shown = all.filter { !(canFold && menu.goesUnderMore(it)) }
  // Mute, Pin, Archive and Mark as read side by side, as in the menu: from two of them on
  val split = shown.partition { menu.showsAsButton(it) }
  val (buttons, rows) = if (split.first.size > 1) split else emptyList<XgramListMenu.Option>() to shown
  MenuPicture(R.id.btn_xgramListMenuItem, buttons.map { MenuEntry(it.key, s(it.name), menu.iconOf(it)) }, rows.map { MenuEntry(it.key, s(it.name), menu.iconOf(it)) }, all.size > shown.size) { ChatRow(if (menu === XgramListMenu.PROFILE) R.drawable.baseline_more_vert_24 else 0) }
}

/** What a long press on a chat shows, in its order. */
@Composable
internal fun ChatActionsPreview() {
  settingsVersion()
  val keys = XgramChatActionsController.KEYS
  val rows = XgramReorder.ordered(XgramReorder.CHAT_ACTIONS, keys).mapNotNull { key ->
    keys.indexOf(key).takeIf { it >= 0 }?.let { MenuEntry(key, s(XgramChatActionsController.NAMES[it]), XgramChatActionsController.ICONS[it]) }
  }
  MenuPicture(R.id.btn_xgramChatAction, emptyList(), rows, false) { ChatRow(0) }
}

/** What holding Send shows in the share sheet, in its order. */
@Composable
internal fun ShareOptionsPreview() {
  settingsVersion()
  val scheme = MaterialTheme.colorScheme
  val keys = XgramShareOptionsController.KEYS
  val rows = XgramReorder.ordered(XgramReorder.SHARE_OPTIONS, keys).mapNotNull { key ->
    keys.indexOf(key).takeIf { it >= 0 }?.let { MenuEntry(key, s(XgramShareOptionsController.NAMES[it]), XgramShareOptionsController.ICONS[it]) }
  }
  MenuPicture(R.id.btn_xgramShareOption, emptyList(), rows, false) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      PersonAvatar(34.dp)
      Text(s(R.string.XgramTextIconsName1), style = MaterialTheme.typography.titleSmall, color = scheme.onSurface, maxLines = 1, modifier = Modifier.weight(1f))
      Box(Modifier.size(38.dp).background(scheme.primary, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
        Icon(tgxIcon(R.drawable.deproko_baseline_send_24), contentDescription = null, tint = scheme.onPrimary, modifier = Modifier.size(20.dp))
      }
    }
  }
}

/** A chat in the list or a chat's bar ([icon]: its menu button). */
@Composable
private fun ChatRow(@DrawableRes icon: Int) {
  val scheme = MaterialTheme.colorScheme
  Row(
    Modifier.fillMaxWidth().background(scheme.surface, RoundedCornerShape(18.dp)).height(46.dp).padding(start = 8.dp, end = 10.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    PersonAvatar(32.dp)
    Text(s(R.string.XgramTextIconsName1), style = MaterialTheme.typography.titleSmall, color = scheme.onSurface, maxLines = 1, modifier = Modifier.weight(1f))
    if (icon != 0) Icon(tgxIcon(icon), contentDescription = null, tint = scheme.onSurface, modifier = Modifier.size(21.dp))
  }
}

/** Moves the list to the first place that is not as before. */
@Composable
private fun FollowChange(keys: List<String>, list: LazyListState) {
  val seen = remember { arrayOf(keys) }
  LaunchedEffect(keys) {
    val before = seen[0]
    seen[0] = keys
    val changed = keys.indices.firstOrNull { keys[it] != before.getOrNull(it) } ?: if (keys.size < before.size) keys.size else return@LaunchedEffect
    list.animateScrollToItem((changed - 1).coerceIn(0, (keys.size - 1).coerceAtLeast(0)))
  }
}

private val ROW = 32.dp

/** As high as the menu's rows are, and only whole rows of it. */
private fun Modifier.wholeRows(count: Int): Modifier = layout { measurable, constraints ->
  val row = ROW.roundToPx()
  val height = minOf(count, constraints.maxHeight / row).coerceAtLeast(1) * row
  val placeable = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
  layout(placeable.width, height) { placeable.place(0, 0) }
}

/**
 * A menu open under [anchor]: its icons in one row, its options in their order, More at the end. Each leads to its row (the
 * rows share [id]). [isSheet]: from the bottom of the screen, with the [reactions] where they are set.
 */
@Composable
private fun MenuPicture(
  id: Int, buttons: List<MenuEntry>, rows: List<MenuEntry>, hasMore: Boolean, height: Dp = MENU_PREVIEW, isSheet: Boolean = false,
  reactions: Int = XgramSettings.REACTION_BAR_OFF, anchor: @Composable () -> Unit
) {
  val scheme = MaterialTheme.colorScheme
  val motion = MaterialTheme.motionScheme
  val list = rememberLazyListState()
  FollowChange(rows.map { it.key }, list)
  Picture(height, s(R.string.XgramMenuPreview)) {
    Column(Modifier.fillMaxSize().background(chatBrush()).padding(start = if (isSheet) 0.dp else 12.dp, end = if (isSheet) 0.dp else 12.dp, top = 12.dp, bottom = if (isSheet) 0.dp else 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp, if (isSheet) Alignment.Bottom else Alignment.Top)) {
      Column(Modifier.padding(horizontal = if (isSheet) 12.dp else 0.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { anchor() }
      Column(
        (if (isSheet) Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)) else Modifier.padding(start = 14.dp).width(248.dp).clip(RoundedCornerShape(20.dp)))
          .weight(1f, fill = false).background(scheme.surfaceContainer).padding(vertical = 6.dp)
      ) {
        if (isSheet && reactions == XgramSettings.REACTION_BAR_TOP) Reactions(Modifier)
        if (buttons.isNotEmpty()) {
          LazyRow(Modifier.fillMaxWidth().height(46.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp), userScrollEnabled = false, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            items(buttons, key = { it.key }) { one ->
              Box(
                Modifier.animateItem(motion.defaultEffectsSpec(), motion.defaultSpatialSpec(), motion.fastEffectsSpec()).from(id, CircleShape, one.key).size(38.dp).background(scheme.secondaryContainer),
                contentAlignment = Alignment.Center
              ) { Icon(tgxIcon(one.icon), contentDescription = null, tint = scheme.onSecondaryContainer, modifier = Modifier.size(19.dp)) }
            }
          }
        }
        LazyColumn(Modifier.weight(1f, fill = false).wholeRows(rows.size + if (hasMore) 1 else 0).fillMaxWidth(), state = list, userScrollEnabled = false) {
          items(rows, key = { it.key }) { one ->
            Row(
              Modifier.animateItem(motion.defaultEffectsSpec(), motion.defaultSpatialSpec(), motion.fastEffectsSpec()).fillMaxWidth().from(id, CircleShape, one.key).height(ROW).padding(horizontal = 16.dp),
              verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
              if (one.icon != 0) Icon(tgxIcon(one.icon), contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
              Text(one.name, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
          }
          if (hasMore) item(key = "xgram:more") {
            Row(Modifier.fillMaxWidth().height(ROW).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
              Icon(tgxIcon(R.drawable.baseline_more_horiz_24), contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
              Text(s(R.string.XgramChatMenuMoreItem), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface, maxLines = 1)
            }
          }
        }
        if (isSheet && reactions == XgramSettings.REACTION_BAR_BOTTOM) Reactions(Modifier)
      }
    }
  }
}

/** A message with a word selected and the menu by it, as it opens now: labels while they fit, else icons. */
@Composable
private fun SelectionMenuPreview() {
  val scheme = MaterialTheme.colorScheme
  val motion = MaterialTheme.motionScheme
  val parts = XgramListMenu.selectionParts { true }
  val hasLabels = parts[0].size <= 4
  Picture(SELECTION_MENU_PREVIEW, s(R.string.XgramSelMenuPreview)) {
    Column(Modifier.fillMaxSize().background(chatBrush()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)) {
      Row(Modifier.background(scheme.surfaceContainerHigh, CircleShape).height(44.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        LazyRow(userScrollEnabled = false, verticalAlignment = Alignment.CenterVertically) {
          items(parts[0], key = { it.key }) { option ->
            Box(
              Modifier.animateItem(motion.defaultEffectsSpec(), motion.defaultSpatialSpec(), motion.fastEffectsSpec()).from(R.id.btn_xgramListMenuItem, CircleShape, option.key).height(36.dp).padding(horizontal = 9.dp),
              contentAlignment = Alignment.Center
            ) {
              if (hasLabels) {
                Text(s(option.name), style = MaterialTheme.typography.labelMedium, color = scheme.onSurface, maxLines = 1)
              } else {
                Icon(tgxIcon(option.icon), contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
              }
            }
          }
        }
        if (parts[1].isNotEmpty()) {
          Icon(tgxIcon(R.drawable.baseline_more_vert_24), contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 6.dp).size(20.dp))
        }
      }
      val text = s(R.string.XgramTextIconsText1)
      val end = text.indexOf(' ').let { if (it > 0) it else text.length }
      Text(
        AnnotatedString(text, listOf(AnnotatedString.Range(SpanStyle(background = scheme.primary.copy(alpha = .3f)), 0, end))),
        style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.background(scheme.surface, bubbleShape()).padding(horizontal = 14.dp, vertical = 8.dp)
      )
    }
  }
}

/** The attach menu's tabs in their order; it opens with the one in the middle. */
@Composable
private fun AttachTabsPreview(menu: XgramListMenu) {
  val scheme = MaterialTheme.colorScheme
  val motion = MaterialTheme.motionScheme
  val tabs = menu.ordered()
  Picture(ATTACH_TABS_PREVIEW, s(R.string.XgramAttachTabsPreview)) {
    Column(Modifier.fillMaxSize().background(chatBrush()).padding(top = 14.dp)) {
      Column(Modifier.fillMaxSize().clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(scheme.surfaceContainerLow).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
          repeat(4) { Box(Modifier.weight(1f).fillMaxHeight().background(if (it % 2 == 0) scheme.primaryContainer else scheme.tertiaryContainer, RoundedCornerShape(12.dp))) }
        }
        LazyRow(Modifier.fillMaxWidth().height(54.dp).background(scheme.surfaceContainerHigh, CircleShape), userScrollEnabled = false, horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
          items(tabs, key = { it.key }) { tab ->
            val isOpen = tab === tabs[tabs.size / 2]
            val container by animateColorAsState(if (isOpen) scheme.secondaryContainer else Color.Transparent, motion.defaultEffectsSpec(), label = "xgramAttach")
            Column(
              Modifier.animateItem(motion.defaultEffectsSpec(), motion.defaultSpatialSpec(), motion.fastEffectsSpec()).from(R.id.btn_xgramListMenuItem, RoundedCornerShape(16.dp), tab.key).width(58.dp).padding(vertical = 3.dp),
              horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
              Box(Modifier.background(container, CircleShape).padding(horizontal = 14.dp, vertical = 3.dp)) {
                Icon(tgxIcon(menu.iconOf(tab)), contentDescription = null, tint = if (isOpen) scheme.onSecondaryContainer else scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
              }
              Text(s(tab.name), style = MaterialTheme.typography.labelSmall, color = if (isOpen) scheme.onSurface else scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
          }
        }
      }
    }
  }
}
