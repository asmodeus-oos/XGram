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
@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.fahadali.xgram.compose.pages

import androidx.annotation.DrawableRes
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import com.fahadali.xgram.compose.LocalXgramHost
import com.fahadali.xgram.compose.XgramComposeHost
import com.fahadali.xgram.compose.ui.IconStyle
import com.fahadali.xgram.compose.ui.PageScope
import com.fahadali.xgram.compose.ui.RowIcon
import com.fahadali.xgram.compose.ui.SettingsPage
import com.fahadali.xgram.compose.ui.s
import com.fahadali.xgram.compose.ui.settingsRowColors
import com.fahadali.xgram.compose.ui.str
import com.fahadali.xgram.guide.XgramFeatureList
import com.fahadali.xgram.guide.XgramWhatsNew
import org.thunderdog.challegram.R

/** What is new in this Stable and in the ones before it: each row opens the feature, or says where it is. */
@Composable
fun WhatsNewPage() {
  val host = LocalXgramHost.current
  SettingsPage(title = str(R.string.XgramWhatsNew)) {
    description(R.string.XgramWhatsNewIntro)
    header(R.string.XgramWnNow)
    entries(host, XgramWhatsNew.now())
    header(R.string.XgramWnBefore)
    entries(host, XgramWhatsNew.before())
    description(R.string.XgramWhatsNewOutro)
  }
}

private fun PageScope.entries(host: XgramComposeHost, entries: List<XgramWhatsNew.Entry>) = group {
  for (entry in entries) {
    val title = s(entry.title)
    val subtitle = s(entry.subtitle)
    val key = entry.title.toString()
    val target = entry.target
    if (target == null) {
      // Nothing to open: the group's list item without a click target.
      custom(key, R.id.btn_xgramWhatsNewItem) { shapes -> WhatsNewInfoRow(entry.icon, title, subtitle, shapes, key) }
    } else {
      link(R.id.btn_xgramWhatsNewItem, title, subtitle, icon = entry.icon, key = key) { XgramFeatureList.open(host.controller, target) }
    }
  }
}

/**
 * A row that only informs: the same SegmentedListItem as the rows that open something (icon, title, subtitle, the
 * card's color and the search highlight), without a click target, so the group is one list item style.
 */
@Composable
private fun WhatsNewInfoRow(@DrawableRes icon: Int, title: String, subtitle: String, shapes: ListItemShapes, key: String) {
  SegmentedListItem(
    shapes = shapes,
    modifier = Modifier.semantics(mergeDescendants = true) { },
    leadingContent = if (icon != 0) {
      { RowIcon(icon, IconStyle.CIRCLE) }
    } else {
      null
    },
    supportingContent = { Text(subtitle) },
    colors = settingsRowColors(R.id.btn_xgramWhatsNewItem, key),
    content = { Text(title) }
  )
}
