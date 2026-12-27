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
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fahadali.xgram.XgramSettings
import com.fahadali.xgram.appearance.XgramExpressive
import com.fahadali.xgram.compose.LocalXgramHost
import com.fahadali.xgram.compose.ui.s
import com.fahadali.xgram.compose.ui.tgxIcon
import com.fahadali.xgram.layout.XgramWindow
import org.thunderdog.challegram.R

internal val LARGE_SCREEN_PREVIEW = 232.dp
/** Between the two panes. */
private val GAP = 9.dp

/**
 * An unfolded phone with the chat list and a chat, as the switches of the page make them: one or two panes and how wide,
 * the handle between them, the rail and its names, how wide messages are, a photo dragged into the chat. Beside it, for
 * foldables, the phone half open as a book and as a laptop.
 */
@Composable
internal fun LargeScreenPreview() {
  LocalXgramHost.current.version // read: it follows every switch
  val settings = XgramSettings.instance()
  val scheme = MaterialTheme.colorScheme
  val isTwo = settings.twoPaneLayout()
  Row(
    Modifier
      .fillMaxWidth()
      .height(LARGE_SCREEN_PREVIEW)
      .clip(RoundedCornerShape(28.dp))
      .background(scheme.surface)
      .border(1.dp, scheme.outlineVariant, RoundedCornerShape(28.dp)) // on a black page it has the page's color
      .padding(14.dp)
      .clearAndSetSemantics { contentDescription = s(R.string.XgramLargeScreenPreview) },
    horizontalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    Unfolded(
      isTwo = isTwo, isEven = settings.paneSplitEvenly(), hasHandle = settings.paneResizable() && !settings.paneSplitEvenly(),
      hasRail = isTwo && settings.navRail() && XgramExpressive.isEnabled(), hasNames = settings.navRailNames(), isNarrow = settings.limitMessageWidth(),
      isDragging = settings.dragDrop(), Modifier.weight(1f).fillMaxHeight()
    )
    if (XgramWindow.isPostureSupported()) {
      Column(Modifier.width(78.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HalfOpen(isTwo && settings.foldHingeSplit(), Modifier.weight(1f)) { on, page, line, first, second -> book(on, page, line, first, second) }
        HalfOpen(settings.foldTabletop(), Modifier.weight(1f)) { on, page, line, first, second -> laptop(on, page, line, first, second) }
      }
    }
  }
}

@Composable
private fun Unfolded(isTwo: Boolean, isEven: Boolean, hasHandle: Boolean, hasRail: Boolean, hasNames: Boolean, isNarrow: Boolean, isDragging: Boolean, modifier: Modifier) {
  val scheme = MaterialTheme.colorScheme
  val motion = MaterialTheme.motionScheme
  val spatial = motion.defaultSpatialSpec<Float>()
  val two by animateFloatAsState(if (isTwo) 1f else 0f, spatial, label = "xgramTwo")
  val rail by animateDpAsState(if (!hasRail) 0.dp else if (hasNames) 34.dp else 28.dp, motion.defaultSpatialSpec(), label = "xgramRail")
  val names by animateFloatAsState(if (hasNames) 1f else 0f, spatial, label = "xgramNames")
  val handle by animateFloatAsState(if (isTwo && hasHandle) 1f else 0f, spatial, label = "xgramHandle")
  val message by animateFloatAsState(if (isNarrow) .62f else .92f, spatial, label = "xgramMessage")
  val drag by animateFloatAsState(if (isDragging) 1f else 0f, spatial, label = "xgramDrag")
  val hasFold = XgramWindow.isPostureSupported()
  val frame = RoundedCornerShape(22.dp)
  BoxWithConstraints(modifier.clip(frame).background(scheme.surfaceContainerHighest).border(3.dp, scheme.outline, frame).padding(9.dp)) {
    // Split evenly is half the whole screen each, so the panes meet at the fold: the list is narrower by the rail beside it
    val room = (maxWidth - rail.coerceAtLeast(0.dp)).coerceAtLeast(1.dp)
    val even = ((maxWidth / 2 - rail.coerceAtLeast(0.dp) - GAP / 2) / (room - GAP)).coerceIn(.2f, .5f)
    val list by animateFloatAsState(if (isEven) even else .38f, spatial, label = "xgramList")
    if (hasFold) {
      Box(Modifier.align(Alignment.Center).width(1.5.dp).fillMaxHeight().background(scheme.outline.copy(alpha = .55f)))
    }
    Row(Modifier.fillMaxSize()) {
      // The rail: Chats picked, two more under it
      Column(
        Modifier.width(rail.coerceAtLeast(0.dp)).fillMaxHeight().padding(top = 6.dp, end = 6.dp).graphicsLayer { alpha = (rail.value / 28f).coerceIn(0f, 1f) },
        verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally
      ) {
        for (i in 0 until 3) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(22.dp, 16.dp).background(if (i == 0) scheme.secondaryContainer else Color.Transparent, CircleShape), contentAlignment = Alignment.Center) {
              Box(Modifier.size(7.dp).background(if (i == 0) scheme.onSecondaryContainer else scheme.onSurfaceVariant, CircleShape))
            }
            Box(Modifier.padding(top = (3f * names.coerceIn(0f, 1f)).dp).size(18.dp, (3f * names.coerceIn(0f, 1f)).dp).background(scheme.onSurfaceVariant.copy(alpha = .6f), CircleShape))
          }
        }
      }
      // The chat list; alone it has all the room
      Column(
        Modifier.weight((1f - two.coerceIn(0f, 1f) * (1f - list)).coerceAtLeast(.05f)).fillMaxHeight().clip(RoundedCornerShape(12.dp)).background(scheme.surface).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
      ) {
        for (i in 0 until 5) {
          Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(20.dp).background(if (i % 2 == 0) scheme.primaryContainer else scheme.tertiaryContainer, CircleShape))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Line(.55f + .1f * (i % 3), scheme.onSurface.copy(alpha = .75f), 4.dp)
              Line(.95f - .12f * (i % 2), scheme.onSurfaceVariant.copy(alpha = .45f), 3.dp)
            }
          }
        }
      }
      if (two > .02f) {
        Box(Modifier.width(GAP * two.coerceIn(0f, 1f)).fillMaxHeight(), contentAlignment = Alignment.Center) {
          Box(Modifier.size(4.dp, (30f * handle.coerceAtLeast(0f)).dp).background(scheme.primary, CircleShape))
        }
        Box(Modifier.weight((two * (1f - list)).coerceAtLeast(.01f)).fillMaxHeight().clip(RoundedCornerShape(12.dp)).background(scheme.surface)) {
          Column(Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Message(message * .8f, false)
            Message(message, true)
            Message(message * .65f, false)
            Spacer(Modifier.weight(1f))
            Box(Modifier.fillMaxWidth().height(16.dp).background(scheme.surfaceContainerHighest, CircleShape))
          }
          // A photo on its way into the chat
          val size = 34.dp
          Box(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 32.dp).size(size).graphicsLayer {
              val shown = drag.coerceAtLeast(0f)
              scaleX = shown
              scaleY = shown
              alpha = shown.coerceAtMost(1f)
              rotationZ = -8f * shown
              translationX = 14.dp.toPx() * (1f - shown)
            }.background(scheme.tertiaryContainer, RoundedCornerShape(10.dp)).border(2.dp, scheme.tertiary, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
          ) { Icon(tgxIcon(R.drawable.baseline_image_24), contentDescription = null, tint = scheme.onTertiaryContainer, modifier = Modifier.size(18.dp)) }
        }
      }
    }
  }
}

