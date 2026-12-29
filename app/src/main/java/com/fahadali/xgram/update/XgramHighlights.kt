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
package com.fahadali.xgram.update

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.fahadali.xgram.XgramSettingsController
import com.fahadali.xgram.activity.XgramActivity
import com.fahadali.xgram.compose.XgramSettingsPages
import com.fahadali.xgram.guide.XgramFeatureList
import com.fahadali.xgram.later.XgramLaterController
import org.thunderdog.challegram.BuildConfig
import org.thunderdog.challegram.R
import org.thunderdog.challegram.navigation.ViewController
import org.thunderdog.challegram.unsorted.Settings

/**
 * XGram's own big features, as the update screen's highlights show them ([XgramUpdateScreen]): an icon, a line on
 * what each does and where Try it takes you. A line of the notes' Highlights section that names one ("Undo send: …")
 * gets its icon and, in the welcome, its Try it. Settings → XGram → What's new opens them the same way.
 */
enum class XgramFeature(@DrawableRes val icon: Int, @StringRes val title: Int, @StringRes val info: Int) {
  ACTIVITY(R.drawable.baseline_notifications_24, R.string.XgramActivity, R.string.XgramWelcomeActivityInfo),
  UNDO_SEND(R.drawable.baseline_undo_24, R.string.XgramUndoSend, R.string.XgramWelcomeUndoSendInfo),
  CHECK_IN(R.drawable.baseline_location_on_24, R.string.XgramCheckIn, R.string.XgramWelcomeCheckInInfo),
  LATER(R.drawable.baseline_watch_later_24, R.string.XgramLater, R.string.XgramWelcomeLaterInfo),
  SETTINGS(R.drawable.baseline_settings_24, R.string.XgramWnSettings, R.string.XgramWnSettingsText),
  CHAT_STYLE(R.drawable.baseline_palette_24, R.string.XgramWnChatStyle, R.string.XgramWnChatStyleText),
  AVATAR_SHAPE(R.drawable.baseline_person_24, R.string.XgramWnShapes, R.string.XgramWnShapesText),
  CHAT_SWIPE(R.drawable.baseline_archive_24, R.string.XgramWnSwipe, R.string.XgramWnSwipeText),
  GUIDE(R.drawable.baseline_explore_24, R.string.XgramWnGuide, R.string.XgramWnGuideText),
  LIVE(R.drawable.baseline_visibility_24, R.string.XgramWnLive, R.string.XgramWnLiveText),
  GESTURES(R.drawable.baseline_gesture_24, R.string.XgramWnGestures, R.string.XgramWnGesturesText),
  NIGHT(R.drawable.baseline_brightness_2_24, R.string.XgramWnNight, R.string.XgramWnNightText),
  FONTS(R.drawable.baseline_format_text_24, R.string.XgramWnFonts, R.string.XgramWnFontsText),
  HIDDEN_FINGER(R.drawable.baseline_eye_off_24, R.string.XgramWnFinger, R.string.XgramWnFingerText),
  FLOATING_BOX(R.drawable.baseline_chat_bubble_24, R.string.XgramFloatingBox, R.string.XgramFloatingBoxSub),
  FAVORITE_CHATS(R.drawable.baseline_star_24, R.string.XgramFavoriteChats, R.string.XgramWnFavoritesText),
  VOICE_HQ(R.drawable.baseline_mic_24, R.string.XgramVoiceHq, R.string.XgramVoiceHqSub),
  READ_ALOUD(R.drawable.baseline_volume_up_24, R.string.XgramReadAloudSetting, R.string.XgramReadAloudSettingSub),
  VOICE_TEXT(R.drawable.baseline_mic_24, R.string.XgramWnOffline, R.string.XgramWnOfflineText),
  BUBBLES(R.drawable.baseline_palette_24, R.string.XgramBubbleShape, R.string.XgramWnOutlineText),
  PDF(R.drawable.baseline_description_24, R.string.XgramAllMedia14, R.string.XgramAllMedia14Text);

