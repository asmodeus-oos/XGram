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
package com.fahadali.xgram.layout;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.core.content.pm.ShortcutInfoCompat;
import androidx.core.content.pm.ShortcutManagerCompat;
import androidx.core.graphics.drawable.IconCompat;

import org.thunderdog.challegram.Log;
import org.thunderdog.challegram.R;
import org.thunderdog.challegram.core.Background;
import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.tool.UI;
import org.thunderdog.challegram.unsorted.Passcode;

import java.util.Collections;

/**
 * "Lock XGram" among the options of the app's icon on the home screen, while there is a passcode: one tap locks the app
 * without opening it (idea from Cherrygram).
 */
public final class XgramLockShortcut {
  private XgramLockShortcut () { }

  private static final String ID = "xgram_lock";

  /** It is there, before the chats. */
  public static boolean isOn () {
    return Passcode.instance().isEnabled();
  }

  /** There with a passcode, gone without: at the app's start, when the passcode changes and with a new language. */
  public static void sync () {
    Background.instance().post(() -> {
      final Context context = UI.getContext();
      try {
        if (!Passcode.instance().isEnabled()) {
          ShortcutManagerCompat.removeDynamicShortcuts(context, Collections.singletonList(ID));
          return;
        }
        ShortcutManagerCompat.pushDynamicShortcut(context, new ShortcutInfoCompat.Builder(context, ID)
          .setShortLabel(Lang.getString(R.string.XgramLockShortcut))
          .setIcon(IconCompat.createWithResource(context, R.drawable.xgram_shortcut_lock))
          .setIntent(new Intent(context, LockActivity.class).setAction(Intent.ACTION_VIEW).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION))
          .setRank(0)
          .build());
      } catch (Throwable t) {
        Log.w("Couldn't set the lock shortcut", t); // some launchers and work profiles refuse shortcuts
      }
    });
  }

  /** Never seen: it locks and is gone. */
  public static final class LockActivity extends Activity {
    @Override
    protected void onCreate (@Nullable Bundle savedInstanceState) {
      super.onCreate(savedInstanceState);
      final Passcode passcode = Passcode.instance();
      if (passcode.isEnabled()) {
        passcode.xgramLockNow();
        Toast.makeText(getApplicationContext(), Lang.getString(R.string.XgramLockedNow), Toast.LENGTH_SHORT).show();
      }
      finish();
    }
  }
}