@Composable
private fun Line(part: Float, color: Color, height: Dp) {
  Box(Modifier.fillMaxWidth(part.coerceIn(.05f, 1f)).height(height).background(color, CircleShape))
}

@Composable
private fun Message(part: Float, isMine: Boolean) {
  val scheme = MaterialTheme.colorScheme
  Box(Modifier.fillMaxWidth(), contentAlignment = if (isMine) Alignment.CenterEnd else Alignment.CenterStart) {
    Box(Modifier.fillMaxWidth(part.coerceIn(.05f, 1f)).height(17.dp).background(if (isMine) scheme.primary else scheme.surfaceContainerHighest, RoundedCornerShape(8.dp)))
  }
}

/** The phone half open; [draw] gets how far it is on, 0 to 1: the app keeps to the two halves. */
@Composable
private fun HalfOpen(isOn: Boolean, modifier: Modifier, draw: DrawScope.(on: Float, page: Color, line: Color, first: Color, second: Color) -> Unit) {
  val scheme = MaterialTheme.colorScheme
  val motion = MaterialTheme.motionScheme
  val on by animateFloatAsState(if (isOn) 1f else 0f, motion.defaultSpatialSpec(), label = "xgramPosture")
  // The same phone as the large one: its frame and its colors. What is off is only paler: these are pictures, not buttons
  val line by animateColorAsState(scheme.outline.copy(alpha = if (isOn) 1f else .5f), motion.defaultEffectsSpec(), label = "xgramPostureLine")
  val first by animateColorAsState(if (isOn) scheme.primary else scheme.outlineVariant, motion.defaultEffectsSpec(), label = "xgramPostureFirst")
  Canvas(Modifier.fillMaxWidth().then(modifier).padding(horizontal = 4.dp, vertical = 6.dp)) {
    draw(on.coerceIn(0f, 1f), scheme.surfaceContainerHighest, line, first, scheme.tertiary)
  }
}

