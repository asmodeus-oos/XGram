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

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.drinkless.tdlib.TdApi;
import org.thunderdog.challegram.Log;
import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.unsorted.AppContext;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * XGram's own texts in the app's language. Telegram's servers translate Telegram X's texts and don't know these, so they
 * come with the app: assets/xgram_lang/ru.txt, one "name, tab, text" a line. Lang asks here after the servers; what has no
 * translation stays English.
 *
 * A word that goes with a number is written {1|файл|файла|файлов}: 1 is the number's place among the arguments, then the
 * forms in the order zero, one, two, few, many, other, only those the language has (Russian: one, few, many). What depends
 * on the side of the screen is {r|right to left|left to right}: Arabic can have either layout (Advanced). Any thread.
 */
public final class XgramTranslations {
  private XgramTranslations () { }

  private static final String FOLDER = "xgram_lang";

  private static final class Table {
    final String packId, basePackId;
    final Map<String, String> texts;
    volatile @Nullable Map<String, List<String>> names; // the names of each text, made when the search first asks

    Table (String packId, String basePackId, Map<String, String> texts) {
      this.packId = packId;
      this.basePackId = basePackId;
      this.texts = texts;
    }

    boolean isFor (TdApi.LanguagePackInfo pack) {
      return packId.equals(pack.id) && basePackId.equals(pack.baseLanguagePackId != null ? pack.baseLanguagePackId : "");
    }
  }

  private static volatile @Nullable Table table, previous;
  private static @Nullable Set<String> languages;

  /** {@code name}: the text's resource name. Null: there is no translation. */
  public static @Nullable String get (@NonNull String name, @NonNull TdApi.LanguagePackInfo pack) {
    Table t = table;
    if (t == null || !t.isFor(pack)) {
      t = load(pack);
    }
    final String text = t.texts.isEmpty() ? null : t.texts.get(name);
    return text != null && text.contains(SIDES) ? withSides(text) : text;
  }

  private static final String SIDES = "{r|";

  private static String withSides (String text) {
    final boolean rtl = Lang.rtl();
    final StringBuilder b = new StringBuilder(text.length());
    int from = 0, start;
    while ((start = text.indexOf(SIDES, from)) != -1) {
      final int end = text.indexOf('}', start), bar = text.indexOf('|', start + SIDES.length());
      if (end == -1 || bar == -1 || bar > end) {
        break;
      }
      b.append(text, from, start).append(text, rtl ? start + SIDES.length() : bar + 1, rtl ? bar : end);
      from = end + 1;
    }
    return b.append(text, from, text.length()).toString();
  }

  /**
   * The English of a text that is shown translated, for the settings search: who knows a setting by its English name finds
   * it too. Several texts can read the same; then all of theirs. Empty: it isn't one of these translations.
   */
  public static @NonNull Set<String> englishOf (@NonNull String shown) {
    final Table t = table;
    if (t == null || t.texts.isEmpty()) {
      return Collections.emptySet();
    }
    Map<String, List<String>> names = t.names;
    if (names == null) {
      names = new HashMap<>(8192);
      for (Map.Entry<String, String> entry : t.texts.entrySet()) {
        final String text = entry.getValue().contains(SIDES) ? withSides(entry.getValue()) : entry.getValue();
        List<String> list = names.get(text);
        if (list == null) {
          names.put(text, list = new ArrayList<>(1));
        }
        list.add(entry.getKey());
      }
      t.names = names;
    }
    final List<String> found = names.get(shown);
    if (found == null) {
      return Collections.emptySet();
    }
    final Set<String> english = new HashSet<>();
    for (String name : found) {
      final int res = Lang.getStringResourceIdentifier(name);
      if (res != 0) {
        english.add(Lang.getBuiltinString(res));
      }
    }
    return english;
  }

  private static synchronized Table load (TdApi.LanguagePackInfo pack) {
    Table t = table;
    if (t == null || !t.isFor(pack)) {
      final Table before = previous; // the first start shows two languages at a time
      if (before != null && before.isFor(pack)) {
        previous = t;
        table = before;
        return before;
      }
      previous = t;
      final String language = languageOf(pack);
      t = new Table(pack.id, pack.baseLanguagePackId != null ? pack.baseLanguagePackId : "", language != null ? read(language) : Collections.emptyMap());
      table = t;
    }
    return t;
  }