  /**
   * Try it, from [from]: Activity (its tab when the navigation bar has one; its switch in Activity and reminders while
   * it is off), Undo send's delay in Message box and sending (off until one is picked), Check In's part of Activity
   * and reminders (it starts from a chat's ⋮ menu), the Later page.
   */
  fun open(from: ViewController<*>) {
    val tdlib = from.tdlib()
    if (from.isDestroyed || tdlib == null) {
      return
    }
    val context = from.context()
    when (this) {
      ACTIVITY -> if (XgramActivity.isOn()) {
        XgramActivity.open(from)
      } else {
        from.navigateTo(XgramSettingsPages.open(context, tdlib, XgramSettingsController.SECTION_ACTIVITY, R.id.btn_xgramActivityShow))
      }
      UNDO_SEND -> from.navigateTo(XgramSettingsPages.open(context, tdlib, XgramSettingsController.SECTION_MESSAGE_BOX, R.id.btn_xgramUndoSend))
      CHECK_IN -> from.navigateTo(XgramSettingsPages.open(context, tdlib, XgramSettingsController.SECTION_CHECK_IN, R.id.btn_xgramCheckInTimer))
      LATER -> from.navigateTo(XgramLaterController(context, tdlib))
      SETTINGS -> XgramFeatureList.open(from, "SettingsHome")
      CHAT_STYLE -> XgramFeatureList.open(from, "x:look/wallpaper")
      AVATAR_SHAPE -> XgramFeatureList.open(from, "x:look/avatarShape,AvatarCorners")
      CHAT_SWIPE -> XgramFeatureList.open(from, "ChatSwipe")
      GUIDE -> XgramFeatureList.open(from, "@GUIDE")
      LIVE -> XgramFeatureList.open(from, "ChatListView")
      GESTURES -> XgramFeatureList.open(from, "SwipeLeft")
      NIGHT -> XgramFeatureList.open(from, "AutoNightMode")
      FONTS -> XgramFeatureList.open(from, "FontAdd,Font")
      HIDDEN_FINGER -> XgramFeatureList.open(from, "privacy/hiddenChatsFinger")
      FLOATING_BOX -> XgramFeatureList.open(from, "FloatingBox")
      FAVORITE_CHATS -> XgramFeatureList.open(from, "FavoriteChats")
      VOICE_HQ -> XgramFeatureList.open(from, "ui/voiceHq")
      READ_ALOUD -> XgramFeatureList.open(from, "ui/readAloud")
      VOICE_TEXT -> XgramFeatureList.open(from, "SpeechLanguages,Speech")
      BUBBLES -> XgramFeatureList.open(from, "x:look/bubbleShape")
      PDF -> XgramFeatureList.open(from, "ui/pdf")
    }
  }

  companion object {
    private val CHECK_IN_NAME = Regex("\\bcheck[ -]?in\\b")

    /** The feature a highlight's name is about ("Undo Send", "Check-in", "Later (snooze and reminders)"), or null. */
    fun of(name: String): XgramFeature? {
      val words = name.lowercase()
      return when {
        words.contains("activity") -> ACTIVITY
        words.contains("undo") || words.contains("unsend") -> UNDO_SEND
        CHECK_IN_NAME.containsMatchIn(words) -> CHECK_IN
        words == "later" || words.startsWith("later ") -> LATER
        words == "chat style" -> CHAT_STYLE
        words == "know xgram" -> GUIDE
        else -> null
      }
    }
  }
}

/**
 * When the welcome after an update shows ([XgramUpdateScreen.welcomeIfNeeded]): once per version, never after a fresh
 * install. The highlights built into the app ([BUILT_IN]) show in the first welcome after they changed (with the
 * installed build's notes under them); later versions show no welcome until [HIGHLIGHTS_VERSION] is raised, so the
 * update card's notes are not repeated after every build. Local state, not in backups.
 */
internal object XgramWelcome {
  /** The version whose welcome was shown (or skipped: a version with no new [BUILT_IN] set). */
  private const val KEY_CODE = "xgram_welcome_code"

  /** The [BUILT_IN] set the user has seen. */
  private const val KEY_HIGHLIGHTS = "xgram_welcome_highlights"

  /** Raise when [BUILT_IN] changes, so the next update shows the new set once. */
  private const val HIGHLIGHTS_VERSION = 5

  /** 0.32.0's highlights, the welcome's carousel: the same in both designs. */
  val BUILT_IN: List<XgramFeature>
    get() = listOf(XgramFeature.VOICE_TEXT, XgramFeature.BUBBLES, XgramFeature.PDF, XgramFeature.VOICE_HQ, XgramFeature.FAVORITE_CHATS)

  private val pmc
    get() = Settings.instance().pmc()

  /**
   * Whether this version's welcome is still to come: for everyone, an update from any earlier build (Stable or CI, which
   * kept no record) and a fresh install alike (there it introduces XGram's big features, once logged in).
   */
  fun isDue(): Boolean = pmc.getInt(KEY_CODE, 0) < BuildConfig.ORIGINAL_VERSION_CODE

  /** Whether this version's welcome shows [BUILT_IN] (with Try it); when false there is no welcome to show. */
  fun builtInDue(): Boolean = pmc.getInt(KEY_HIGHLIGHTS, 0) < HIGHLIGHTS_VERSION

  /** This version's welcome was shown ([builtIn]: with [BUILT_IN]), or there is none to show ([builtIn] false). */
  fun done(builtIn: Boolean) {
    pmc.putInt(KEY_CODE, BuildConfig.ORIGINAL_VERSION_CODE)
    if (builtIn) {
      pmc.putInt(KEY_HIGHLIGHTS, HIGHLIGHTS_VERSION)
    }
  }

}
