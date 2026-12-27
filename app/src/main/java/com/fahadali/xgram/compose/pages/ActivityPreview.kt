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
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fahadali.xgram.XgramSettings
import com.fahadali.xgram.compose.ui.Appear
import com.fahadali.xgram.compose.ui.AvatarShape
import com.fahadali.xgram.compose.ui.Picture
import com.fahadali.xgram.compose.ui.PictureText
import com.fahadali.xgram.compose.ui.from
import com.fahadali.xgram.compose.ui.s
import com.fahadali.xgram.compose.ui.settingsVersion
import com.fahadali.xgram.compose.ui.tgxIcon
import com.fahadali.xgram.later.XgramLater
import org.thunderdog.challegram.R

internal val ACTIVITY_PREVIEW = 268.dp

/** The Activity page with what it takes in, and the snoozed chats' row of the chat list. */
@Composable
internal fun ActivityPreview() {
  settingsVersion()
  val scheme = MaterialTheme.colorScheme
  val motion = MaterialTheme.motionScheme
  val settings = XgramSettings.instance()
  val isOn = settings.activityOn()
  val shown by animateFloatAsState(if (isOn) 1f else .3f, motion.defaultEffectsSpec(), label = "xgramActivity")
  PictureText {
    Column(Modifier.fillMaxWidth().height(ACTIVITY_PREVIEW).clearAndSetSemantics { contentDescription = s(R.string.XgramActivityPreview) }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
      val hasRow = XgramLater.showRow()
      val top = RoundedCornerShape(28.dp, 28.dp, if (hasRow) 10.dp else 28.dp, if (hasRow) 10.dp else 28.dp)
      Column(Modifier.weight(1f).fillMaxWidth().clip(top).background(scheme.surface).border(1.dp, scheme.outlineVariant, top).alpha(shown).padding(horizontal = 14.dp, vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth().height(36.dp), verticalAlignment = Alignment.CenterVertically) {
          Text(s(R.string.XgramActivity), style = MaterialTheme.typography.titleLarge, color = scheme.onSurface, maxLines = 1, modifier = Modifier.weight(1f))
          Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.from(R.id.btn_xgramActivityBadge, CircleShape).size(34.dp), contentAlignment = Alignment.Center) {
              Icon(tgxIcon(R.drawable.outline_notifications_24), contentDescription = null, tint = scheme.onSurface, modifier = Modifier.size(23.dp))
            }
            Box(Modifier.align(Alignment.TopEnd)) {
              Appear(isOn && settings.activityBadge()) {
                val count = 1 + (if (settings.activityReactions()) 1 else 0) + (if (settings.activityMuted()) 1 else 0) + (if (settings.activityDiscussion()) 1 else 0)
                Box(Modifier.size(16.dp).background(scheme.primary, CircleShape), contentAlignment = Alignment.Center) {
                  Text("$count", style = MaterialTheme.typography.labelSmall, color = scheme.onPrimary, maxLines = 1)
                }
              }
            }
          }
        }
        Entry(true, 1, s(R.string.XgramTextIconsName1), s(R.string.XgramActivityMentioned, s(R.string.XgramPreviewAsk)), R.id.btn_xgramActivityShow)
        Entry(settings.activityReactions(), 2, s(R.string.XgramPreviewOther), s(R.string.XgramActivityReacted, "\u2764\uFE0F"), R.id.btn_xgramActivityReactions)
        Entry(settings.activityMuted(), 3, s(R.string.XgramTextIconsName2), s(R.string.XgramActivityReplied, s(R.string.XgramMenusBarsText2)), R.id.btn_xgramActivityMuted, R.drawable.baseline_notifications_off_16)
        Entry(settings.activityDiscussion(), 4, s(R.string.XgramPreviewChannel), s(R.string.XgramActivityReplied, s(R.string.XgramMenusBarsText1)), R.id.btn_xgramActivityDiscussion, R.drawable.baseline_chat_bubble_16)
      }
      Appear(hasRow) {
        val bottom = RoundedCornerShape(10.dp, 10.dp, 28.dp, 28.dp)
        Row(
          Modifier.fillMaxWidth().from(R.id.btn_xgramLaterRow, bottom).background(scheme.surface).border(1.dp, scheme.outlineVariant, bottom).height(44.dp).padding(horizontal = 18.dp),
          verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
          Icon(tgxIcon(R.drawable.baseline_watch_later_24), contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(21.dp))
          Text(s(R.string.XgramLaterRow), style = MaterialTheme.typography.titleSmall, color = scheme.onSurface, maxLines = 1)
          Spacer(Modifier.weight(1f))
          Text("2", style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant, maxLines = 1)
        }
      }
    }
  }
}

@Composable
private fun Entry(isShown: Boolean, number: Int, name: String, text: String, id: Int, @DrawableRes mark: Int = 0) {
  val scheme = MaterialTheme.colorScheme
  Appear(isShown) {
    Row(Modifier.fillMaxWidth().from(id).height(40.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
        AvatarShape(number, XgramSettings.instance().avatarCorners(), if (number % 2 == 1) scheme.primaryContainer else scheme.tertiaryContainer)
        Text(name.take(1), style = MaterialTheme.typography.titleSmall, color = if (number % 2 == 1) scheme.onPrimaryContainer else scheme.onTertiaryContainer, maxLines = 1)
      }
      Column(Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
          Text(name, style = MaterialTheme.typography.labelLarge, color = scheme.onSurface, maxLines = 1)
          if (mark != 0) Icon(tgxIcon(mark), contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
        }
        Text(text, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
    }
  }
}
