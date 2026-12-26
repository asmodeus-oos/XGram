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

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.fahadali.xgram.XgramComposeBridge
import com.fahadali.xgram.XgramSettingDeps
import com.fahadali.xgram.XgramSettings
import com.fahadali.xgram.XgramUi
import com.fahadali.xgram.appearance.XgramAmoled
import com.fahadali.xgram.appearance.XgramAppSize
import com.fahadali.xgram.appearance.XgramExpressive
import com.fahadali.xgram.appearance.XgramFestive
import com.fahadali.xgram.appearance.XgramFonts
import com.fahadali.xgram.appearance.XgramFrost
import com.fahadali.xgram.appearance.XgramIconPack
import com.fahadali.xgram.appearance.XgramIconPacksController
import com.fahadali.xgram.appearance.XgramMaterialYou
import com.fahadali.xgram.appearance.XgramR5Lists
import com.fahadali.xgram.appearance.XgramThemesController
import com.fahadali.xgram.appicons.XgramAppIcons
import com.fahadali.xgram.appicons.XgramAppIconsController
import com.fahadali.xgram.compose.ChoiceSpec
import com.fahadali.xgram.compose.ConfirmSpec
import com.fahadali.xgram.compose.LocalXgramHost
import com.fahadali.xgram.compose.XgramChatStylePanel
import com.fahadali.xgram.compose.XgramComposeHost
import com.fahadali.xgram.compose.XgramPage
import com.fahadali.xgram.compose.chatStyle
import com.fahadali.xgram.compose.theme.XgramFontFamilies
import com.fahadali.xgram.compose.ui.GroupScope
import com.fahadali.xgram.compose.ui.PageScope
import com.fahadali.xgram.compose.ui.SettingsPage
import com.fahadali.xgram.compose.ui.s
import com.fahadali.xgram.compose.ui.str
import org.thunderdog.challegram.R
import org.thunderdog.challegram.ui.SettingsCloudEmojiController
import org.thunderdog.challegram.ui.SettingsThemeController
import org.thunderdog.challegram.unsorted.Settings

/**
 * Appearance: Expressive design (and Telegram X's pages in Compose), motion, haptics and menus, the colors, text and
 * icons, messages and avatars, then the page for large screens. Rows a look can't use are left out, not greyed: Colors
 * and Pure black are Expressive design's, Themes and Material You the classic look's.
 */
