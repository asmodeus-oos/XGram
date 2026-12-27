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

import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.fahadali.xgram.XgramApp
import com.fahadali.xgram.XgramComposeBridge
import com.fahadali.xgram.XgramHaptics
import com.fahadali.xgram.XgramSettings
import com.fahadali.xgram.XgramUi
import com.fahadali.xgram.appearance.XgramAppSize
import com.fahadali.xgram.appearance.XgramAvatarShapes
import com.fahadali.xgram.appearance.XgramExpressive
import com.fahadali.xgram.appearance.XgramFonts
import com.fahadali.xgram.appearance.XgramIconPack
import com.fahadali.xgram.appearance.XgramLoadingShapes
import com.fahadali.xgram.appearance.XgramPackLook
import com.fahadali.xgram.appearance.XgramOwnFonts
import com.fahadali.xgram.appearance.XgramR5Lists
import com.fahadali.xgram.appicons.XgramAppIcons
import com.fahadali.xgram.compose.ConfirmSpec
import com.fahadali.xgram.compose.LocalXgramHost
import com.fahadali.xgram.compose.XgramComposeHost
import com.fahadali.xgram.compose.theme.XgramFontFamilies
import com.fahadali.xgram.compose.ui.LoadingSample
import com.fahadali.xgram.compose.ui.SettingsPage
import com.fahadali.xgram.compose.ui.XgramLoadingSample
import com.fahadali.xgram.compose.ui.loadingClock
import com.fahadali.xgram.compose.ui.s
import com.fahadali.xgram.compose.ui.settingsRowColors
import com.fahadali.xgram.compose.ui.str
import com.fahadali.xgram.compose.ui.tgxIcon
import com.fahadali.xgram.compose.ui.xgramNoSwipeBack
import kotlin.math.roundToInt
import org.thunderdog.challegram.R
import org.thunderdog.challegram.tool.UI
import org.thunderdog.challegram.ui.SettingsCloudEmojiController
import org.thunderdog.challegram.unsorted.Settings

/**
 * What the app is drawn with from the next start on: the font, its size and the icon pack are read once per process, so
 * each asked for a restart of its own. Here they are picked together, over a piece of the app that shows them, and one
 * restart applies all of it. Nothing is saved before.
 */
private class Picks {
  private val settings = XgramSettings.instance()

  // One of your own that is gone (a restored backup, another phone): the app draws with Google Sans then
  var font by mutableIntStateOf(settings.appFont().let { if (it == XgramFonts.OWN && XgramOwnFonts.find(settings.appFontOwn()) == null) XgramFonts.FLEX else it })
  var ownFont by mutableStateOf(settings.appFontOwn())
  var systemFonts by mutableStateOf(Settings.instance().useSystemFonts())
  var size by mutableIntStateOf(settings.appSize())
  var icons by mutableIntStateOf(XgramIconPack.current())

  private val hasNewFont: Boolean
    get() = font != settings.appFont() || font == XgramFonts.OWN && ownFont != settings.appFontOwn() || font == XgramFonts.SYSTEM && systemFonts != Settings.instance().useSystemFonts()

  val isNew: Boolean
    get() = hasNewFont || size != settings.appSize() || icons != XgramIconPack.current()

  fun apply(host: XgramComposeHost) {
    if (hasNewFont) {
      settings.setAppFontOwn(if (font == XgramFonts.OWN) ownFont else null)
      settings.setAppFont(font)
      if (font == XgramFonts.SYSTEM) Settings.instance().setUseSystemFonts(systemFonts)
    }
    if (size != settings.appSize()) settings.setAppSize(size)
    if (icons != XgramIconPack.current()) XgramIconPack.set(icons)
    val context = host.activity
    UI.post({ XgramApp.restart(context) }, 300)
  }
}

/**
 * Appearance > Text and icons: the font (also one of your own), the size of everything, the icon pack, the emoji, and
 * XGram's own icons on the phone, under a piece of the app that shows what is picked.
 */
