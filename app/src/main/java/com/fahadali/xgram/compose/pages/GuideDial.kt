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

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.fahadali.xgram.appearance.XgramMotion
import com.fahadali.xgram.chats.XgramScheduleTimes
import com.fahadali.xgram.compose.LocalXgramHost
import com.fahadali.xgram.compose.ui.s
import com.fahadali.xgram.compose.ui.tgxIcon
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.thunderdog.challegram.R
import kotlin.math.min
import kotlin.math.roundToInt

/** The time the finger stops at: tomorrow morning. */
private const val PICKED = 4

/** How far from the button the finger goes along the ring (dp): inside it, so that the times stay in sight. */
private const val FINGER_AT = 88f

/**
 * Know XGram's picture of the schedule dial: a message box in the corner of a chat, a finger that holds Send and slides,
 * the app's own dial that opens under it, and the message with its time. Again and again while the step is there; with
 * Reduce motion it stands still, open at a time.
 */
@Composable
internal fun GuideDialScene(playing: Boolean, container: Color, modifier: Modifier) {
  val host = LocalXgramHost.current
  val dial = remember { XgramScheduleTimes.newDial(host.controller) { } } ?: return
  val cs = MaterialTheme.colorScheme
  val density = LocalDensity.current
  val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
  var redraw by remember { mutableIntStateOf(0) }
  val touch = remember { Animatable(0f) } // the finger is down
  val out = remember { Animatable(0f) } // 0: on the button, 1: beside the ring
  val at = remember { Animatable(0f) } // the time it points at
  val sent = remember { Animatable(0f) }
  DisposableEffect(dial) { onDispose { dial.stopDemo() } }

  BoxWithConstraints(modifier.clip(RoundedCornerShape(28.dp)).background(container).clearAndSetSemantics { }) {
    val width = constraints.maxWidth
    val height = constraints.maxHeight
    val scale = min(1f, min((maxWidth - 44.dp) / 318.dp, (maxHeight - 46.dp) / 184.dp))
    val button = 40.dp * scale
    val inset = with(density) { (14.dp + button / 2).toPx() }

    LaunchedEffect(playing, width, height, rtl) {
      dial.startDemo(width, height, if (rtl) inset else width - inset, height - inset, scale) { redraw++ }
      touch.snapTo(0f)
      sent.snapTo(0f)
      if (XgramMotion.reduce()) {
        dial.openDemo()
        dial.pointDemo(PICKED)
        return@LaunchedEffect
      }
      while (playing) {
        out.snapTo(0f)
        at.snapTo(0f)
        delay(600)
        touch.animateTo(1f, tween(180))
        delay(450)
        dial.openDemo()
        out.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
        dial.pointDemo(0)
        delay(350)
        at.animateTo(PICKED.toFloat(), tween(2200, easing = FastOutSlowInEasing)) { dial.pointDemo(value.roundToInt()) }
        delay(900)
        dial.close()
        launch { touch.animateTo(0f, tween(180)) }
        sent.animateTo(1f, spring(.7f, 420f))
        dial.pointDemo(-1)
        delay(2000)
        sent.animateTo(0f, tween(200))
      }
    }

    // The message box, and the message once it is on its way
    val message = s(R.string.XgramGuideDialMessage)
    Box(
      Modifier.align(Alignment.BottomStart).padding(start = 14.dp, end = 22.dp + button, bottom = 14.dp).fillMaxWidth().height(button)
        .clip(CircleShape).background(cs.surface).padding(horizontal = 16.dp),
      contentAlignment = Alignment.CenterStart
    ) {
      val style = MaterialTheme.typography.bodyLarge
      Text(message, style = style, color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.graphicsLayer { alpha = 1f - sent.value.coerceIn(0f, 1f) })
      Text(s(R.string.Message), style = style, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.graphicsLayer { alpha = sent.value.coerceIn(0f, 1f) })
    }
    Column(
      Modifier.align(Alignment.BottomEnd).padding(start = 32.dp, end = 14.dp, bottom = 24.dp + button)
        .graphicsLayer {
          alpha = sent.value.coerceIn(0f, 1f)
          scaleX = .7f + .3f * sent.value
          scaleY = scaleX
          transformOrigin = TransformOrigin(if (rtl) 0f else 1f, 1f)
        }
        .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomEnd = 6.dp, bottomStart = 20.dp)).background(cs.primary)
        .padding(horizontal = 16.dp, vertical = 10.dp),
      horizontalAlignment = Alignment.End
    ) {
      val time = remember(dial) { dial.option(PICKED) }
      Text(message, style = MaterialTheme.typography.titleMedium, color = cs.onPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
      Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
        Icon(tgxIcon(R.drawable.baseline_schedule_24), contentDescription = null, tint = cs.onPrimary, modifier = Modifier.size(14.dp))
        Text("${time.title} ${time.subtitle}", style = MaterialTheme.typography.labelMedium, color = cs.onPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
    }
    Box(
      Modifier.align(Alignment.BottomEnd).padding(14.dp).size(button)
        .graphicsLayer {
          scaleX = 1f - .1f * touch.value * (1f - out.value)
          scaleY = scaleX
        }
        .clip(CircleShape).background(cs.primary),
      contentAlignment = Alignment.Center
    ) {
      Icon(tgxIcon(R.drawable.deproko_baseline_send_24), contentDescription = null, tint = cs.onPrimary, modifier = Modifier.size(24.dp * scale))
    }

    // The dial draws itself, the finger goes over it
    Canvas(Modifier.fillMaxSize()) {
      if (redraw < 0) return@Canvas // read here: the dial moved, draw it again
      drawIntoCanvas { dial.draw(it.nativeCanvas) }
      val down = touch.value
      if (down > 0f) {
        val center = Offset(dial.demoX(at.value, FINGER_AT * out.value), dial.demoY(at.value, FINGER_AT * out.value))
        val radius = 17.dp.toPx() * (1.4f - .4f * down)
        drawCircle(cs.onSurface.copy(alpha = .2f * down), radius, center)
        drawCircle(cs.onSurface.copy(alpha = .5f * down), radius, center, style = Stroke(1.5.dp.toPx()))
      }
    }
  }
}
