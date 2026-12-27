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

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fahadali.xgram.XgramSettings
import com.fahadali.xgram.compose.ui.Appear
import com.fahadali.xgram.compose.ui.Picture
import com.fahadali.xgram.compose.ui.bubbleShape
import com.fahadali.xgram.compose.ui.chatBrush
import com.fahadali.xgram.compose.ui.from
import com.fahadali.xgram.compose.ui.s
import com.fahadali.xgram.compose.ui.settingsVersion
import com.fahadali.xgram.compose.ui.tgxIcon
import org.thunderdog.challegram.R
import org.thunderdog.challegram.unsorted.Settings

internal val STICKERS_PREVIEW = 262.dp

/** A chat with an emoji, a sticker and a reaction, and what is suggested while you type, as Stickers and emoji makes them. */
@Composable
internal fun StickersPreview() {
  settingsVersion()
  val scheme = MaterialTheme.colorScheme
  val motion = MaterialTheme.motionScheme
  val tgx = Settings.instance()
  Picture(STICKERS_PREVIEW, s(R.string.XgramStickersPreview)) {
    Column(Modifier.fillMaxSize().background(chatBrush()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Bottom)) {
      Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
        // One emoji alone: big, or as text in a bubble
        val isBig = tgx.useBigEmoji()
        val size by animateFloatAsState(if (isBig) 58f else 16f, motion.defaultSpatialSpec(), label = "xgramEmoji")
        Box(
          Modifier.from(R.id.btn_useBigEmoji, bubbleShape()).then(if (isBig) Modifier else Modifier.background(scheme.surface).padding(horizontal = 14.dp, vertical = 8.dp)),
          contentAlignment = Alignment.Center
        ) { Text("\uD83D\uDE0D", fontSize = size.sp, lineHeight = (size * 1.2f).sp, maxLines = 1) }
        Box(Modifier.weight(1f))
        // A sticker you sent: a tap on it shows its pack, or doesn't
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text("\uD83E\uDD86", fontSize = 54.sp, lineHeight = 62.sp, maxLines = 1)
          Appear(!XgramSettings.instance().stickersWithoutPack()) {
            Row(
              Modifier.from(R.id.btn_xgramStickerNoPack, CircleShape).background(scheme.surface).padding(horizontal = 10.dp, vertical = 3.dp),
              verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
              Icon(tgxIcon(R.drawable.deproko_baseline_stickers_24), contentDescription = null, tint = scheme.primary, modifier = Modifier.size(13.dp))
              Text(s(R.string.XgramPreviewPack), style = MaterialTheme.typography.labelSmall, color = scheme.primary, maxLines = 1)
            }
          }
        }
      }
      Column(Modifier.background(scheme.surface, bubbleShape()).padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(s(R.string.XgramTextIconsText1), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Reaction(tgx.getReactionAvatarsMode() != Settings.REACTION_AVATARS_MODE_NEVER)
      }
      Suggestions(tgx.getStickerMode() != Settings.STICKER_MODE_NONE, tgx.getEmojiMode() != Settings.STICKER_MODE_NONE)
      Row(Modifier.fillMaxWidth().height(40.dp).background(scheme.surfaceContainerHigh, CircleShape).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(tgxIcon(R.drawable.baseline_emoticon_outline_24), contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(21.dp))
        Text("\u2764\uFE0F", style = MaterialTheme.typography.bodyLarge, maxLines = 1)
      }
    }
  }
}

/** A reaction with the photos of who reacted, or with their number. */
@Composable
private fun Reaction(hasAvatars: Boolean) {
  val scheme = MaterialTheme.colorScheme
  Row(
    Modifier.from(R.id.btn_avatarsInReactions, CircleShape).background(scheme.secondaryContainer).height(28.dp).padding(start = 8.dp, end = 9.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
  ) {
    Text("\uD83D\uDD25", style = MaterialTheme.typography.bodyMedium, maxLines = 1)
    if (hasAvatars) {
      Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
        for ((letter, color) in listOf("E" to scheme.primary, "L" to scheme.tertiary)) {
          Box(Modifier.size(20.dp).background(color, CircleShape), contentAlignment = Alignment.Center) {
            Text(letter, style = MaterialTheme.typography.labelSmall, color = if (color == scheme.primary) scheme.onPrimary else scheme.onTertiary, maxLines = 1)
          }
        }
      }
    } else {
      Text("2", style = MaterialTheme.typography.labelMedium, color = scheme.onSecondaryContainer, maxLines = 1)
    }
  }
}

/** What comes up over the message box for the emoji in it: stickers, animated emoji. */
@Composable
private fun Suggestions(stickers: Boolean, emoji: Boolean) {
  val scheme = MaterialTheme.colorScheme
  Appear(stickers || emoji) {
    Row(Modifier.background(scheme.surfaceContainerHigh, RoundedCornerShape(16.dp)).height(40.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
      if (stickers) Group(listOf("\uD83D\uDC96", "\uD83E\uDD70", "\uD83D\uDC8C"), R.id.btn_stickerSuggestions)
      if (emoji) Group(listOf("\u2763\uFE0F", "\uD83D\uDC95"), R.id.btn_emojiSuggestions)
    }
  }
}

@Composable
private fun Group(emoji: List<String>, id: Int) {
  Row(Modifier.from(id).padding(horizontal = 6.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    for (one in emoji) Text(one, fontSize = 21.sp, lineHeight = 26.sp, maxLines = 1)
  }
}