@Composable
fun TextIconsPage() {
  val host = LocalXgramHost.current
  val picks = remember { Picks() }
  // Nothing of it is saved yet: asked before it is lost
  val isNew = picks.isNew
  val leave = {
    host.confirm(
      ConfirmSpec(
        title = s(R.string.XgramTextIconsLeave), text = s(R.string.XgramTextIconsLeaveText), confirm = s(R.string.XgramTextIconsApply),
        other = s(R.string.XgramTextIconsDiscard), onOther = {
          host.setBackConsumer(null)
          host.back()
        }
      ) { picks.apply(host) }
    )
  }
  DisposableEffect(isNew) {
    if (isNew) {
      host.setBackConsumer { leave() }
      host.noSwipeBack(picks, NO_SWIPE_ANYWHERE)
    }
    onDispose {
      host.setBackConsumer(null)
      host.noSwipeBack(picks, null)
    }
  }
  SettingsPage(title = str(R.string.XgramTextIcons), overlay = { Apply(picks, host) }, onBack = if (isNew) leave else null, pinnedHeight = PREVIEW_HEIGHT.dp, pinned = { Preview(picks, host) }) {
    val settings = XgramSettings.instance()
    group("font") {
      if (XgramFonts.isAvailable()) {
        custom("font", R.id.btn_xgramFont) { FontRow(it, picks, host) }
        val own = if (picks.font == XgramFonts.OWN) XgramOwnFonts.find(picks.ownFont) else null
        if (own != null && XgramOwnFonts.canRemove(own)) {
          action(R.id.btn_xgramFontRemove, s(R.string.XgramFontRemove, own.name), icon = R.drawable.baseline_delete_24, destructive = true) {
            host.confirm(
              ConfirmSpec(title = s(R.string.XgramFontRemove, own.name), text = s(R.string.XgramFontRemoveInfo), confirm = s(R.string.Delete), destructive = true) {
                XgramOwnFonts.remove(own)
                picks.font = settings.appFont()
                picks.ownFont = settings.appFontOwn()
              }
            )
          }
        }
      }
      if (picks.font == XgramFonts.SYSTEM) {
        // Telegram X's own Roboto, or the font set on the phone
        switch(R.id.btn_systemFonts, XgramR5Lists.label(R.string.UseSystemFonts), checked = picks.systemFonts) { picks.systemFonts = it }
      }
      custom("size", R.id.btn_xgramAppSize) { SizeRow(it, picks) }
    }
    description(if (XgramOwnFonts.isAvailable()) R.string.XgramTextIconsFontInfo else R.string.XgramTextIconsSizeInfo)

    group("icons") {
      custom("pack", R.id.btn_xgramIconPack) { PackRow(it, picks) }
      // Changed at once: with the pack in use now, and with the one picked here once the app has started again
      switch(R.id.btn_xgramMatchIconPack, s(R.string.XgramMatchIconPack), s(R.string.XgramMatchIconPackSub), checked = settings.matchIconPack()) {
        settings.setMatchIconPack(it)
        XgramUi.invalidateAll(host.activity)
      }
      if (XgramExpressive.isEnabled()) {
        custom("loading_shapes", R.id.btn_xgramLoadingShapes) { LoadingRow(it, host) }
        // A bot button's leading emoji as a Material icon: the icon slot is the same either way (XgramBotButtonLabel),
        // so open chats only need a redraw
        switch(R.id.btn_xgramBotButtonIcons, s(R.string.XgramBotButtonIcons), s(R.string.XgramBotButtonIconsSub), checked = settings.botButtonIcons()) {
          settings.setBotButtonIcons(it)
          XgramUi.invalidateAll(host.activity)
        }
      }
      // Telegram X's emoji set picker (with XGram's System set)
      value(R.id.btn_xgramEmojiSet, s(R.string.XgramEmoji), XgramComposeBridge.emojiSetName()) {
        host.open(SettingsCloudEmojiController(host.activity, host.tdlib))
      }
    }

    header(R.string.XgramTextIconsPhone)
    group("phone") {
      custom("appIcon", R.id.btn_xgramAppIcon) { AppIconRow(it, host) }
      // In the status bar, apart from the app icon. New notifications use it
      buttons(
        R.id.btn_xgramNotificationIcon, s(R.string.XgramNotificationIcon),
        listOf(
          s(R.string.XgramNotificationIconXgram) to XgramSettings.NOTIFICATION_ICON_XGRAM,
          s(R.string.XgramNotificationIconTelegramX) to XgramSettings.NOTIFICATION_ICON_TELEGRAM_X
        ),
        selected = settings.notificationIcon()
      ) { settings.setNotificationIcon(it) }
    }
    description(R.string.XgramNotificationIconInfo)
    if (picks.isNew) {
      item("room") { Spacer(Modifier.height(72.dp)) } // the last row isn't under the button
    }
  }
}

