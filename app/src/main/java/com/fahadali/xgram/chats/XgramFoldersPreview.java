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

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;

import androidx.annotation.ColorInt;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.fahadali.xgram.XgramSettings;
import com.fahadali.xgram.appearance.XgramExpressive;

import org.drinkless.tdlib.TdApi;
import org.thunderdog.challegram.R;
import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.data.TD;
import org.thunderdog.challegram.telegram.ChatFolderStyle;
import org.thunderdog.challegram.telegram.ChatPosition;
import org.thunderdog.challegram.telegram.Tdlib;
import org.thunderdog.challegram.theme.Theme;
import org.thunderdog.challegram.tool.Drawables;
import org.thunderdog.challegram.tool.Fonts;
import org.thunderdog.challegram.tool.Paints;
import org.thunderdog.challegram.tool.Screen;

import java.util.ArrayList;
import java.util.List;

/**
 * The picture on top of Chat folders (Expressive design): the user's own folder tabs as the page's settings make them, with
 * two chats under them, and the tab the chat list starts with as the open one. A view, not Compose, as the page's list is:
 * its folders are dragged. Everything is read while it draws; {@link #refresh} after a change.
 */
public final class XgramFoldersPreview extends View {
  private static final float HEIGHT = 156f, SIDE = 16f, RADIUS = 28f, TAB_HEIGHT = 36f;

  private static final class Tab {
    final @DrawableRes int icon;
    final String name;
    final boolean showsIcon, showsName, isOpen;

    Tab (@DrawableRes int icon, String name, boolean showsIcon, boolean showsName, boolean isOpen) {
      this.icon = icon;
      this.name = name;
      this.showsIcon = showsIcon;
      this.showsName = showsName;
      this.isOpen = isOpen;
    }
  }

  private final Tdlib tdlib;
  private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
  private final RectF rect = new RectF();
  private final Path clip = new Path();

