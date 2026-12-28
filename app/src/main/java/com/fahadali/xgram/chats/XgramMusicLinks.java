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

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.fahadali.xgram.XgramSettings;

import org.thunderdog.challegram.BuildConfig;
import org.thunderdog.challegram.Log;
import org.thunderdog.challegram.R;
import org.thunderdog.challegram.component.preview.PreviewLayout;
import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.navigation.SettingsWrapBuilder;
import org.thunderdog.challegram.navigation.ViewController;
import org.thunderdog.challegram.tool.Intents;
import org.thunderdog.challegram.tool.Strings;
import org.thunderdog.challegram.ui.ListItem;
import org.thunderdog.challegram.unsorted.AppContext;
import org.thunderdog.challegram.widget.PopupLayout;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import me.vkryl.core.lambda.RunnableBool;

/**
 * A link to YouTube Music: play it here in the small player, open it in an app that takes it, or in the browser. A
 * sheet asks, or Media, links and camera › YouTube Music links has the answer for all of them.
 */
public final class XgramMusicLinks {
  private XgramMusicLinks () { }

  private static final String ASK = "", HERE = "here", BROWSER = "browser";

  private static boolean isMusic (@Nullable Uri uri) {
    return uri != null && "music.youtube.com".equalsIgnoreCase(uri.getHost());
  }

  /** The small player has songs, not albums, playlists or artists. */
  private static boolean canPlayHere (Uri uri) {
    return uri.isHierarchical() && "/watch".equals(uri.getPath()) && uri.getQueryParameter("v") != null;
  }

  /**
   * Takes care of the link when it is one to YouTube Music.
   *
   * @param needAsk the link has to be shown before it opens: its text says something else, or the chat is a secret one
   * @param cancelled the sheet was closed without an answer
   * @return false: it opens as any other link
   */
  public static boolean open (@Nullable ViewController<?> c, String url, boolean needAsk, @Nullable RunnableBool after, @Nullable Runnable cancelled) {
    final Uri uri = Strings.wrapHttps(url);
    if (!isMusic(uri) || c == null || c.isDestroyed()) {
      return false;
    }
    final String saved = XgramSettings.instance().musicLinks();
    if (!needAsk && !saved.equals(ASK) && open(c, uri, saved)) {
      if (after != null) {
        after.runWithBool(true);
      }
      return true;
    }
    final Map<String, String> choices = choices(c.context(), uri);
    final int count = choices.size();
    final String[] values = choices.keySet().toArray(new String[0]);
    final String[] titles = new String[count + 1];
    final int[] ids = new int[count + 1], icons = new int[count + 1];
    for (int i = 0; i < count; i++) {
      ids[i] = i + 1;
      titles[i] = choices.get(values[i]);
      icons[i] = icon(values[i]);
    }
    ids[count] = count + 1;
    titles[count] = Lang.getString(R.string.XgramMusicLinksAlways);
    icons[count] = R.drawable.baseline_settings_24;
    final boolean[] isAnswered = new boolean[1];
    final PopupLayout popup = c.showOptions(url, ids, titles, null, icons, (view, id) -> {
      isAnswered[0] = true;
      if (id == count + 1) {
        pick(c, choice -> answer(c, uri, choice, after));
        if (cancelled != null) {
          cancelled.run(); // nothing is loading while the second sheet is open
        }
      } else if (id >= 1 && id <= count) {
        answer(c, uri, values[id - 1], after);
      }
      return true;
    });
    if (popup == null) {
      return false;
    }
    popup.setDismissListener(layout -> {
      if (!isAnswered[0] && cancelled != null) {
        cancelled.run();
      }
    });
    return true;
  }

  private static void answer (ViewController<?> c, Uri uri, String choice, @Nullable RunnableBool after) {
    if (choice.equals(ASK)) {
      return; // it asks the next time
    }
    final boolean ok = open(c, uri, choice) || open(c, uri, BROWSER); // an album can't play here
    if (after != null) {
      after.runWithBool(ok);
    }
  }

  private static boolean open (ViewController<?> c, Uri uri, String choice) {
    switch (choice) {
      case HERE:
        return canPlayHere(uri) && PreviewLayout.show(c, uri.toString(), false);
      case BROWSER:
        return Intents.xgramOpenInBrowser(c.context(), uri);
      default: {
        final ComponentName app = apps(c.context(), uri).get(choice);
        if (app == null) {
          return false; // uninstalled since
        }
        try {
          final Intent intent = new Intent(Intent.ACTION_VIEW, uri).setComponent(app).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
          com.fahadali.xgram.layout.XgramOpenBeside.apply(intent);
          c.context().startActivity(intent);
          return true;
        } catch (Throwable t) {
          Log.w("XGram: a music app didn't take the link", t);
          return false;
        }
      }
    }
  }

