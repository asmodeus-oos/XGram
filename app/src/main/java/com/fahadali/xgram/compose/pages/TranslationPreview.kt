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

import com.fahadali.xgram.compose.ui.PersonAvatar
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
import androidx.compose.ui.text.TextStyle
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

internal val TRANSLATION_PREVIEW = 306.dp

/** The chat in the list, and two messages in another language: the first as it comes in, the second after Translate in its menu. */
@Composable
internal fun TranslationPreview() {
  Picture(TRANSLATION_PREVIEW, s(R.string.XgramTranslationPreview)) {
    Column(Modifier.fillMaxSize().background(chatBrush())) {
      settingsVersion()
      val scheme = MaterialTheme.colorScheme
      val settings = XgramSettings.instance()
      val isAuto = settings.translateAutoAll()
      val style = Settings.instance().chatTranslateMode
      val target = XgramAutoTranslate.targetLanguage()
      val language = target.substringBefore('-').substringBefore('_').lowercase()
      // In a language that isn't the one they are translated to
      val original = PHRASES.getValue(if (language == "es") "en" else "es")
      val translated = PHRASES[language]
      ListRow(settings.translateList(), original.second, translated?.second)
      Appear(settings.translateSuggest() && !isAuto) {
        Row(
          Modifier.fillMaxWidth().from(R.id.btn_xgramTrSuggest, RoundedCornerShape(0.dp)).background(scheme.surfaceContainerHigh).padding(horizontal = 16.dp).height(40.dp),
          verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Icon(tgxIcon(R.drawable.baseline_translate_24), contentDescription = null, tint = scheme.primary, modifier = Modifier.size(18.dp))
          Text(s(R.string.XgramPreviewTranslateTo, XgramAutoTranslate.languageName(target)), style = MaterialTheme.typography.labelLarge, color = scheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
      }
      Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)) {
        Message(isAuto, original.first, translated?.first, R.id.btn_xgramTrAutoAll)
        Message(isAuto || style == Settings.TRANSLATE_MODE_INLINE, original.second, translated?.second, R.id.btn_xgramTrStyle)
      }
      // The pop-up, with who translates; without one only who, while something is translated
      val hasPopup = style == Settings.TRANSLATE_MODE_POPUP && !isAuto
      Appear(!hasPopup && (isAuto || style == Settings.TRANSLATE_MODE_INLINE), Modifier.align(Alignment.End).padding(end = 10.dp, bottom = 10.dp)) {
        Service(Modifier.from(R.id.btn_xgramTrProvider, CircleShape).background(scheme.surface).padding(horizontal = 12.dp, vertical = 7.dp))
      }
      Appear(hasPopup) {
        Column(Modifier.fillMaxWidth().from(R.id.btn_xgramTrProvider, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)).background(scheme.surfaceContainerHigh).padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Service(Modifier)
          Words(translated?.second, MaterialTheme.typography.titleMedium)
        }
      }
    }
  }
}

/** The chat in the list: its last message as it is, or translated. */
@Composable
private fun ListRow(isTranslated: Boolean, text: String, translation: String?) {
  val scheme = MaterialTheme.colorScheme
  val motion = MaterialTheme.motionScheme
  Row(
    Modifier.fillMaxWidth().from(R.id.btn_xgramTrList, RoundedCornerShape(0.dp)).background(scheme.surface).padding(horizontal = 14.dp).height(58.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    PersonAvatar(40.dp)
    Column(Modifier.weight(1f)) {
      Text(s(R.string.XgramTextIconsName1), style = MaterialTheme.typography.titleSmall, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
      AnimatedContent(isTranslated, label = "xgramListTranslated", transitionSpec = { fadeIn(motion.defaultEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec()) }) { it ->
        Words(if (it) translation else text, MaterialTheme.typography.bodyMedium)
      }
    }
    Icon(tgxIcon(R.drawable.baseline_translate_24), contentDescription = null, tint = if (isTranslated) scheme.primary else scheme.outlineVariant, modifier = Modifier.size(16.dp))
  }
}

@Composable
private fun Message(isTranslated: Boolean, text: String, translation: String?, id: Int) {
  val scheme = MaterialTheme.colorScheme
  val motion = MaterialTheme.motionScheme
  Row(Modifier.from(id, bubbleShape()).background(scheme.surface).padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    AnimatedContent(isTranslated, label = "xgramTranslated", transitionSpec = { fadeIn(motion.defaultEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec()) }) { it ->
      Words(if (it) translation else text, MaterialTheme.typography.bodyMedium)
    }
    if (isTranslated) Icon(tgxIcon(R.drawable.baseline_translate_24), contentDescription = null, tint = scheme.primary, modifier = Modifier.size(14.dp))
  }
}

/** Who translates. */
@Composable
private fun Service(modifier: Modifier) {
  settingsVersion()
  val scheme = MaterialTheme.colorScheme
  Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Icon(tgxIcon(R.drawable.baseline_translate_24), contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
    Text(XgramTranslator.name(XgramSettings.instance().translateProvider()), style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
  }
}

/** A text, or a line in its place when the picture doesn't know the language. */
@Composable
private fun Words(text: String?, style: TextStyle) {
  val scheme = MaterialTheme.colorScheme
  if (text != null) {
    Text(text, style = style, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
  } else {
    Box(Modifier.height(20.dp), contentAlignment = Alignment.CenterStart) { Box(Modifier.size(120.dp, 8.dp).background(scheme.onSurfaceVariant.copy(alpha = .5f), CircleShape)) }
  }
}

/** The two messages in the languages most people read, by code. */
private val PHRASES = mapOf(
  "en" to ("Dinner at eight?" to "Perfect, see you there"),
  "es" to ("\u00BFCenamos a las ocho?" to "Perfecto, nos vemos all\u00ED"),
  "ru" to ("\u0423\u0436\u0438\u043D \u0432 \u0432\u043E\u0441\u0435\u043C\u044C?" to "\u041E\u0442\u043B\u0438\u0447\u043D\u043E, \u0443\u0432\u0438\u0434\u0438\u043C\u0441\u044F \u0442\u0430\u043C"),
  "ar" to ("\u0627\u0644\u0639\u0634\u0627\u0621 \u0641\u064A \u0627\u0644\u062B\u0627\u0645\u0646\u0629\u061F" to "\u0645\u0645\u062A\u0627\u0632\u060C \u0623\u0631\u0627\u0643 \u0647\u0646\u0627\u0643"),
  "de" to ("Abendessen um acht?" to "Perfekt, bis dann"),
  "fr" to ("On d\u00EEne \u00E0 huit heures ?" to "Parfait, on se retrouve l\u00E0-bas"),
  "it" to ("Cena alle otto?" to "Perfetto, ci vediamo l\u00EC"),
  "pt" to ("Jantar \u00E0s oito?" to "Perfeito, vejo voc\u00EA l\u00E1"),
  "tr" to ("Sekizde yemek?" to "Harika, orada g\u00F6r\u00FC\u015F\u00FCr\u00FCz"),
  "id" to ("Makan malam jam delapan?" to "Sempurna, sampai ketemu di sana"),
  "nl" to ("Eten om acht uur?" to "Perfect, tot dan")
)