@Composable
fun AppearancePage() {
  val host = LocalXgramHost.current
  // Material You rebuilds the themes: a loading indicator stands in for its switch until that is done.
  var materialYouBusy by remember { mutableStateOf(false) }
  // Colors > More colors: its dialog is open
  var moreColors by remember { mutableStateOf(false) }
  SettingsPage(title = str(R.string.XgramAppearance)) {
    val settings = XgramSettings.instance()
    // Values from Telegram X, worked out once per build of the page, not while rows are drawn.
    val themeName = XgramComposeBridge.currentThemeName()
    val expressiveOn = XgramExpressive.isEnabled()

    expressive(host)

    // Reduce motion: Telegram X's (it was in Advanced); the animations read it as they start. Above Haptic feedback, whose
    // note is under the group.
    // Haptic feedback: every haptic of the app (XgramHaptics), on any Android version, so outside Expressive's group.
    // Saved before the row's own toggle haptic (SwitchRow), so turning it on is felt and turning it off isn't.
    group {
      switch(R.id.btn_reduceMotion, XgramR5Lists.label(R.string.ReduceMotion), checked = Settings.instance().needReduceMotion()) {
        Settings.instance().setReduceMotion(it)
        XgramUi.invalidateAll(host.activity) // the chat list's snow next to this page starts or stops
      }
      switch(R.id.btn_xgramHaptics, s(R.string.XgramHaptics), s(R.string.XgramHapticsSub), checked = settings.hapticFeedback()) {
        settings.setHapticFeedback(it)
      }
    }
    description(R.string.XgramHapticsInfo)
    if (expressiveOn) {
      group {
        custom("loading_shapes", R.id.btn_xgramLoadingShapes) { shapes -> com.fahadali.xgram.compose.ui.LoadingShapesRow(shapes) }
      }
      description(R.string.XgramLoadingShapesInfo)
    }

    // Holiday look (XgramFestive), from 1 December to 7 January: one switch for snow, the hat and the colors, which are
    // listed only while any is on; from 1 January the same switches are New Year's. The chat list and the bar next to this
    // page (two panes) change at once.
    if (XgramFestive.isSeason()) {
      val festive = XgramFestive.anyOn()
      group {
        switch(R.id.btn_xgramHoliday, s(R.string.XgramHoliday), s(R.string.XgramHolidaySub), checked = festive) {
          XgramFestive.setAll(host.controller, it)
        }
        if (festive) {
          switch(R.id.btn_xgramSnow, s(XgramFestive.showerName()), s(XgramFestive.showerInfo()), checked = settings.snow()) {
            settings.setSnow(it)
            XgramUi.invalidateAll(host.activity)
          }
          switch(R.id.btn_xgramSantaHat, s(XgramFestive.hatName()), s(XgramFestive.hatInfo()), checked = settings.santaHat()) {
            settings.setSantaHat(it)
            XgramUi.invalidateAll(host.activity)
          }
          if (expressiveOn) {
            switch(R.id.btn_xgramChristmasColors, s(XgramFestive.colorsName()), s(XgramFestive.colorsInfo()), checked = XgramFestive.christmasColors()) {
              XgramFestive.setChristmasColors(host.controller, it)
            }
          } else {
            link(R.id.btn_xgramChristmasThemes, s(XgramFestive.themesName()), s(R.string.XgramChristmasThemesSub)) {
              host.open(XgramThemesController(host.activity, host.tdlib))
            }
          }
        }
      }
      if (festive) {
        description(XgramFestive.showerNote())
      }
    }

    // Menus: Telegram X's bottom sheets, or simple menus as a card next to what was tapped (XgramCompactMenu)
    group {
      buttons(
        R.id.btn_xgramMenuStyle, s(R.string.XgramMenuStyle),
        listOf(
          s(R.string.XgramMenuStyleSheets) to XgramSettings.MENU_STYLE_SHEETS,
          s(R.string.XgramMenuStyleCompact) to XgramSettings.MENU_STYLE_COMPACT
        ),
        selected = settings.menuStyle()
      ) {
        settings.setMenuStyle(it)
      }
    }
    description(R.string.XgramMenuStyleInfo)
    // The buttons at the top of long menus, and More for what is rarely needed
    group {
      switch(R.id.btn_xgramShortMenus, s(R.string.XgramShortMenus), s(R.string.XgramShortMenusSub), checked = settings.shortMenus()) {
        settings.setShortMenus(it)
      }
    }
    description(R.string.XgramShortMenusInfo)

    header(R.string.XgramColors)
    if (expressiveOn) {
      // Expressive design's colors: the wallpaper's or a picked one (AppearanceColors.kt)
      colorSource(host) { moreColors = true }
      group {
        nightMode(host, R.string.XgramThemesNightMode)
        if (XgramAmoled.isAvailable()) {
          // Black Material You surfaces in night mode; the whole app (this page too) repaints at once.
          switch(
            R.id.btn_xgramPureBlack, s(R.string.XgramPureBlack), s(R.string.XgramPureBlackSub),
            checked = XgramAmoled.savedStyle() == XgramAmoled.STYLE_PURE_BLACK
          ) {
            XgramAmoled.setStyle(if (it) XgramAmoled.STYLE_PURE_BLACK else XgramAmoled.STYLE_DEFAULT)
            host.themeChanged()
          }
          // Telegram X's Night Blue backgrounds instead (turning one on turns the other off)
          switch(
            R.id.btn_xgramNightBlue, s(R.string.XgramNightBlue), s(R.string.XgramNightBlueSub),
            checked = XgramAmoled.savedStyle() == XgramAmoled.STYLE_NIGHT_BLUE
          ) {
            XgramAmoled.setStyle(if (it) XgramAmoled.STYLE_NIGHT_BLUE else XgramAmoled.STYLE_DEFAULT)
            host.themeChanged()
          }
        }
      }
      description(R.string.XgramThemeExpressiveInfo)
      if (XgramFrost.isAvailable()) {
        // The bars and menus of the page next to this one (two panes) change at once
        group {
          switch(R.id.btn_xgramFrostedBars, s(R.string.XgramFrostedBars), s(R.string.XgramFrostedBarsSub), checked = settings.frostedBars()) {
            settings.setFrostedBars(it)
            XgramUi.invalidateAll(host.activity)
          }
        }
        description(R.string.XgramFrostedBarsInfo)
      }
    } else if (XgramMaterialYou.isAvailable()) {
      group {
        themes(host, themeName)
        nightMode(host, R.string.XgramAutoNightMode)
        switch(
          R.id.btn_xgramMaterialYou, s(R.string.XgramMaterialYou), s(R.string.XgramMaterialYouSub),
          checked = XgramMaterialYou.isEnabled(), busy = materialYouBusy
        ) {
          materialYouBusy = true
          XgramMaterialYou.toggle(host.controller) {
            materialYouBusy = false
            if (!host.controller.isDestroyed) {
              host.changed()
              host.themeChanged()
            }
          }
        }
      }
      description(R.string.XgramMaterialYouInfo)
    } else {
      group {
        themes(host, themeName)
        nightMode(host, R.string.XgramAutoNightMode)
      }
    }

    header(R.string.XgramHeaderMessagesAvatars)
    group {
      // The wallpaper and what messages look like, over a chat that shows it: one page (XgramChatStylePanel)
      link(R.id.btn_xgramChatLook, s(R.string.XgramChatStyle), s(R.string.XgramChatStyleSub)) {
        host.open(chatStyle(host.activity, host.tdlib, XgramChatStylePanel.WALLPAPER))
      }
      // The font, the size, the icons: the same, over a piece of the app
      link(R.id.btn_xgramTextIcons, s(R.string.XgramTextIcons), s(R.string.XgramTextIconsSub)) { host.openPage(XgramPage.TEXT_ICONS) }
      if (!expressiveOn) {
        switch(
          R.id.btn_xgramBubblesChats, s(R.string.XgramBubblesChats),
          checked = host.tdlib.settings().chatStyle() == org.thunderdog.challegram.theme.ThemeManager.CHAT_STYLE_BUBBLES
        ) {
          host.tdlib.settings().setChatStyle(
            if (it) org.thunderdog.challegram.theme.ThemeManager.CHAT_STYLE_BUBBLES else org.thunderdog.challegram.theme.ThemeManager.CHAT_STYLE_MODERN
          )
        }
        switch(
          R.id.btn_xgramBubblesChannels, s(R.string.XgramBubblesChannels),
          checked = !host.tdlib.settings().forcePlainModeInChannels()
        ) {
          host.tdlib.settings().setForcePlainModeInChannels(!it)
        }
        // How a message shows its time (they were on Chats and messages › Details)
        switch(R.id.btn_xgramShowSeconds, s(R.string.XgramShowSeconds), s(R.string.XgramShowSecondsSub), checked = settings.showSeconds()) {
          settings.setShowSeconds(it)
        }
        switch(R.id.btn_xgramHideMediaTime, s(R.string.XgramHideMediaTime), s(R.string.XgramHideMediaTimeSub), checked = settings.hideMediaTime()) {
          settings.setHideMediaTime(it)
          XgramUi.invalidateAll(host.activity)
        }
        switch(R.id.btn_xgramPlainTimeBottom, s(R.string.XgramPlainTimeBottom), s(R.string.XgramPlainTimeBottomSub), checked = settings.plainTimeAtBottom()) {
          settings.setPlainTimeAtBottom(it)
        }
        custom("avatar_shape", R.id.btn_xgramAvatarCorners) { shapes ->
          com.fahadali.xgram.compose.ui.AvatarShapeRow(shapes) {
            settings.setAvatarCorners(it)
            // Redraw every avatar on screen now (lists only redraw rows when scrolled otherwise).
            XgramUi.invalidateAll(host.activity)
          }
        }
      }
    }

    // Two panes, the fold, drag and drop: mostly for tablets and unfolded phones, so a page of their own
    group {
      link(
        R.id.btn_xgramLargeScreens, s(R.string.XgramLargeScreens), s(R.string.XgramLargeScreensSummary),
        icon = R.drawable.baseline_devices_other_24
      ) {
        host.openPage(XgramPage.LARGE_SCREENS)
      }
    }
  }
  if (moreColors) {
    XgramMoreColorsDialog { moreColors = false }
  }
}

