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
package com.fahadali.xgram.camera;

import android.content.Context;
import android.os.Build;

import org.thunderdog.challegram.config.Config;
import org.thunderdog.challegram.core.Background;
import org.thunderdog.challegram.player.RecordAudioVideoController;
import org.thunderdog.challegram.unsorted.Settings;

/** What the settings say about Wide angle in round videos (Media, links and camera); XgramRoundCamera does it. */
public final class XgramRoundWide {
  private XgramRoundWide () { }

  /** Reads the phone's cameras ahead, where nobody waits for it. */
  public static void prepare (Context context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && Config.ROUND_VIDEOS_RECORD_SUPPORTED) {
      final Context appContext = context.getApplicationContext();
      Background.instance().post(() -> XgramRoundLenses.get(appContext));
    }
  }

  /** A camera of this phone can show more in a round video than it does by itself. */
  public static boolean isSupported (Context context) {
    return isSupported(context, true) || isSupported(context, false);
  }

  /** Only in HQ round videos, which are off: the usual ones already show all that the phone's cameras see. */
  public static boolean needsHq (Context context) {
    return !Settings.instance().needHqRoundVideos() && !isSupported(context, false);
  }

  private static boolean isSupported (Context context, boolean isHq) {
    return Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && Config.ROUND_VIDEOS_RECORD_SUPPORTED &&
      XgramRoundCamera.canShowMore(context, RecordAudioVideoController.xgramRoundResolution(isHq));
  }
}
