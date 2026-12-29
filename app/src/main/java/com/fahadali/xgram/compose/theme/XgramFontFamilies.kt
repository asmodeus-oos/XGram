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
package com.fahadali.xgram.compose.theme

import android.content.Context
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.AndroidFont
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontLoadingStrategy
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import com.fahadali.xgram.appearance.XgramFonts
import com.fahadali.xgram.appearance.XgramOwnFonts
import kotlin.math.roundToInt
import org.thunderdog.challegram.tool.Fonts

/**
 * Compose's side of the app font ([XgramFonts]): families whose fonts are the views' own cached typefaces (nothing is
 * loaded twice, and both look alike), one per optical size so each style of the type scale gets the opsz of its size,
 * as XgramExpressive.typeface does for the views. System is the phone's font, or Telegram X's Roboto while Use system fonts
 * is off: whichever the views draw with, never one here and the other there.
 */
object XgramFontFamilies {
  private val families = HashMap<Int, FontFamily>()

  /**
   * Google Sans [font] (XgramFonts.FLEX or ROUNDED; OWN: a font of your own, the one in use) at optical size [opsz] (sp; 0 keeps the font's default), every
   * weight from 100 to 900 upright and italic, so Compose never fakes bold or italic; null for System.
   */
  @JvmStatic
  @Synchronized
  fun family(font: Int, opsz: Float): FontFamily? {
    if (!XgramFonts.isOurs(font)) {
      return null
    }
    val key = font * 10000 + (opsz * 10f).roundToInt()
    return families.getOrPut(key) {
      FontFamily((100..900 step 100).flatMap { weight ->
        listOf(
          AppFont(font, opsz, FontWeight(weight), FontStyle.Normal),
          AppFont(font, opsz, FontWeight(weight), FontStyle.Italic)
        )
      })
    }
  }

  /** The family a Font picker previews [font] in: Google Sans, or for System the phone's font or Roboto ([phone] or not). */
  @JvmStatic
  fun preview(font: Int, phone: Boolean): FontFamily = family(font, 0f) ?: if (phone) FontFamily.Default else roboto

  /** Telegram X's Roboto, as the views have it: no bold italics of its own, so Compose makes them from the italics. */
  private val roboto = FontFamily(
    RobotoFont(FontWeight.Normal, FontStyle.Normal), RobotoFont(FontWeight.Medium, FontStyle.Normal),
    RobotoFont(FontWeight.Bold, FontStyle.Normal), RobotoFont(FontWeight.Normal, FontStyle.Italic)
  )

  /** A font of your own before it is in use (Appearance > Text and icons). */
  fun own(family: XgramOwnFonts.Family): FontFamily = FontFamily(intArrayOf(400, 500, 700).map { OwnFont(family, FontWeight(it)) })

  /**
   * The default type scale in the font in use ([XgramFonts.current]): every style, the emphasized ones too.
   * [mixed]: a language written from right to left in a layout from left to right (Telegram X's default for Arabic): each
   * text reads in its own direction, so a full stop is at its end and names are in their place, but stays on the left.
   */
  @JvmStatic
  fun typography(mixed: Boolean = false): Typography {
    val font = XgramFonts.current()
    val ours = XgramFonts.isOurs(font)
    val phone = !ours && XgramFonts.isPhoneFont()
    if (phone && !mixed) {
      return Typography()
    }
    return Typography().each {
      val inFont = if (phone) this else copy(fontFamily = if (ours) family(font, if (fontSize.isSp) fontSize.value else 0f) else roboto)
      if (mixed) inFont.copy(textDirection = TextDirection.Content, textAlign = TextAlign.Left) else inFont
    }
  }

