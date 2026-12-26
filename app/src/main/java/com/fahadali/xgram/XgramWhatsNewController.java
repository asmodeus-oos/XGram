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

import android.content.Context;
import android.view.View;

import androidx.annotation.DrawableRes;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.fahadali.xgram.guide.XgramFeatureList;

import org.thunderdog.challegram.R;
import org.thunderdog.challegram.component.base.SettingView;
import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.telegram.Tdlib;
import org.thunderdog.challegram.ui.ListItem;
import org.thunderdog.challegram.ui.RecyclerViewController;
import org.thunderdog.challegram.ui.SettingsAdapter;
import org.thunderdog.challegram.v.CustomRecyclerView;

import java.util.ArrayList;
import java.util.List;

/**
 * What is new in this Stable and in the ones before it, most rows opening the feature (Settings → XGram → What's new).
 * Everything XGram can do is in Know XGram (XgramFeatureList). After an update the
 * welcome card shows the release's highlights instead (com.fahadali.xgram.update.XgramUpdateScreen.welcomeIfNeeded).
 */
public final class XgramWhatsNewController extends RecyclerViewController<Void> implements View.OnClickListener {
  /** {@code target}: what a tap opens (XgramFeatureList.open), null when there is nothing to open. */
  public static final class Entry { // XGram: public, for the Compose What's new page
    public final int icon, title, subtitle;
    public final @Nullable String target;
    private final boolean expressiveOnly;

    Entry (@DrawableRes int icon, @StringRes int title, @StringRes int subtitle, @Nullable String target, boolean expressiveOnly) {
      this.icon = icon;
      this.title = title;
      this.subtitle = subtitle;
      this.target = target;
      this.expressiveOnly = expressiveOnly;
    }
  }

  private static final Entry[] NOW = {
    new Entry(R.drawable.baseline_settings_24, R.string.XgramWnSettings, R.string.XgramWnSettingsText, "SettingsHome", true),
    new Entry(R.drawable.baseline_image_24, R.string.XgramWnChatStyle, R.string.XgramWnChatStyleText, "x:look/wallpaper", false),
    new Entry(R.drawable.baseline_edit_24, R.string.XgramWnEditor, R.string.XgramWnEditorText, null, false),
    new Entry(R.drawable.baseline_add_24, R.string.XgramWnPictures, R.string.XgramWnPicturesText, null, false),
    new Entry(R.drawable.baseline_layers_24, R.string.XgramWnFrosted, R.string.XgramWnFrostedText, "FrostedBars", true),
    new Entry(R.drawable.baseline_person_24, R.string.XgramWnShapes, R.string.XgramWnShapesText, "AvatarCorners", false),
    new Entry(R.drawable.baseline_drag_handle_24, R.string.XgramWnMenus, R.string.XgramWnMenusText, "MessageMenu", false),
    new Entry(R.drawable.baseline_gesture_24, R.string.XgramWnHold, R.string.XgramWnHoldText, null, false),
    new Entry(R.drawable.baseline_poll_24, R.string.XgramWnAttach, R.string.XgramWnAttachText, "AttachTabs", false),
    new Entry(R.drawable.baseline_article_24, R.string.XgramWnFeed, R.string.XgramWnFeedText, "@FEED", true),
    new Entry(R.drawable.baseline_forum_24, R.string.XgramWnTopics, R.string.XgramWnTopicsText, null, false),
    new Entry(R.drawable.baseline_archive_24, R.string.XgramWnSwipe, R.string.XgramWnSwipeText, "ChatSwipe", false),
    new Entry(R.drawable.baseline_sync_24, R.string.XgramWnLoading, R.string.XgramWnLoadingText, "LoadingShapes", true),
    new Entry(R.drawable.deproko_baseline_stickers_24, R.string.XgramWnStickers, R.string.XgramWnStickersText, "stickers/noPack", false),
    new Entry(R.drawable.baseline_explore_24, R.string.XgramWnGuide, R.string.XgramWnGuideText, "@GUIDE", false)
  };