/** Comes once something is picked that needs the app to start again. */
@Composable
private fun Apply(picks: Picks, host: XgramComposeHost) {
  val motion = MaterialTheme.motionScheme
  Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
    AnimatedVisibility(
      picks.isNew,
      modifier = Modifier.padding(bottom = 16.dp + with(LocalDensity.current) { host.bottomInset.toDp() }),
      enter = scaleIn(motion.defaultSpatialSpec(), initialScale = .6f) + fadeIn(motion.fastEffectsSpec()),
      exit = scaleOut(motion.fastEffectsSpec(), targetScale = .8f) + fadeOut(motion.fastEffectsSpec())
    ) {
      var isApplied by remember { mutableStateOf(false) }
      ExtendedFloatingActionButton(
        onClick = {
          if (!isApplied) {
            isApplied = true
            picks.apply(host)
          }
        },
        containerColor = MaterialTheme.colorScheme.primary, // over tiles in the usual one
        contentColor = MaterialTheme.colorScheme.onPrimary,
        icon = { Icon(tgxIcon(R.drawable.baseline_replay_24), contentDescription = null) },
        text = { Text(s(R.string.XgramTextIconsApply)) }
      )
    }
  }
}

// The piece of the app

/** Room for the largest App size: two chats and the bar under them. */
private const val PREVIEW_HEIGHT = 276f

/** The family a picked font is previewed in. */
@Composable
private fun familyOf(font: Int, own: String?): FontFamily {
  val family = if (font == XgramFonts.OWN) XgramOwnFonts.find(own) else null // another one once files were added to it
  return remember(font, family) { family?.let { XgramFontFamilies.own(it) } ?: XgramFontFamilies.preview(if (font == XgramFonts.OWN) XgramFonts.FLEX else font) }
}

@Composable
private fun Preview(picks: Picks, host: XgramComposeHost) {
  val scheme = MaterialTheme.colorScheme
  val motion = MaterialTheme.motionScheme
  val density = LocalDensity.current
  // This page is drawn at the size in use: the piece is as much larger or smaller as the app will be
  val scale by animateFloatAsState(picks.size / 100f / XgramAppSize.scale(), motion.defaultSpatialSpec(), label = "xgramPreviewSize")
  val family = familyOf(picks.font, picks.ownFont)
  val pack = picks.icons
  host.version // the switch changes at once
  val matches = XgramSettings.instance().matchIconPack()
  val corners = if (matches) XgramPackLook.avatarOf(pack) else XgramSettings.instance().avatarCorners()
  Box(
    Modifier
      .fillMaxWidth()
      .height(PREVIEW_HEIGHT.dp)
      .clip(RoundedCornerShape(28.dp))
      .background(scheme.surface)
      .border(1.dp, scheme.outlineVariant, RoundedCornerShape(28.dp)) // on a black page it has the page's color
      .clipToBounds()
      .clearAndSetSemantics { contentDescription = s(R.string.XgramTextIconsPreview) }
  ) {
    CompositionLocalProvider(LocalDensity provides Density(density.density * scale.coerceIn(.5f, 2f), density.fontScale)) {
      Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().height(50.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
          PackIcon(pack, R.drawable.xgram_menu_24, scheme.onSurface)
          Text(s(R.string.Chats), color = scheme.onSurface, style = TextStyle(fontFamily = family, fontSize = 22.sp, lineHeight = 28.sp), maxLines = 1, modifier = Modifier.padding(horizontal = 16.dp))
          Box(Modifier.weight(1f)) {
            if (matches) XgramLoadingSample(XgramPackLook.loadingOf(pack), scheme.primary, Modifier.size(28.dp))
          }
          PackIcon(pack, R.drawable.baseline_search_24, scheme.onSurface)
        }
        PreviewChat(1, corners, family, R.string.XgramTextIconsName1, R.string.XgramTextIconsText1, "9:41") {
          Box(Modifier.size(22.dp).background(scheme.primary, CircleShape), contentAlignment = Alignment.Center) {
            Text("2", color = scheme.onPrimary, style = TextStyle(fontFamily = family, fontSize = 12.sp, fontWeight = FontWeight.Medium), maxLines = 1)
          }
        }
        PreviewChat(2, corners, family, R.string.XgramTextIconsName2, R.string.XgramTextIconsText2, "8:05") {
          PackIcon(pack, R.drawable.baseline_notifications_off_24, scheme.onSurfaceVariant, 18.dp)
        }
      }
    }
    CompositionLocalProvider(LocalDensity provides Density(density.density * scale.coerceIn(.5f, 2f), density.fontScale)) {
      Row(
        Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp).background(scheme.surfaceContainerHigh, CircleShape).padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          Modifier.height(38.dp).background(scheme.secondaryContainer, CircleShape).padding(horizontal = 14.dp),
          verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          PackIcon(pack, R.drawable.baseline_chat_bubble_24, scheme.onSecondaryContainer)
          Text(s(R.string.Chats), color = scheme.onSecondaryContainer, style = TextStyle(fontFamily = family, fontSize = 14.sp, fontWeight = FontWeight.Medium), maxLines = 1)
        }
        intArrayOf(R.drawable.outline_notifications_24, R.drawable.baseline_settings_24, R.drawable.baseline_person_24).forEach {
          Box(Modifier.size(44.dp, 38.dp), contentAlignment = Alignment.Center) { PackIcon(pack, it, scheme.onSurfaceVariant) }
        }
      }
    }
  }
}

