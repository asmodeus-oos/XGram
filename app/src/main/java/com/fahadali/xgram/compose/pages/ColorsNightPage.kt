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
import com.fahadali.xgram.appearance.XgramAmoled
import com.fahadali.xgram.appearance.XgramExpressive
import com.fahadali.xgram.appearance.XgramMaterialYou
import com.fahadali.xgram.appearance.XgramThemesController
import com.fahadali.xgram.compose.LocalXgramHost
import com.fahadali.xgram.compose.XgramComposeHost
import com.fahadali.xgram.compose.ui.GroupScope
import com.fahadali.xgram.compose.ui.SettingsPage
import com.fahadali.xgram.compose.ui.s
import com.fahadali.xgram.compose.ui.str
import org.thunderdog.challegram.R
import org.thunderdog.challegram.ui.SettingsThemeController

/**
 * Appearance > Colors and night mode: where the colors come from (with Expressive design), the themes, and what night mode
 * looks like and when it comes.
 */
@Composable
fun ColorsNightPage() {
  val host = LocalXgramHost.current
  // Material You rebuilds the themes: a loading indicator stands in for its switch until that is done.
  var materialYouBusy by remember { mutableStateOf(false) }
  // More colors: its dialog is open
  var moreColors by remember { mutableStateOf(false) }
  SettingsPage(title = str(R.string.XgramColorsNight)) {
    // Values from Telegram X, worked out once per build of the page, not while rows are drawn.
    val themeName = XgramComposeBridge.currentThemeName()
    if (XgramExpressive.isEnabled()) {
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