  /** The file for a pack: its own, the one it builds on ("de-raw" on "de"), or its language's. */
  private static @Nullable String languageOf (TdApi.LanguagePackInfo pack) {
    if (languages == null) {
      final Set<String> found = new HashSet<>();
      try {
        final String[] files = AppContext.get().getAssets().list(FOLDER);
        for (String file : files != null ? files : new String[0]) {
          if (file.endsWith(".txt")) {
            found.add(file.substring(0, file.length() - 4));
          }
        }
      } catch (IOException e) {
        Log.e("XgramTranslations: no list of languages", e);
      }
      languages = found;
    }
    for (String id : Arrays.asList(pack.id, pack.baseLanguagePackId, pack.pluralCode)) {
      if (id == null || id.isEmpty()) {
        continue;
      }
      if (languages.contains(id)) {
        return id;
      }
      final int dash = id.indexOf('-');
      if (dash > 0 && languages.contains(id.substring(0, dash))) {
        return id.substring(0, dash);
      }
    }
    return null;
  }

  private static Map<String, String> read (String language) {
    final Map<String, String> texts = new HashMap<>(8192);
    try (InputStream in = AppContext.get().getAssets().open(FOLDER + "/" + language + ".txt");
         BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8), 1 << 16)) {
      String line;
      while ((line = reader.readLine()) != null) {
        final int tab = line.indexOf('\t');
        if (tab > 0) {
          final String text = Lang.brand(line.substring(tab + 1)); // as the English ones: "XGram keeps Reply"
          texts.put(line.substring(0, tab), text.indexOf('\\') == -1 ? text : text.replace("\\n", "\n"));
        }
      }
    } catch (IOException e) {
      Log.e("XgramTranslations: can't read %s", e, language);
    }
    return texts;
  }

  /** {@code text} with each {1|…} replaced by the form its number needs; the rest is left for the formatter. */
  public static @NonNull String withForms (@NonNull String text, int languageCode, @NonNull Object... args) {
    int start = text.indexOf('{');
    if (start == -1) {
      return text;
    }
    final StringBuilder b = new StringBuilder(text.length());
    int from = 0;
    while (start != -1) {
      final int end = text.indexOf('}', start);
      final int bar = start + 2;
      if (end == -1) {
        break;
      }
      if (bar < end && text.charAt(bar) == '|' && Character.isDigit(text.charAt(start + 1))) {
        final int arg = text.charAt(start + 1) - '1';
        final String[] forms = text.substring(bar + 1, end).split("\\|", -1);
        b.append(text, from, start).append(forms[formOf(languageCode, arg >= 0 && arg < args.length ? args[arg] : null, forms.length)]);
        from = end + 1;
      }
      start = text.indexOf('{', end);
    }
    return b.append(text, from, text.length()).toString();
  }

  private static int formOf (int languageCode, @Nullable Object arg, int count) {
    final long number = numberOf(arg);
    if (number < 0) {
      return count - 1; // "1.2K"
    }
    final int form = Lang.numberPluralizationForm(languageCode, number);
    int index = 0;
    for (Lang.PluralizationForm each : Lang.getPluralizationRules(languageCode).forms) {
      if (each.form < form) { // zero, one, two, few, many, other
        index++;
      }
    }
    return Math.min(index, count - 1);
  }

  /** The number in an argument, also one that is written out ("1 234", "1,234"). -1: it isn't a whole number. */
  private static long numberOf (@Nullable Object arg) {
    if (arg instanceof Integer || arg instanceof Long || arg instanceof Short) {
      return Math.abs(((Number) arg).longValue());
    }
    if (arg == null) {
      return -1;
    }
    final String text = arg.toString();
    long number = 0;
    int digits = 0;
    for (int i = 0; i < text.length(); i++) {
      final char c = text.charAt(i);
      if (Character.isDigit(c)) {
        number = number * 10 + Character.digit(c, 10);
        if (++digits > 17) {
          return -1;
        }
      } else if (Character.isLetter(c)) {
        return -1;
      }
    }
    return digits > 0 ? number : -1;
  }
}