@Composable
private fun PackIcon(pack: Int, @DrawableRes icon: Int, tint: Color, size: Dp = 24.dp) {
  val res = remember(pack, icon) { XgramIconPack.iconIn(pack, icon) }
  Icon(painterResource(res), contentDescription = null, tint = tint, modifier = Modifier.size(size))
}

@Composable
private fun PreviewChat(id: Int, corners: Int, family: FontFamily, name: Int, text: Int, time: String, end: @Composable () -> Unit) {
  val scheme = MaterialTheme.colorScheme
  Row(Modifier.fillMaxWidth().height(62.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
    val container = if (id == 1) scheme.primaryContainer else scheme.tertiaryContainer
    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
      AvatarShape(id, corners, container)
      val middle = XgramAvatarShapes.middle(XgramAvatarShapes.indexOf(corners, id.toLong())).takeIf { XgramAvatarShapes.isShape(corners) } ?: 0f
      Text(
        s(name).take(1), color = if (id == 1) scheme.onPrimaryContainer else scheme.onTertiaryContainer, style = TextStyle(fontFamily = family, fontSize = 18.sp, fontWeight = FontWeight.Medium),
        modifier = Modifier.padding(end = 96.dp * middle, bottom = 96.dp * middle)
      )
    }
    Column(Modifier.weight(1f).padding(start = 14.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(s(name), color = scheme.onSurface, style = TextStyle(fontFamily = family, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Text(time, color = scheme.onSurfaceVariant, style = TextStyle(fontFamily = family, fontSize = 12.sp), maxLines = 1)
      }
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(s(text), color = scheme.onSurfaceVariant, style = TextStyle(fontFamily = family, fontSize = 15.sp, lineHeight = 20.sp), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 8.dp))
        end()
      }
    }
  }
}

