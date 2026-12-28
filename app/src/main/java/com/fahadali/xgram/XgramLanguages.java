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
package com.fahadali.xgram;

import java.util.Map;
import java.util.Locale;
import java.util.HashMap;
import android.os.Build;
import android.content.res.Resources;
import android.content.res.Configuration;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.drinkless.tdlib.TdApi;
import org.thunderdog.challegram.core.Lang;

import java.util.ArrayList;
import java.util.List;

/**
 * Languages Telegram's servers don't have for Telegram X: XGram brings all of their texts, Telegram X's own too, in
 * assets/xgram_lang ({@link XgramTranslations}). Now Urdu. For TDLib it is a local language (its id starts with X) that holds
 * only its name; every text comes from the file, and what the file doesn't have is the built-in English.
 */
public final class XgramLanguages {
  private XgramLanguages () { }

  /** As Telegram X names a language made on the phone (SettingsLanguageController.createNewLanguage). */
  public static final String URDU = "XurX-android-x-local";

  public static boolean isOwn (@Nullable String languagePackId) {
    return URDU.equals(languagePackId);
  }

  /** In the list it is a language like the others: official, not a beta, not one the user added. */
  private static TdApi.LanguagePackInfo urdu () {
    return new TdApi.LanguagePackInfo(URDU, null, "Urdu", "\u0627\u0631\u062F\u0648", "ur", true, true, false, false, 0, 0, 0, null);
  }

  /** XGram's language when it is the phone's first one: Telegram's servers can't suggest it. Null: it isn't. */
  public static @Nullable TdApi.LanguagePackInfo suggested () {
    final Configuration phone = Resources.getSystem().getConfiguration();
    final Locale first = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N ? phone.getLocales().get(0) : phone.locale;
    return first != null && "ur".equals(first.getLanguage()) ? urdu() : null;
  }

  /** The texts with these names, as TDLib gives them for the other languages. */
  public static Map<String, TdApi.LanguagePackString> strings (@NonNull TdApi.LanguagePackInfo language, @NonNull String[] keys) {
    final Map<String, TdApi.LanguagePackString> map = new HashMap<>(keys.length * 2);
    for (String key : keys) {
      final String text = XgramTranslations.get(key, language);
      if (text != null) {
        map.put(key, new TdApi.LanguagePackString(key, new TdApi.LanguagePackStringValueOrdinary(text)));
      }
    }
    return map;
  }

  /** The languages of the servers with XGram's among them, by their English names. */
  public static TdApi.LanguagePackInfo[] withOwn (@NonNull TdApi.LanguagePackInfo[] languages) {
    final TdApi.LanguagePackInfo own = urdu();
    final List<TdApi.LanguagePackInfo> list = new ArrayList<>(languages.length + 1);
    boolean isIn = false;
    for (TdApi.LanguagePackInfo language : languages) {
      if (isOwn(language.id)) {
        continue;
      }
      if (!isIn && !language.isInstalled && (language.isBeta || (!language.id.equals(Lang.getBuiltinLanguagePackId()) && language.name.compareToIgnoreCase(own.name) > 0))) {
        list.add(own);
        isIn = true;
      }
      list.add(language);
    }
    if (!isIn) {
      list.add(own);
    }
    return list.toArray(new TdApi.LanguagePackInfo[0]);
  }

  /** The languages that are on the phone without XGram's: once used, TDLib has it there, but it isn't one the user added. */
  public static TdApi.LanguagePackInfo[] withoutOwn (@NonNull TdApi.LanguagePackInfo[] languages) {
    final List<TdApi.LanguagePackInfo> list = new ArrayList<>(languages.length);
    for (TdApi.LanguagePackInfo language : languages) {
      if (!isOwn(language.id)) {
        list.add(language);
      }
    }
    return list.toArray(new TdApi.LanguagePackInfo[0]);
  }

  /** What TDLib needs before it can be switched to. */
  public static TdApi.SetCustomLanguagePack setUp () {
    final TdApi.LanguagePackInfo info = urdu();
    info.isOfficial = false;
    info.isInstalled = true;
    info.localStringCount = 3;
    return new TdApi.SetCustomLanguagePack(info, new TdApi.LanguagePackString[] {
      new TdApi.LanguagePackString(Lang.INTERNAL_ID_KEY, new TdApi.LanguagePackStringValueOrdinary(info.pluralCode)),
      new TdApi.LanguagePackString("language_nameInEnglish", new TdApi.LanguagePackStringValueOrdinary(info.name)),
      new TdApi.LanguagePackString("language_name", new TdApi.LanguagePackStringValueOrdinary(info.nativeName))
    });
  }

  /** A text that goes with a number, from {@code key}_one and {@code key}_other. Null: there is none, the English is shown. */
  public static @Nullable TdApi.LanguagePackStringValuePluralized plural (@NonNull String key, @NonNull TdApi.LanguagePackInfo language) {
    final String other = XgramTranslations.get(key + "_other", language);
    if (other == null) {
      return null;
    }
    final String one = XgramTranslations.get(key + "_one", language);
    return new TdApi.LanguagePackStringValuePluralized("", one != null ? one : other, "", "", "", other);
  }
}
