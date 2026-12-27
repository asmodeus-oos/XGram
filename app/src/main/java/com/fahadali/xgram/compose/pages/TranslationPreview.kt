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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fahadali.xgram.XgramSettings
import com.fahadali.xgram.chats.XgramAutoTranslate
import com.fahadali.xgram.compose.ui.Appear
import com.fahadali.xgram.compose.ui.Picture
import com.fahadali.xgram.compose.ui.bubbleShape
import com.fahadali.xgram.compose.ui.chatBrush
import com.fahadali.xgram.compose.ui.from
import com.fahadali.xgram.compose.ui.s
import com.fahadali.xgram.compose.ui.settingsVersion
import com.fahadali.xgram.compose.ui.tgxIcon
import com.fahadali.xgram.translate.XgramTranslator
import org.thunderdog.challegram.R
import org.thunderdog.challegram.unsorted.Settings

internal val TRANSLATION_PREVIEW = 248.dp

/** Two messages in another language: the first as it comes in, the second after Translate in its menu. */
@Composable
internal fun TranslationPreview() {
  Picture(TRANSLATION_PREVIEW, s(R.string.XgramTranslationPreview)) {
    Column(Modifier.fillMaxSize().background(chatBrush())) {
      settingsVersion()
      val scheme = MaterialTheme.colorScheme
      val settings = XgramSettings.instance()
      val isAuto = settings.translateAutoAll()
      val style = Settings.instance().chatTranslateMode
      Appear(settings.translateSuggest() && !isAuto) {
        Row(
          Modifier.fillMaxWidth().from(R.id.btn_xgramTrSuggest, RoundedCornerShape(0.dp)).background(scheme.surfaceContainerHigh).padding(horizontal = 16.dp).height(40.dp),
          verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Icon(tgxIcon(R.drawable.baseline_translate_24), contentDescription = null, tint = scheme.primary, modifier = Modifier.size(18.dp))
          Text(s(R.string.XgramPreviewTranslateTo, XgramAutoTranslate.languageName(settings.translateTarget().orEmpty().ifEmpty { XgramAutoTranslate.appLanguage() })), style = MaterialTheme.typography.labelLarge, color = scheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
      }
      Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)) {
        Message(isAuto, "\u00BFCenamos a las ocho?", s(R.string.XgramPreviewAsk), R.id.btn_xgramTrAutoAll)
        Message(isAuto || style == Settings.TRANSLATE_MODE_INLINE, "Perfecto, nos vemos all\u00ED", s(R.string.XgramMenusBarsText1), R.id.btn_xgramTrStyle)
      }
      // The pop-up, with who translates; without it only who
      val hasPopup = style == Settings.TRANSLATE_MODE_POPUP && !isAuto
      Column(Modifier.fillMaxWidth().from(R.id.btn_xgramTrProvider, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)).background(scheme.surfaceContainerHigh).padding(horizontal = 16.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(tgxIcon(R.drawable.baseline_translate_24), contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
          Text(XgramTranslator.name(settings.translateProvider()), style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Appear(hasPopup) {
          Text(s(R.string.XgramMenusBarsText1), style = MaterialTheme.typography.titleMedium, color = scheme.onSurface, maxLines = 1, modifier = Modifier.padding(top = 6.dp, bottom = 4.dp))
        }
      }
    }
  }
}

@Composable
private fun Message(isTranslated: Boolean, text: String, translation: String, id: Int) {
  val scheme = MaterialTheme.colorScheme
  val motion = MaterialTheme.motionScheme
  Row(Modifier.from(id, bubbleShape()).background(scheme.surface).padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    AnimatedContent(isTranslated, label = "xgramTranslated", transitionSpec = { fadeIn(motion.defaultEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec()) }) { it ->
      Text(if (it) translation else text, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface, maxLines = 1)
    }
    if (isTranslated) Icon(tgxIcon(R.drawable.baseline_translate_24), contentDescription = null, tint = scheme.primary, modifier = Modifier.size(14.dp))
  }
}