/** The classic look's themes (with Expressive design, its colors are Material You's whatever the theme: not shown). */
private fun GroupScope.themes(host: XgramComposeHost, name: String) {
  value(R.id.btn_xgramThemes, s(R.string.XgramThemes), name) {
    host.open(XgramThemesController(host.activity, host.tdlib))
  }
}

/**
 * Telegram X's Themes page: the color theme and Auto night mode (the side menu has the night mode switch). [title]: the
 * classic look has Themes next to it, so only Night mode there.
 */
private fun GroupScope.nightMode(host: XgramComposeHost, @StringRes title: Int) {
  val mode = s(XgramSettingDeps.autoNightModeName())
  value(R.id.btn_xgramAutoNightMode, s(title), if (title == R.string.XgramThemesNightMode) s(R.string.XgramThemesNightModeIs, mode) else mode) {
    host.open(SettingsThemeController(host.activity, host.tdlib))
  }
}

/**
 * Expressive design (Android 13+), the page's first group: turning it off restarts the app with the classic pages. With
 * it, Telegram X's own pages in Compose.
 */
private fun PageScope.expressive(host: XgramComposeHost) {
  if (!XgramExpressive.isAvailable()) {
    return
  }
  group {
    switch(R.id.btn_xgramExpressive, s(R.string.XgramExpressive), s(R.string.XgramExpressiveSub), checked = XgramExpressive.isEnabled()) {
      host.confirm(
        ConfirmSpec(
          title = s(R.string.XgramExpressive),
          text = s(R.string.XgramExpressiveInfo),
          confirm = s(R.string.AppUpdateRestart)
        ) {
          XgramExpressive.setEnabled(host.controller, !XgramExpressive.isEnabled())
        }
      )
    }
  }
  // Without it, Colors isn't on the page: the note says custom colors come with it
  description(if (XgramExpressive.isEnabled()) R.string.XgramExpressiveNote else R.string.XgramExpressiveNoteClassic)
  if (XgramExpressive.isEnabled() && !XgramSettings.instance().classicSettingsLayout()) {
    // The main Settings page: its sections as a list or as cards (XgramSettingsHome)
    group {
      buttons(
        R.id.btn_xgramSettingsHome, s(R.string.XgramSettingsHome),
        listOf(
          s(R.string.XgramSettingsHomeList) to XgramSettings.SETTINGS_HOME_LIST,
          s(R.string.XgramSettingsHomeCards) to XgramSettings.SETTINGS_HOME_CARDS
        ),
        selected = XgramSettings.instance().settingsHome()
      ) {
        XgramSettings.instance().setSettingsHome(it)
      }
    }
    description(R.string.XgramSettingsHomeInfo)
  }
}
