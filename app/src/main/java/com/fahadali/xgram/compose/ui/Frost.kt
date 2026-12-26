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

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.toSize
import com.fahadali.xgram.appearance.XgramFrost
import com.fahadali.xgram.editor.surfaceOver

/**
 * Frosted bars on a page that is all Compose: what lies under its floating parts ([frostSource], a list) is kept as a
 * picture while it is drawn, and [frosted] shows it blurred through a part above it. The blur and the colors are
 * [XgramFrost]'s, as everywhere else; that one looks at whole views, and here everything is in one.
 */
internal class FrostPage(val picture: GraphicsLayer) : XgramFrost.Backdrop {
  var at = Offset.Zero
  var density = Density(1f)
  var direction = LayoutDirection.Ltr
  private val scope = CanvasDrawScope()

  override fun drawBackdrop(c: android.graphics.Canvas) {
    if (picture.isReleased || picture.size == IntSize.Zero) {
      return
    }
    val save = c.save()
    c.translate(at.x, at.y)
    scope.draw(density, direction, Canvas(c), picture.size.toSize()) { drawLayer(picture) }
    c.restoreToCount(save)
  }
}

/** Null while Frosted bars are off: the parts are solid then, and nothing is kept. */
@Composable
internal fun rememberFrostPage(): FrostPage? {
  val picture = rememberGraphicsLayer()
  val page = remember(picture) { FrostPage(picture) }
  return if (XgramFrost.on(LocalView.current.context)) page else null
}

/** This is what shines through; [color]: the page's own, where this draws nothing. */
internal fun Modifier.frostSource(page: FrostPage?, color: Color): Modifier =
  if (page == null) this else onGloballyPositioned { page.at = it.positionInRoot() }.drawWithContent {
    page.density = Density(density, fontScale)
    page.direction = layoutDirection
    page.picture.record {
      drawRect(color)
      this@drawWithContent.drawContent()
    }
    drawLayer(page.picture)
  }

/** A background for a part that floats over [page]'s source: glass with a coat of [color], or solid [color]. */
@Composable
internal fun Modifier.frosted(page: FrostPage?, shape: Shape, color: Color): Modifier =
  if (page == null) background(color, shape) else surfaceOver(page, shape, color)