  public XgramFoldersPreview (Context context, Tdlib tdlib) {
    super(context);
    this.tdlib = tdlib;
    stroke.setStyle(Paint.Style.STROKE);
    stroke.setStrokeWidth(Screen.dp(1f));
    setContentDescription(Lang.getString(R.string.XgramFoldersPreview));
    setLayoutParams(new androidx.recyclerview.widget.RecyclerView.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, Screen.dp(HEIGHT + 8f)));
  }

  /** The settings are saved in the same tap: drawn again right after it. */
  public void refresh () {
    postDelayed(this::invalidate, 50);
  }

  @Override
  protected void onMeasure (int widthMeasureSpec, int heightMeasureSpec) {
    setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), Screen.dp(HEIGHT + 8f));
  }

  private static @ColorInt int color (int role) {
    return XgramExpressive.colorFor(role, Theme.isDark());
  }

  private List<Tab> tabs () {
    final XgramSettings settings = XgramSettings.instance();
    final int account = tdlib.accountId(), style = tdlib.settings().chatFolderStyle(), start = settings.startFolder(account);
    final List<Tab> tabs = new ArrayList<>();
    final List<Integer> ids = new ArrayList<>();
    final List<String> names = new ArrayList<>();
    final List<Integer> icons = new ArrayList<>();
    if (!settings.hideAllChats(account)) {
      ids.add(XgramSettings.START_FOLDER_ALL);
      names.add(Lang.getString(R.string.CategoryMain));
      icons.add(R.drawable.baseline_forum_24);
    }
    for (TdApi.ChatFolderInfo folder : tdlib.chatFolders()) {
      if (tdlib.settings().isChatFolderEnabled(folder.id)) {
        ids.add(folder.id);
        names.add(TD.toCharSequence(folder.name).toString());
        icons.add(XgramFolderIcons.iconRes(tdlib, folder));
      }
    }
    if (tdlib.settings().isChatListEnabled(ChatPosition.CHAT_LIST_ARCHIVE)) {
      ids.add(XgramSettings.START_FOLDER_ARCHIVE);
      names.add(Lang.getString(R.string.CategoryArchive));
      icons.add(R.drawable.baseline_archive_24);
    }
    final int open = Math.max(0, ids.indexOf(start)); // the first tab, and the one open last, are the first here
    for (int i = 0; i < ids.size(); i++) {
      final boolean isOpen = i == open;
      final boolean showsIcon = style != ChatFolderStyle.LABEL_ONLY;
      final boolean showsName = style == ChatFolderStyle.LABEL_ONLY || style == ChatFolderStyle.LABEL_AND_ICON || (style == ChatFolderStyle.ICON_WITH_LABEL_ON_ACTIVE_FOLDER && isOpen);
      tabs.add(new Tab(icons.get(i), names.get(i), showsIcon, showsName, isOpen));
    }
    return tabs;
  }

  private void icon (@NonNull Canvas c, @DrawableRes int res, float cx, float cy, float size, @ColorInt int color) {
    final @Nullable Drawable drawable = Drawables.get(getResources(), res);
    if (drawable == null) {
      return;
    }
    final int save = c.save();
    final float scale = size / drawable.getMinimumWidth();
    c.translate(cx - size / 2f, cy - size / 2f);
    c.scale(scale, scale);
    Drawables.draw(c, drawable, 0, 0, Paints.getPorterDuffPaint(color));
    c.restoreToCount(save);
  }

  private void text (@NonNull Canvas c, String s, float x, float cy, float room, float sp, boolean medium, @ColorInt int color) {
    text.setTypeface(medium ? Fonts.getRobotoMedium() : Fonts.getRobotoRegular());
    text.setTextSize(Screen.dp(sp));
    text.setColor(color);
    c.drawText(TextUtils.ellipsize(s, text, room, TextUtils.TruncateAt.END).toString(), x, cy - (text.ascent() + text.descent()) / 2f, text);
  }

  @Override
  protected void onDraw (@NonNull Canvas c) {
    final float left = Screen.dp(SIDE), right = getWidth() - left, radius = Screen.dp(RADIUS);
    rect.set(left, Screen.dp(4f), right, Screen.dp(4f + HEIGHT));
    fill.setColor(color(XgramExpressive.SURFACE));
    c.drawRoundRect(rect, radius, radius, fill);
    stroke.setColor(color(XgramExpressive.OUTLINE_VARIANT));
    c.drawRoundRect(rect, radius, radius, stroke);
    final int save = c.save();
    clip.reset();
    clip.addRoundRect(rect, radius, radius, Path.Direction.CW);
    c.clipPath(clip);

    final float top = rect.top + Screen.dp(12f), cy = top + Screen.dp(TAB_HEIGHT) / 2f;
    if (XgramSettings.instance().hideFolders(tdlib.accountId())) {
      text(c, Lang.getString(R.string.Chats), left + Screen.dp(18f), cy, right - left, 20f, false, color(XgramExpressive.ON_SURFACE));
    } else {
      float x = left + Screen.dp(12f);
      text.setTypeface(Fonts.getRobotoMedium());
      for (Tab tab : tabs()) {
        text.setTypeface(Fonts.getRobotoMedium());
        text.setTextSize(Screen.dp(14f));
        final float pad = Screen.dp(tab.showsName ? 14f : 11f), size = Screen.dp(20f), gap = tab.showsIcon && tab.showsName ? Screen.dp(7f) : 0f;
        final float nameWidth = tab.showsName ? Math.min(text.measureText(tab.name), Screen.dp(120f)) : 0f;
        final float width = pad * 2f + (tab.showsIcon ? size : 0f) + gap + nameWidth;
        final int content = color(tab.isOpen ? XgramExpressive.ON_SECONDARY_CONTAINER : XgramExpressive.ON_SURFACE_VARIANT);
        if (tab.isOpen) {
          fill.setColor(color(XgramExpressive.SECONDARY_CONTAINER));
          c.drawRoundRect(x, top, x + width, top + Screen.dp(TAB_HEIGHT), Screen.dp(TAB_HEIGHT) / 2f, Screen.dp(TAB_HEIGHT) / 2f, fill);
        }
        float at = x + pad;
        if (tab.showsIcon) {
          icon(c, tab.icon, at + size / 2f, cy, size, content);
          at += size + gap;
        }
        if (tab.showsName) {
          text(c, tab.name, at, cy, nameWidth + 1f, 14f, true, content);
        }
        x += width + Screen.dp(4f);
      }
    }

    final String[][] chats = {{Lang.getString(R.string.XgramTextIconsName1), Lang.getString(R.string.XgramPreviewAsk)}, {Lang.getString(R.string.XgramTextIconsName2), Lang.getString(R.string.XgramTextIconsText2)}};
    for (int i = 0; i < chats.length; i++) {
      final float y = top + Screen.dp(TAB_HEIGHT + 10f + 25f + 50f * i), r = Screen.dp(19f), cx = left + Screen.dp(16f) + r;
      fill.setColor(color(i == 0 ? XgramExpressive.PRIMARY_CONTAINER : XgramExpressive.TERTIARY_CONTAINER));
      c.drawCircle(cx, y, r, fill);
      final String letter = chats[i][0].substring(0, 1);
      text.setTypeface(Fonts.getRobotoMedium());
      text.setTextSize(Screen.dp(16f));
      text(c, letter, cx - text.measureText(letter) / 2f, y, r * 2f, 16f, true, color(i == 0 ? XgramExpressive.ON_PRIMARY_CONTAINER : XgramExpressive.ON_TERTIARY_CONTAINER));
      final float textX = cx + r + Screen.dp(12f), room = right - textX - Screen.dp(16f);
      text(c, chats[i][0], textX, y - Screen.dp(10f), room, 14f, true, color(XgramExpressive.ON_SURFACE));
      text(c, chats[i][1], textX, y + Screen.dp(9f), room, 14f, false, color(XgramExpressive.ON_SURFACE_VARIANT));
    }
    c.restoreToCount(save);
  }
}