private fun DrawScope.panel(a: Offset, b: Offset, c: Offset, d: Offset, page: Color, line: Color) {
  val path = Path().apply {
    moveTo(a.x, a.y)
    lineTo(b.x, b.y)
    lineTo(c.x, c.y)
    lineTo(d.x, d.y)
    close()
  }
  val round = PathEffect.cornerPathEffect(7.dp.toPx())
  drawPath(path, page, style = Fill)
  drawPath(path, line, style = Stroke(3.dp.toPx(), join = StrokeJoin.Round, cap = StrokeCap.Round, pathEffect = round))
}

/** Upright, the fold in the middle: the chat list on one half and the chat on the other, or one picture over both. */
private fun DrawScope.book(on: Float, page: Color, line: Color, first: Color, second: Color) {
  val w = size.width
  val h = size.height
  val tilt = h * .14f
  panel(Offset(w * .06f, tilt), Offset(w / 2f, 0f), Offset(w / 2f, h - tilt), Offset(w * .06f, h), page, line)
  panel(Offset(w / 2f, 0f), Offset(w * .94f, tilt), Offset(w * .94f, h), Offset(w / 2f, h - tilt), page, line)
  val stroke = 4.dp.toPx()
  for (i in 0 until 3) {
    val y = h * (.32f + .17f * i)
    // The list's lines end at the fold; without it they run over it
    drawLine(first, Offset(w * .16f, y + tilt * .5f), Offset(w * (.40f + .18f * (1f - on)), y + tilt * .15f * on), stroke, StrokeCap.Round)
    drawLine(second.copy(alpha = on), Offset(w * .60f, y + tilt * .15f), Offset(w * (.72f + .06f * (i % 2)), y + tilt * .4f), stroke, StrokeCap.Round)
  }
}

/** Lying like a laptop: the video on the upper half and its buttons on the lower one, or the video over both. */
private fun DrawScope.laptop(on: Float, page: Color, line: Color, first: Color, second: Color) {
  val w = size.width
  val h = size.height
  val fold = h * .56f
  val inset = w * .12f
  panel(Offset(inset, 0f), Offset(w - inset, 0f), Offset(w - inset, fold), Offset(inset, fold), page, line)
  panel(Offset(inset, fold), Offset(w - inset, fold), Offset(w, h), Offset(0f, h), page, line)
  // The play triangle: in the middle of the upper half, or on the fold
  val c = Offset(w / 2f, fold * (.5f + .5f * (1f - on)))
  val r = h * .13f
  drawPath(Path().apply {
    moveTo(c.x - r * .7f, c.y - r)
    lineTo(c.x + r, c.y)
    lineTo(c.x - r * .7f, c.y + r)
    close()
  }, lerp(second, first, on))
  val y = fold + (h - fold) * .55f
  for (i in -1..1) {
    drawCircle(second.copy(alpha = on), 3.5.dp.toPx() * (if (i == 0) 1.3f else 1f), Offset(w / 2f + i * w * .2f, y))
  }
}
