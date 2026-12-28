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
package com.fahadali.xgram.chats;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.fahadali.xgram.XgramSettings;

import org.drinkless.tdlib.TdApi;
import org.thunderdog.challegram.Log;
import org.thunderdog.challegram.R;
import org.thunderdog.challegram.core.Background;
import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.data.TGMessage;
import org.thunderdog.challegram.navigation.ViewController;
import org.thunderdog.challegram.tool.UI;
import org.thunderdog.challegram.unsorted.AppContext;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import tgx.td.Td;

/** {@link XgramUrdu} in the app: the chip above the message box, and "In other letters" in a message's menu. */
public final class XgramUrduText {
  private XgramUrduText () { }

  private static volatile @Nullable XgramUrdu urdu;
  private static boolean isLoading;

  /** The words are read once, in the background: null until then, and {@code onLoaded} is called (main thread). */
  private static @Nullable XgramUrdu get (@Nullable Runnable onLoaded) {
    final XgramUrdu loaded = urdu;
    if (loaded == null && !isLoading) {
      isLoading = true;
      Background.instance().post(() -> {
        try {
          urdu = new XgramUrdu(new InputStreamReader(AppContext.get().getAssets().open("xgram_roman_urdu.txt"), StandardCharsets.UTF_8));
        } catch (Throwable t) {
          Log.w("XGram: the list of Urdu words can't be read", t);
        }
        UI.post(() -> {
          isLoading = false;
          if (onLoaded != null && urdu != null) {
            onLoaded.run();
          }
        });
      });
    }
    return loaded;
  }

  public static boolean isOn () {
    return XgramSettings.instance().urduToUrdu() || XgramSettings.instance().urduToRoman();
  }

  /** What is typed in the other letters, for the chip above the message box. */
  public static @Nullable XgramQuickResults.Result suggest (@NonNull TdApi.FormattedText typed, Runnable onLoaded) {
    final XgramSettings settings = XgramSettings.instance();
    if (!isOn() || Td.isEmpty(typed) || typed.entities != null && typed.entities.length > 0) {
      return null; // (a mention, a custom emoji or bold words would be lost)
    }
    final String text = typed.text.trim();
    final XgramUrdu urdu = text.isEmpty() ? null : get(onLoaded);
    final String result = urdu != null ? urdu.convert(text, settings.urduToUrdu(), settings.urduToRoman()) : null;
    return result != null ? new XgramQuickResults.Result(XgramQuickResults.KIND_URDU, text, result.replace('\n', ' '), result) : null;
  }

  private static @Nullable String textOf (TGMessage message) {
    final TdApi.FormattedText text = Td.textOrCaption(message.getMessage().content);
    return Td.isEmpty(text) ? null : text.text;
  }

  /** Whether the message is in Urdu, in either letters. */
  public static boolean canChange (TGMessage message) {
    if (!isOn()) {
      return false;
    }
    final String text = textOf(message);
    final XgramUrdu urdu = text != null ? get(null) : null;
    return urdu != null && urdu.convert(text, true, true) != null;
  }

  public static void show (ViewController<?> c, TGMessage message) {
    final String text = textOf(message);
    final XgramUrdu urdu = text != null ? get(null) : null;
    final String result = urdu != null ? urdu.convert(text, true, true) : null;
    if (result == null) {
      UI.showToast(R.string.XgramUrduNothing, android.widget.Toast.LENGTH_SHORT);
      return;
    }
    final char first = text.trim().charAt(0);
    XgramAiTools.showText(c, Lang.getString(Character.UnicodeScript.of(first) == Character.UnicodeScript.ARABIC ? R.string.XgramUrduRomanTitle : R.string.XgramUrduHeader), result);
  }

  /** Roman Urdu in Urdu's letters, whatever the settings say; null when it is something else. */
  static @Nullable String inUrdu (String text) {
    final XgramUrdu urdu = get(null);
    return urdu != null ? urdu.convert(text, true, false) : null;
  }

  /** Reads the words before the first message's menu needs them. */
  public static void prepare () {
    if (isOn() || XgramSettings.instance().readAloud()) {
      get(null);
    }
  }
}
