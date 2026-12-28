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
package com.fahadali.xgram.compose.ui

import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.fahadali.xgram.XgramSettings
import com.fahadali.xgram.appearance.XgramAvatarShapes
import com.fahadali.xgram.appearance.XgramBubbleShape
import com.fahadali.xgram.compose.LocalXgramHost
import org.thunderdog.challegram.R

// The pictures at the top of settings pages (SettingsPage's pinned): a piece of the app as the page's settings make it, in
// the user's own colors, font and shapes. A tap on a part of it points at the setting that part is from.

/**
 * A picture's rows have fixed heights: with a bigger system font its text grows only a little, or it would be cut off.
 * Nothing is lost with it, the rows of the page say the same in the size that is set.
 */
@Composable
internal fun PictureText(content: @Composable () -> Unit) {
  val now = LocalDensity.current
  val density = remember(now.density, now.fontScale) { Density(now.density, now.fontScale.coerceAtMost(1.1f)) }
  CompositionLocalProvider(LocalDensity provides density, content = content)
}

/** The piece of the app: a card with the page's own background inside. TalkBack reads the rows, not the picture. */
@Composable
internal fun Picture(height: Dp, description: String, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
  val scheme = MaterialTheme.colorScheme
  val shape = RoundedCornerShape(28.dp)
  Box(
    modifier
      .fillMaxWidth()
      .height(height)
      .clip(shape)
      .background(scheme.surface)
      .border(1.dp, scheme.outlineVariant, shape) // on a black page it has the page's color
      .clearAndSetSemantics { contentDescription = description }
  ) {
    PictureText { content() }
  }
}

/**
 * Read in every part of a picture that draws from the settings, also in the content of an animation: Compose skips a part
 * whose parameters stayed the same, and it would keep the old choice.
 */
@Composable
internal fun settingsVersion(): Int = LocalXgramHost.current.version

/** This part of a picture is from the setting [id] (its row [key], when several share the id): a tap scrolls to its row, which pulses. 0: from none here. */
@Composable
internal fun Modifier.from(id: Int, shape: Shape = RoundedCornerShape(12.dp), key: String? = null): Modifier {
  val pointAt = LocalPointAt.current
  if (id == 0) return clip(shape)
  return clip(shape).clickable { pointAt(id, key) }
}

/** What a small chat is drawn on. */
@Composable
internal fun chatBrush(): Brush {
  val scheme = MaterialTheme.colorScheme
  return Brush.linearGradient(listOf(lerp(scheme.primaryContainer, scheme.surface, .25f), lerp(scheme.secondaryContainer, scheme.surface, .35f), lerp(scheme.tertiaryContainer, scheme.surface, .45f)))
}

/** A bubble with the corners that are set (Chat style > Bubbles). */
internal fun bubbleShape(): Shape = BubbleShape(XgramBubbleShape.radius().let { if (it < 0f) 18f else it.coerceAtMost(20f) }, XgramBubbleShape.smooth())

private data class BubbleShape(private val radius: Float, private val smooth: Float) : Shape {
  override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
    val corner = radius * density.density
    val path = android.graphics.Path()
    XgramBubbleShape.build(path, RectF(0f, 0f, size.width, size.height), corner, corner, corner, corner, smooth, XgramBubbleShape.NO_TAIL)
    return Outline.Generic(path.asComposePath())
  }
}

/** An avatar in the shape that is set (Chat style > Avatars), or in the icon pack's. */
@Composable
internal fun AvatarShape(id: Int, corners: Int, color: Color) {
  val path = remember { Path() }
  val rect = remember { RectF() }
  val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG) }
  Canvas(Modifier.fillMaxSize()) {
    paint.color = color.toArgb()
    drawIntoCanvas {
      rect.set(0f, 0f, size.width, size.height)
      if (XgramAvatarShapes.isShape(corners)) {
        XgramAvatarShapes.drawSample(it.nativeCanvas, XgramAvatarShapes.indexOf(corners, id.toLong()), rect, path, paint)
      } else {
        val radius = size.width / 2f * (if (corners < 0) 1f else corners / 100f)
        it.nativeCanvas.drawRoundRect(rect, radius, radius, paint)
      }
    }
  }
}

/** A part of a picture that comes and goes with a switch: it makes room and grows, then the other way round. */
@Composable
internal fun Appear(isShown: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
  val motion = MaterialTheme.motionScheme
  AnimatedVisibility(
    isShown, modifier, enter = expandVertically(motion.defaultSpatialSpec()) + scaleIn(motion.defaultSpatialSpec()) + fadeIn(motion.fastEffectsSpec()),
    exit = shrinkVertically(motion.fastSpatialSpec()) + scaleOut(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec())
  ) { content() }
}

/** What the photo and the video show: the sun over the hills, in the app's colors. */
@Composable
internal fun Lake(modifier: Modifier) {
  val scheme = MaterialTheme.colorScheme
  // At night too the sun is the bright part and the hills are the dark one
  val isNight = scheme.surface.luminance() < .5f
  val near = if (isNight) scheme.onPrimary else scheme.primary
  val far = lerp(near, scheme.primaryContainer, if (isNight) .8f else .45f)
  Canvas(modifier.background(Brush.verticalGradient(listOf(scheme.primaryContainer, scheme.tertiaryContainer)))) {
    val w = size.width
    val h = size.height
    drawCircle(if (isNight) scheme.onSurface else scheme.surface, h * .17f, Offset(w * .72f, h * .32f))
    fun hill(color: Color, start: Float, top: Float, peak: Float, end: Float) = drawPath(androidx.compose.ui.graphics.Path().apply {
      moveTo(0f, h * start)
      cubicTo(w * (peak - .18f), h * top, w * (peak + .12f), h * top, w, h * end)
      lineTo(w, h)
      lineTo(0f, h)
      close()
    }, color)
    hill(far, .62f, .3f, .32f, .78f)
    hill(near, .86f, .56f, .74f, .66f)
  }
}

/** The person of the small chats. */
@Composable
internal fun PersonAvatar(size: Dp) {
  settingsVersion()
  val scheme = MaterialTheme.colorScheme
  Box(Modifier.size(size), contentAlignment = Alignment.Center) {
    AvatarShape(1, XgramSettings.instance().avatarCorners(), scheme.primaryContainer)
    Text(s(R.string.XgramTextIconsName1).take(1), style = MaterialTheme.typography.titleMedium, color = scheme.onPrimaryContainer, maxLines = 1)
  }
}