  /** Each way to open [uri] and its name, in the order of the sheet. */
  private static Map<String, String> choices (Context context, Uri uri) {
    final Map<String, String> choices = new LinkedHashMap<>();
    if (canPlayHere(uri)) {
      choices.put(HERE, name(context, HERE));
    }
    for (String app : apps(context, uri).keySet()) {
      choices.put(app, name(context, app));
    }
    choices.put(BROWSER, name(context, BROWSER));
    return choices;
  }

  /** Installed apps that take [uri], without browsers and XGram: package, activity. */
  private static Map<String, ComponentName> apps (Context context, Uri uri) {
    final Map<String, ComponentName> apps = new LinkedHashMap<>();
    final Set<String> browsers = new HashSet<>();
    for (ResolveInfo info : query(context, Uri.parse("https://example.com/"))) {
      browsers.add(info.activityInfo.packageName);
    }
    for (ResolveInfo info : query(context, uri)) {
      final String app = info.activityInfo.packageName;
      if (info.activityInfo.exported && !apps.containsKey(app) && !browsers.contains(app) && !BuildConfig.APPLICATION_ID.equals(app)) {
        apps.put(app, new ComponentName(app, info.activityInfo.name));
      }
    }
    return apps;
  }

  /** Without a category, so apps are listed too that Android hasn't made the link's own (Open by default). */
  private static List<ResolveInfo> query (Context context, Uri uri) {
    final List<ResolveInfo> found = new ArrayList<>();
    try {
      for (ResolveInfo info : context.getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_VIEW, uri), PackageManager.MATCH_ALL)) {
        if (info.activityInfo != null) {
          found.add(info);
        }
      }
    } catch (Throwable t) {
      Log.w("XGram: can't list the apps for a link", t);
    }
    return found;
  }

  public static int icon (String choice) {
    return choice.equals(HERE) ? R.drawable.baseline_play_circle_filled_24_white : choice.equals(BROWSER) ? R.drawable.baseline_open_in_browser_24 : R.drawable.baseline_music_note_24;
  }

  private static String name (Context context, String choice) {
    switch (choice) {
      case ASK:
        return Lang.getString(R.string.XgramMusicLinksAsk);
      case HERE:
        return Lang.getString(R.string.XgramMusicLinksHere);
      case BROWSER:
        return Lang.getString(R.string.XgramMusicLinksBrowser);
      default:
        try {
          final PackageManager manager = context.getPackageManager();
          return manager.getApplicationInfo(choice, 0).loadLabel(manager).toString();
        } catch (Throwable t) {
          return Lang.getString(R.string.XgramMusicLinksAsk); // uninstalled: it asks again
        }
    }
  }

  /** The value of the row in Media, links and camera. */
  public static String currentName () {
    return name(AppContext.get(), XgramSettings.instance().musicLinks());
  }

  /** The answer for all links: the settings row, and the last line of the sheet. */
  public static void pick (@NonNull ViewController<?> c, Picked picked) {
    final Uri song = Uri.parse("https://music.youtube.com/watch?v=a");
    final List<String> values = new ArrayList<>();
    values.add(ASK);
    values.addAll(choices(c.context(), song).keySet());
    final String saved = XgramSettings.instance().musicLinks();
    final int current = Math.max(0, values.indexOf(saved));
    final ListItem[] items = new ListItem[values.size()];
    for (int i = 0; i < items.length; i++) {
      items[i] = new ListItem(ListItem.TYPE_RADIO_OPTION, i + 1, 0, name(c.context(), values.get(i)), R.id.btn_xgramMusicLinks, i == current);
    }
    c.showSettings(new SettingsWrapBuilder(R.id.btn_xgramMusicLinks)
      .addHeaderItem(Lang.getString(R.string.XgramMusicLinksInfo))
      .setRawItems(items)
      .setIntDelegate((id, result) -> {
        final int index = result.get(R.id.btn_xgramMusicLinks) - 1;
        if (index >= 0 && index < values.size()) {
          XgramSettings.instance().setMusicLinks(values.get(index));
          picked.onPicked(values.get(index));
        }
      }));
  }

  public interface Picked {
    void onPicked (String choice);
  }
}