/** An avatar in the shape that is set (Chat style > Avatars), or in the icon pack's. */
@Composable
private fun AvatarShape(id: Int, corners: Int, color: Color) {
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

// Rows of tiles

/** A title with what is picked, and tiles to pick from under it. */
@Composable
private fun TileRow(id: Int, shapes: ListItemShapes, title: String, value: String, tiles: @Composable () -> Unit) {
  Column(Modifier.fillMaxWidth().clip(shapes.shape).background(settingsRowColors(id).containerColor).padding(vertical = 14.dp)) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
      Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
      Text(value, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
    }
    tiles()
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Tile(isPicked: Boolean, name: String, role: Role = Role.RadioButton, onPick: () -> Unit, content: @Composable ColumnScope.(Color) -> Unit) {
  val scheme = MaterialTheme.colorScheme
  val motion = MaterialTheme.motionScheme
  val source = remember { MutableInteractionSource() }
  val pressed by source.collectIsPressedAsState()
  val corner by animateDpAsState(if (pressed) 12.dp else if (isPicked) 28.dp else 18.dp, motion.fastSpatialSpec(), label = "xgramTileCorner")
  val container by animateColorAsState(if (isPicked) scheme.primaryContainer else scheme.surfaceContainerHigh, motion.fastEffectsSpec(), label = "xgramTile")
  val color by animateColorAsState(if (isPicked) scheme.onPrimaryContainer else scheme.onSurfaceVariant, motion.fastEffectsSpec(), label = "xgramTileContent")
  val view = LocalView.current
  Column(
    Modifier
      .width(92.dp)
      .clip(RoundedCornerShape(corner.coerceAtLeast(0.dp)))
      .background(container)
      .selectable(isPicked, source, ripple(), role = role) {
        XgramHaptics.segmentTick(view)
        onPick()
      }
      .padding(vertical = 12.dp),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Box(Modifier.height(52.dp), contentAlignment = Alignment.Center) {
      Column(horizontalAlignment = Alignment.CenterHorizontally) { content(color) }
    }
    Text(name, style = MaterialTheme.typography.labelMedium, color = color, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 6.dp, top = 6.dp, end = 6.dp))
  }
}

@Composable
private fun Tiles(first: Int, state: LazyListState = rememberLazyListState((first - 1).coerceAtLeast(0)), content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
  LazyRow(
    Modifier.fillMaxWidth().padding(top = 12.dp).xgramNoSwipeBack().selectableGroup(), state,
    contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), content = content
  )
}

@Composable
private fun FontRow(shapes: ListItemShapes, picks: Picks, host: XgramComposeHost) {
  var version by remember { mutableIntStateOf(0) } // a font was added
  val own = remember(version, picks.font, picks.ownFont) { XgramOwnFonts.all() }
  val fonts = listOf(XgramFonts.FLEX, XgramFonts.ROUNDED, XgramFonts.SYSTEM)
  val name = if (picks.font == XgramFonts.OWN) XgramOwnFonts.find(picks.ownFont)?.name ?: "" else XgramFonts.name(picks.font)
  TileRow(R.id.btn_xgramFont, shapes, s(R.string.XgramFont), name) {
    val first = remember { if (picks.font == XgramFonts.OWN) fonts.size + own.indexOfFirst { it.id == picks.ownFont } else fonts.indexOf(picks.font) }
    val state = rememberLazyListState((first - 1).coerceAtLeast(0))
    LaunchedEffect(version) {
      val added = own.indexOfFirst { it.id == picks.ownFont }
      if (version > 0 && added >= 0) state.animateScrollToItem((fonts.size + added - 1).coerceAtLeast(0)) // to the one that was added
    }
    Tiles(first, state) {
      items(fonts.size, key = { fonts[it] }) { i ->
        val name = if (fonts[i] == XgramFonts.FLEX) s(R.string.XgramFontTileFlex) else if (fonts[i] == XgramFonts.ROUNDED) s(R.string.XgramFontTileRounded) else XgramFonts.name(fonts[i])
        Tile(picks.font == fonts[i], name, onPick = {
          picks.font = fonts[i]
          host.changed()
        }) { Sample(familyOf(fonts[i], null), it) }
      }
      items(own.size, key = { own[it].id }) { i ->
        Tile(picks.font == XgramFonts.OWN && picks.ownFont == own[i].id, own[i].name, onPick = {
          picks.ownFont = own[i].id
          picks.font = XgramFonts.OWN
          host.changed()
        }) { Sample(familyOf(XgramFonts.OWN, own[i].id), it) }
      }
      if (XgramOwnFonts.isAvailable()) {
        item("add") {
          Tile(false, s(R.string.XgramFontAdd), Role.Button, onPick = {
            XgramOwnFonts.pick(host.activity) { added ->
              version++
              if (added.isNotEmpty()) {
                picks.ownFont = added[0].id // shown right away
                picks.font = XgramFonts.OWN
                UI.showToast(XgramOwnFonts.addedText(added), Toast.LENGTH_SHORT)
              }
              host.changed()
            }
          }) { Icon(tgxIcon(R.drawable.baseline_add_24), contentDescription = null, tint = it, modifier = Modifier.size(28.dp)) }
        }
      }
    }
  }
}

