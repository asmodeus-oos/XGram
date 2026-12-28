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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fahadali.xgram.XgramSettings
import com.fahadali.xgram.appearance.XgramSnackbar
import com.fahadali.xgram.chats.XgramShareFavorites
import com.fahadali.xgram.compose.ConfirmSpec
import com.fahadali.xgram.compose.LocalXgramHost
import com.fahadali.xgram.compose.ui.AvatarShape
import com.fahadali.xgram.compose.ui.Picture
import com.fahadali.xgram.compose.ui.ReorderRow
import com.fahadali.xgram.compose.ui.SettingsPage
import com.fahadali.xgram.compose.ui.chatBrush
import com.fahadali.xgram.compose.ui.from
import com.fahadali.xgram.compose.ui.reorderGroup
import com.fahadali.xgram.compose.ui.s
import com.fahadali.xgram.compose.ui.settingsVersion
import com.fahadali.xgram.compose.ui.str
import com.fahadali.xgram.compose.ui.tgxIcon
import org.thunderdog.challegram.R
import org.thunderdog.challegram.tool.UI

private val FAVORITE_CHATS_PREVIEW = 148.dp

/** Favorite chats: the first ones in the share sheet, in the user's order. Classic: XgramShareFavoritesController. */
@Composable
fun FavoriteChatsPage() {
  val host = LocalXgramHost.current
  val tdlib = host.tdlib
  var isLoaded by remember { mutableStateOf(false) }
  LaunchedEffect(tdlib) {
    XgramShareFavorites.load(tdlib) { UI.post { isLoaded = true } }
  }
  SettingsPage(title = str(R.string.XgramFavoriteChats), pinnedHeight = FAVORITE_CHATS_PREVIEW, pinned = { FavoriteChatsPreview(isLoaded) }) {
    @Suppress("UNUSED_VARIABLE") val version = host.version // the list again after a change
    group {
      action(R.id.btn_xgramFavoriteChatAdd, s(R.string.XgramFavoriteChatsAdd), icon = R.drawable.baseline_add_24) {
        XgramShareFavorites.pick(host.controller) { host.changed() }
      }
    }
    val ids = XgramShareFavorites.shown(tdlib)
    if (ids.isNotEmpty()) {
      header(R.string.XgramFavoriteChatsList)
      reorderGroup(
        key = "favoriteChats",
        id = R.id.btn_xgramFavoriteChat,
        rows = ids.map { id ->
          val title = XgramShareFavorites.title(tdlib, id, isLoaded)
          ReorderRow(
            key = id.toString(), title = title, icon = XgramShareFavorites.icon(tdlib, id), subtitle = XgramShareFavorites.note(tdlib, id),
            onTap = {
              host.confirm(
                ConfirmSpec(text = s(R.string.XgramFavoriteChatsRemove, title), confirm = s(R.string.Remove)) {
                  XgramShareFavorites.setFavorite(tdlib, id, false)
                  host.changed()
                }
              )
            }
          )
        },
        onSwipeAway = { key ->
          val undo = XgramShareFavorites.remove(tdlib, key.toLong())
          XgramSnackbar.showUndo(s(R.string.XgramFavoriteChatsRemoved)) {
            undo.run()
            host.changed()
          }
        }
      ) { order ->
        XgramShareFavorites.setOrder(tdlib, order)
      }
    }
    description(R.string.XgramFavoriteChatsInfo)
  }
}

/** A chat of the picture. [name] null: one of the many others. */
private class SheetChat(val key: String, val name: String?, val colorId: Int, val isFavorite: Boolean = false)

private const val SAVED = "saved"

/** The top of the share sheet as it opens now: Saved Messages, the favorite chats with their star, then the others. */
@Composable
private fun FavoriteChatsPreview(isLoaded: Boolean) {
  settingsVersion()
  val scheme = MaterialTheme.colorScheme
  val motion = MaterialTheme.motionScheme
  val tdlib = LocalXgramHost.current.tdlib
  val favorites = XgramShareFavorites.shown(tdlib).filter { XgramShareFavorites.canShareTo(tdlib, tdlib.chat(it)) }
  Picture(FAVORITE_CHATS_PREVIEW, s(R.string.XgramFavoriteChatsPreview)) {
    Box(Modifier.fillMaxSize().background(chatBrush()), contentAlignment = Alignment.BottomCenter) {
      Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)).background(scheme.surfaceContainerLow).padding(top = 10.dp, bottom = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)
      ) {
        Box(Modifier.size(32.dp, 4.dp).background(scheme.onSurfaceVariant.copy(alpha = .4f), CircleShape))
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 6.dp)) {
          // Whole chats only, as many as there is room for
          val count = (maxWidth / 76.dp).toInt().coerceAtLeast(3)
          val cell = maxWidth / count
          val chats = ArrayList<SheetChat>()
          chats.add(SheetChat(SAVED, s(R.string.SavedMessages), 0))
          favorites.forEachIndexed { index, id -> chats.add(SheetChat(id.toString(), XgramShareFavorites.title(tdlib, id, isLoaded), index + 1, isFavorite = true)) }
          chats.add(SheetChat("chat1", s(R.string.XgramTextIconsName1), 1))
          chats.add(SheetChat("chat2", s(R.string.XgramTextIconsName2), 2))
          for (i in 3 until count) chats.add(SheetChat("chat$i", null, i))
          LazyRow(Modifier.fillMaxWidth(), userScrollEnabled = false) {
            items(chats.take(count), key = { it.key }) { chat ->
              SheetCell(chat, Modifier.animateItem(motion.defaultEffectsSpec(), motion.defaultSpatialSpec(), motion.fastEffectsSpec()).width(cell))
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SheetCell(chat: SheetChat, modifier: Modifier) {
  val scheme = MaterialTheme.colorScheme
  val isOther = chat.name == null
  val (fill, onFill) = when {
    isOther -> scheme.surfaceContainerHighest to scheme.onSurfaceVariant
    chat.key == SAVED -> scheme.primary to scheme.onPrimary
    chat.colorId % 3 == 1 -> scheme.primaryContainer to scheme.onPrimaryContainer
    chat.colorId % 3 == 2 -> scheme.secondaryContainer to scheme.onSecondaryContainer
    else -> scheme.tertiaryContainer to scheme.onTertiaryContainer
  }
  Column(
    modifier.from(if (chat.isFavorite) R.id.btn_xgramFavoriteChat else 0, RoundedCornerShape(16.dp), chat.key),
    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)
  ) {
    Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) {
      AvatarShape(chat.colorId + 1, XgramSettings.instance().avatarCorners(), fill)
      if (chat.key == SAVED) {
        Icon(tgxIcon(R.drawable.baseline_bookmark_24), contentDescription = null, tint = onFill, modifier = Modifier.size(22.dp))
      } else if (chat.name != null) {
        Text(chat.name.take(1).uppercase(), style = MaterialTheme.typography.titleMedium, color = onFill, maxLines = 1)
      }
    }
    Row(
      Modifier.height(18.dp).padding(horizontal = 3.dp),
      verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
      if (chat.name == null) {
        Box(Modifier.size(36.dp, 6.dp).background(fill, CircleShape))
      } else {
        if (chat.isFavorite) {
          Icon(tgxIcon(R.drawable.xgram_star_12), contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(12.dp))
        }
        Text(chat.name, style = MaterialTheme.typography.labelMedium, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
      }
    }
  }
}
