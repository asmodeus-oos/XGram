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

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fahadali.xgram.XgramSettings
import com.fahadali.xgram.compose.ui.Appear
import com.fahadali.xgram.compose.ui.AvatarShape
import com.fahadali.xgram.compose.ui.Lake
import com.fahadali.xgram.compose.ui.Picture
import com.fahadali.xgram.compose.ui.bubbleShape
import com.fahadali.xgram.compose.ui.chatBrush
import com.fahadali.xgram.compose.ui.from
import com.fahadali.xgram.compose.ui.s
import com.fahadali.xgram.compose.ui.settingsVersion
import com.fahadali.xgram.compose.ui.tgxIcon
import org.thunderdog.challegram.R

internal val HISTORY_PREVIEW = 286.dp

/** A chat where a message was deleted, one edited and a photo opened once, as Saved history keeps them. */
@Composable
internal fun HistoryPreview() {
  Picture(HISTORY_PREVIEW, s(R.string.XgramHistoryPreview)) {
    Column(Modifier.fillMaxSize()) {
      Bar()
      Column(Modifier.weight(1f).fillMaxWidth().background(chatBrush()).padding(horizontal = 12.dp).wrapContentHeight(unbounded = true), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        settingsVersion()
        Appear(XgramSettings.instance().historySaveDeleted()) { Deleted() }
        Edited()
        Once()
      }
    }
  }
}

@Composable
private fun Bar() {
  settingsVersion()
  val scheme = MaterialTheme.colorScheme
  val settings = XgramSettings.instance()
  Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
      AvatarShape(1, settings.avatarCorners(), scheme.primaryContainer)
      Text(s(R.string.XgramTextIconsName1).take(1), style = MaterialTheme.typography.titleSmall, color = scheme.onPrimaryContainer, maxLines = 1)
    }
    Column(Modifier.padding(start = 10.dp).from(R.id.btn_xgramSaveLastSeen, RoundedCornerShape(8.dp))) {
      Text(s(R.string.XgramTextIconsName1), style = MaterialTheme.typography.titleSmall, color = scheme.onSurface, maxLines = 1)
      Text(
        s(if (settings.saveLastSeen()) R.string.XgramPreviewSeenHere else R.string.status_LastSeenRecently), style = MaterialTheme.typography.bodySmall,
        color = if (settings.saveLastSeen()) scheme.primary else scheme.onSurfaceVariant, maxLines = 1
      )
    }
  }
}

/** Taken back by the other side: the text red, see-through or only with the bin, and its photo if media is kept. */
@Composable
private fun Deleted() {
  settingsVersion()
  val scheme = MaterialTheme.colorScheme
  val motion = MaterialTheme.motionScheme
  val settings = XgramSettings.instance()
  val alpha by animateFloatAsState(if (settings.historyFadeDeleted()) .5f else 1f, motion.defaultEffectsSpec(), label = "xgramFade") // as MessageView draws it
  val color by animateColorAsState(if (settings.historyRedDeleted()) scheme.error else scheme.onSurface, motion.defaultEffectsSpec(), label = "xgramRed")
  Row(Modifier.alpha(alpha).clip(bubbleShape()).background(scheme.surface).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.from(R.id.btn_xgramHistorySaveMedia, RoundedCornerShape(12.dp)).size(72.dp, 48.dp).background(scheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
      if (settings.historySaveMedia()) {
        Lake(Modifier.fillMaxSize())
      } else {
        Icon(tgxIcon(R.drawable.baseline_image_24), contentDescription = null, tint = scheme.outline, modifier = Modifier.size(22.dp))
      }
    }
    Column(Modifier.from(R.id.btn_xgramHistoryRedDeleted, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp)) {
      Text(s(R.string.XgramPreviewDeleted), style = MaterialTheme.typography.bodyMedium, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Icon(tgxIcon(R.drawable.baseline_delete_24), contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
        Text("9:38", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1)
      }
    }
  }
}

/** Edited. While edits are kept, what it said before is in its menu (Edit history): a piece of that menu here, not in the bubble. */
@Composable
private fun Edited() {
  settingsVersion()
  val scheme = MaterialTheme.colorScheme
  Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
    Row(
      Modifier.from(R.id.btn_xgramHistorySaveEdits, bubbleShape()).background(scheme.surface).padding(horizontal = 14.dp, vertical = 8.dp),
      verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Text(s(R.string.XgramPreviewAsk), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface, maxLines = 1)
      Icon(tgxIcon(R.drawable.baseline_edit_24), contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(12.dp))
      Text("9:41", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1)
    }
    Appear(XgramSettings.instance().historySaveEdits()) {
      Row(
        Modifier.padding(start = 14.dp).from(R.id.btn_xgramHistorySaveEdits, RoundedCornerShape(12.dp)).background(scheme.surfaceContainerHighest).height(30.dp).padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        Icon(tgxIcon(R.drawable.baseline_history_24), contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
        Text(s(R.string.XgramEditHistory), style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant, maxLines = 1)
        Text(s(R.string.XgramPreviewBefore), style = MaterialTheme.typography.labelMedium, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
    }
  }
}

/** A photo that can be opened once: gone after that, or with a copy in the gallery. */
@Composable
private fun Once() {
  settingsVersion()
  val scheme = MaterialTheme.colorScheme
  val isKept = XgramSettings.instance().keepViewOnce()
  Row(
    Modifier.from(R.id.btn_xgramKeepViewOnce, bubbleShape()).background(scheme.surface).padding(start = 6.dp, end = 14.dp).height(40.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Box(Modifier.size(28.dp).background(if (isKept) scheme.primary else scheme.surfaceContainerHighest, CircleShape), contentAlignment = Alignment.Center) {
      Text("1", style = MaterialTheme.typography.labelLarge, color = if (isKept) scheme.onPrimary else scheme.onSurfaceVariant, maxLines = 1)
    }
    Box(Modifier.width(8.dp))
    Text(s(if (isKept) R.string.XgramPreviewOnceKept else R.string.XgramPreviewOnceGone), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
  }
}
