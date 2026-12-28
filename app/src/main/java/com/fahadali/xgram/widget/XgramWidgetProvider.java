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
package com.fahadali.xgram.widget;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.os.Bundle;

/** A widget was placed, resized or removed, or its half hour is over. */
public abstract class XgramWidgetProvider extends AppWidgetProvider {
  @Override
  public void onUpdate (Context context, AppWidgetManager manager, int[] ids) {
    XgramWidgets.onPlaced();
    final PendingResult result = goAsync(); // the chats are read first, which may take the app's start
    XgramWidgets.refresh(result::finish);
  }

  @Override
  public void onAppWidgetOptionsChanged (Context context, AppWidgetManager manager, int id, Bundle options) {
    XgramWidgets.refresh(null);
  }

  @Override
  public void onDisabled (Context context) {
    XgramWidgets.onPlaced();
  }
}