  private inline fun Typography.each(change: TextStyle.() -> TextStyle) = copy(
    displayLarge = displayLarge.change(),
    displayMedium = displayMedium.change(),
    displaySmall = displaySmall.change(),
    headlineLarge = headlineLarge.change(),
    headlineMedium = headlineMedium.change(),
    headlineSmall = headlineSmall.change(),
    titleLarge = titleLarge.change(),
    titleMedium = titleMedium.change(),
    titleSmall = titleSmall.change(),
    bodyLarge = bodyLarge.change(),
    bodyMedium = bodyMedium.change(),
    bodySmall = bodySmall.change(),
    labelLarge = labelLarge.change(),
    labelMedium = labelMedium.change(),
    labelSmall = labelSmall.change(),
    displayLargeEmphasized = displayLargeEmphasized.change(),
    displayMediumEmphasized = displayMediumEmphasized.change(),
    displaySmallEmphasized = displaySmallEmphasized.change(),
    headlineLargeEmphasized = headlineLargeEmphasized.change(),
    headlineMediumEmphasized = headlineMediumEmphasized.change(),
    headlineSmallEmphasized = headlineSmallEmphasized.change(),
    titleLargeEmphasized = titleLargeEmphasized.change(),
    titleMediumEmphasized = titleMediumEmphasized.change(),
    titleSmallEmphasized = titleSmallEmphasized.change(),
    bodyLargeEmphasized = bodyLargeEmphasized.change(),
    bodyMediumEmphasized = bodyMediumEmphasized.change(),
    bodySmallEmphasized = bodySmallEmphasized.change(),
    labelLargeEmphasized = labelLargeEmphasized.change(),
    labelMediumEmphasized = labelMediumEmphasized.change(),
    labelSmallEmphasized = labelSmallEmphasized.change()
  )
}

/**
 * One weight and style of the app font: loaded by [XgramFonts] (its cache, the variations already set), so no
 * variation settings of its own. Families are kept by [XgramFontFamilies], so each instance lives as long as the app.
 */
private class AppFont(
  val font: Int,
  val opsz: Float,
  override val weight: FontWeight,
  override val style: FontStyle
) : AndroidFont(FontLoadingStrategy.Blocking, AppFontLoader, FontVariation.Settings()) {
  override fun equals(other: Any?): Boolean =
    other is AppFont && other.font == font && other.opsz == opsz && other.weight == weight && other.style == style

  override fun hashCode(): Int = ((font * 31 + opsz.hashCode()) * 31 + weight.hashCode()) * 31 + style.hashCode()

  override fun toString(): String = "AppFont(font=$font, opsz=$opsz, weight=$weight, style=$style)"
}

private class OwnFont(val family: XgramOwnFonts.Family, override val weight: FontWeight) :
  AndroidFont(FontLoadingStrategy.Blocking, OwnFontLoader, FontVariation.Settings()) {
  override val style: FontStyle = FontStyle.Normal

  override fun equals(other: Any?): Boolean = other is OwnFont && other.family === family && other.weight == weight

  override fun hashCode(): Int = family.id.hashCode() * 31 + weight.hashCode()
}

private class RobotoFont(override val weight: FontWeight, override val style: FontStyle) :
  AndroidFont(FontLoadingStrategy.Blocking, RobotoFontLoader, FontVariation.Settings()) {
  override fun equals(other: Any?): Boolean = other is RobotoFont && other.weight == weight && other.style == style

  override fun hashCode(): Int = weight.hashCode() * 31 + style.hashCode()
}

private object RobotoFontLoader : AndroidFont.TypefaceLoader {
  override fun loadBlocking(context: Context, font: AndroidFont): android.graphics.Typeface =
    Fonts.getBuiltinRoboto(font.weight.weight, font.style == FontStyle.Italic)

  override suspend fun awaitLoad(context: Context, font: AndroidFont): android.graphics.Typeface = loadBlocking(context, font)
}

private object OwnFontLoader : AndroidFont.TypefaceLoader {
  override fun loadBlocking(context: Context, font: AndroidFont): android.graphics.Typeface? =
    XgramOwnFonts.typeface((font as OwnFont).family, font.weight.weight, false)

  override suspend fun awaitLoad(context: Context, font: AndroidFont): android.graphics.Typeface =
    loadBlocking(context, font) ?: android.graphics.Typeface.DEFAULT
}

private object AppFontLoader : AndroidFont.TypefaceLoader {
  override fun loadBlocking(context: Context, font: AndroidFont): android.graphics.Typeface? {
    val f = font as AppFont
    return XgramFonts.typeface(f.font, f.weight.weight, f.style == FontStyle.Italic, f.opsz)
  }

  // Not called for Blocking fonts; the platform default rather than nothing, should it ever be
  override suspend fun awaitLoad(context: Context, font: AndroidFont): android.graphics.Typeface =
    loadBlocking(context, font) ?: android.graphics.Typeface.DEFAULT
}