/** App size, with its value where the other rows have theirs. The piece of the app above follows the finger. */
@Composable
private fun SizeRow(shapes: ListItemShapes, picks: Picks) {
  val view = LocalView.current
  val sizes = XgramAppSize.SIZES
  TileRow(R.id.btn_xgramAppSize, shapes, s(R.string.XgramAppSize), XgramAppSize.name(picks.size)) {
    var position by remember(picks.size) { mutableFloatStateOf(sizes.indexOf(picks.size).coerceAtLeast(0).toFloat()) }
    Slider(
      value = position,
      onValueChange = {
        val index = it.roundToInt().coerceIn(0, sizes.size - 1)
        position = it
        if (sizes[index] != picks.size) {
          XgramHaptics.segmentTick(view)
          picks.size = sizes[index]
        }
      },
      valueRange = 0f..(sizes.size - 1).toFloat(),
      steps = sizes.size - 2,
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 4.dp).xgramNoSwipeBack()
        .semantics { contentDescription = s(R.string.XgramAppSize); stateDescription = XgramAppSize.name(picks.size) }
    )
  }
}

@Composable
private fun Sample(family: FontFamily, color: Color) {
  Text("Aa", color = color, style = TextStyle(fontFamily = family, fontSize = 30.sp, lineHeight = 36.sp), maxLines = 1)
}

@Composable
private fun PackRow(shapes: ListItemShapes, picks: Picks) {
  val packs = XgramIconPack.PACKS
  TileRow(R.id.btn_xgramIconPack, shapes, s(R.string.XgramIconPack), s(XgramIconPack.name(picks.icons))) {
    Tiles(remember { packs.indexOf(picks.icons) }) {
      items(packs.size, key = { packs[it] }) { i ->
        Tile(picks.icons == packs[i], s(XgramIconPack.name(packs[i])), onPick = { picks.icons = packs[i] }) { color ->
          PACK_SAMPLE.toList().chunked(2).forEach { pair ->
            Row(Modifier.padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              pair.forEach { PackIcon(packs[i], it, color, 22.dp) }
            }
          }
        }
      }
    }
  }
}

private val PACK_SAMPLE = intArrayOf(R.drawable.baseline_chat_bubble_24, R.drawable.baseline_settings_24, R.drawable.baseline_camera_alt_24, R.drawable.baseline_notifications_24)

/** What you see while something loads: the icon pack's own shape, or one picked here. Changed at once. */
@Composable
private fun LoadingRow(shapes: ListItemShapes, host: XgramComposeHost) {
  host.version // Match the icon pack changes it too
  val current = XgramLoadingShapes.current()
  val time = loadingClock()
  TileRow(R.id.btn_xgramLoadingShapes, shapes, s(R.string.XgramLoadingShapes), s(XgramLoadingShapes.name(current))) {
    Tiles(remember { current }) {
      items(XgramLoadingShapes.count(), key = { it }) { set ->
        Tile(current == set, s(XgramLoadingShapes.name(set)), onPick = {
          XgramSettings.instance().setLoadingShapes(set)
          host.changed()
        }) { color -> LoadingSample(set, if (current == set) color else MaterialTheme.colorScheme.primary, time) }
      }
    }
  }
}

/** XGram's icon on the home screen: changed at once, no restart. */
@Composable
private fun AppIconRow(shapes: ListItemShapes, host: XgramComposeHost) {
  val context = LocalContext.current
  val icons = XgramAppIcons.ICONS
  var current by remember { mutableStateOf(XgramAppIcons.current(host.activity)) }
  val px = with(LocalDensity.current) { 48.dp.roundToPx() }
  TileRow(R.id.btn_xgramAppIcon, shapes, s(R.string.XgramAppIcon), s(current.nameRes)) {
    Tiles(remember { icons.indexOf(current) }) {
      items(icons.size, key = { icons[it].id }) { i ->
        val icon = icons[i]
        Tile(current === icon, s(icon.nameRes), onPick = {
          if (current !== icon) {
            try {
              XgramAppIcons.apply(host.activity, icon)
              current = icon
              UI.showToast(R.string.XgramAppIconChanged, Toast.LENGTH_LONG)
            } catch (t: Throwable) {
              UI.showToast(R.string.XgramAppIconFailed, Toast.LENGTH_SHORT)
            }
          }
        }) {
          val bitmap = remember(px) { ContextCompat.getDrawable(context, icon.iconRes)?.toBitmap(px, px)?.asImageBitmap() }
          if (bitmap != null) {
            Image(bitmap, contentDescription = null, modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)))
          }
        }
      }
    }
  }
}