  private static final Entry[] BEFORE = {
    new Entry(R.drawable.baseline_image_24, R.string.XgramWnPreviews, R.string.XgramWnPreviewsText, "ChatListThumbs", false),
    new Entry(R.drawable.baseline_emoticon_outline_24, R.string.XgramWnFace, R.string.XgramWnFaceText, "stickers/myPacks", false),
    new Entry(R.drawable.baseline_grid_view_24, R.string.XgramWnGrid, R.string.XgramWnGridText, null, false),
    new Entry(R.drawable.baseline_music_note_24, R.string.XgramWnSing, R.string.XgramWnSingText, null, false),
    new Entry(R.drawable.baseline_videocam_24, R.string.XgramWnFrame, R.string.XgramWnFrameText, null, false),
    new Entry(R.drawable.baseline_keyboard_24, R.string.XgramWnQuick, R.string.XgramWnQuickText, "@QUICK_RESULTS", false),
    new Entry(R.drawable.baseline_link_24, R.string.XgramWnLinks, R.string.XgramWnLinksText, null, false),
    new Entry(R.drawable.baseline_star_24, R.string.XgramWnHoliday, R.string.XgramWnHolidayText, "Holiday", false)
  };

  /** This Stable's news; what only Expressive design has is left out with the classic one. */
  public static List<Entry> now () {
    return shown(NOW);
  }

  public static List<Entry> before () {
    return shown(BEFORE);
  }

  private static List<Entry> shown (Entry[] entries) {
    final boolean expressive = com.fahadali.xgram.appearance.XgramExpressive.isEnabled();
    final List<Entry> result = new ArrayList<>(entries.length);
    for (Entry entry : entries) {
      if (expressive || !entry.expressiveOnly) {
        result.add(entry);
      }
    }
    return result;
  }

  public XgramWhatsNewController (Context context, Tdlib tdlib) {
    super(context, tdlib);
  }

  @Override
  public int getId () {
    return R.id.controller_xgramWhatsNew;
  }

  @Override
  public CharSequence getName () {
    return Lang.getString(R.string.XgramWhatsNew);
  }

  @Override
  protected void onCreateView (Context context, CustomRecyclerView recyclerView) {
    SettingsAdapter adapter = new SettingsAdapter(this) {
      @Override
      protected void setValuedSetting (ListItem item, SettingView view, boolean isUpdate) {
        Object data = item.getData();
        if (data instanceof Entry) {
          view.setData(Lang.getString(((Entry) data).subtitle));
          view.setClickable(((Entry) data).target != null); // nothing to open: a tap shows nothing either
        }
      }
    };
    List<ListItem> items = new ArrayList<>();
    items.add(new ListItem(ListItem.TYPE_EMPTY_OFFSET_SMALL));
    items.add(new ListItem(ListItem.TYPE_DESCRIPTION, 0, 0, R.string.XgramWhatsNewIntro));
    add(items, R.string.XgramWnNow, now());
    add(items, R.string.XgramWnBefore, before());
    items.add(new ListItem(ListItem.TYPE_DESCRIPTION, 0, 0, R.string.XgramWhatsNewOutro));
    adapter.setItems(items, false);
    recyclerView.setAdapter(adapter);
  }

  private static void add (List<ListItem> items, @StringRes int header, List<Entry> entries) {
    items.add(new ListItem(ListItem.TYPE_HEADER, 0, 0, header));
    items.add(new ListItem(ListItem.TYPE_SHADOW_TOP));
    boolean first = true;
    for (Entry entry : entries) {
      if (!first) {
        items.add(new ListItem(ListItem.TYPE_SEPARATOR_FULL));
      }
      first = false;
      items.add(new ListItem(ListItem.TYPE_VALUED_SETTING, R.id.btn_xgramWhatsNewItem, entry.icon, entry.title).setData(entry));
    }
    items.add(new ListItem(ListItem.TYPE_SHADOW_BOTTOM));
  }

  @Override
  public void onClick (View v) {
    Object tag = v.getTag();
    if (tag instanceof ListItem && ((ListItem) tag).getData() instanceof Entry) {
      final String target = ((Entry) ((ListItem) tag).getData()).target;
      if (target != null) {
        XgramFeatureList.open(this, target);
      }
    }
  }
}
