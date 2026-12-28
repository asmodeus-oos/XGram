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
package com.fahadali.xgram.files;

import android.annotation.SuppressLint;
import android.os.Build;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.UiThread;
import androidx.pdf.view.PdfView;

import com.fahadali.xgram.XgramSettings;
import com.fahadali.xgram.compose.XgramComposeController;
import com.fahadali.xgram.compose.XgramPage;

import org.json.JSONException;
import org.json.JSONObject;
import org.thunderdog.challegram.BaseActivity;
import org.thunderdog.challegram.R;
import org.thunderdog.challegram.navigation.ViewController;
import org.thunderdog.challegram.telegram.TdlibDelegate;
import org.thunderdog.challegram.tool.Intents;
import org.thunderdog.challegram.tool.UI;

import java.io.File;

import kotlinx.coroutines.CoroutineScope;

/**
 * PDF files open in XGram (Media, links and camera > Files), on a page of their own (PdfPage). A file from a stranger is
 * read by a process without any access to XGram's data (androidx.pdf's service); XGram only gets the finished pictures.
 */
public final class XgramPdf {
  private XgramPdf () { }

  public static final String TYPE = "application/pdf";

  private static final String PATH = "path", NAME = "name", PROTECTED = "protected";

  public static boolean isSupported () {
    return Build.VERSION.SDK_INT >= Build.VERSION_CODES.P;
  }

  public static boolean isPdf (@Nullable String name, @NonNull File file, @Nullable String mimeType) {
    return TYPE.equalsIgnoreCase(mimeType) || endsLikePdf(name) || endsLikePdf(file.getName());
  }

  private static boolean endsLikePdf (@Nullable String name) {
    return name != null && name.regionMatches(true, name.length() - 4, ".pdf", 0, 4);
  }

  /** @return false: it isn't a PDF, or it goes to another app. */
  @UiThread
  public static boolean open (@NonNull TdlibDelegate from, @Nullable String name, @NonNull File file, @Nullable String mimeType) {
    if (!isSupported() || !isPdf(name, file, mimeType) || !XgramSettings.instance().pdfFiles() || !file.isFile()) {
      return false;
    }
    final String data;
    try {
      data = new JSONObject()
        .put(PATH, file.getPath())
        .put(NAME, name != null && !name.isEmpty() ? name : file.getName())
        .put(PROTECTED, from instanceof ViewController<?> && ((ViewController<?>) from).shouldDisallowScreenshots())
        .toString();
    } catch (JSONException e) {
      return false;
    }
    UI.navigateTo(XgramComposeController.about(from.context(), from.tdlib(), XgramPage.PDF, data));
    return true;
  }

  /** The page's file, from its data. */
  public static @Nullable File file (@Nullable String data) {
    final String path = read(data).optString(PATH);
    return path.isEmpty() ? null : new File(path);
  }

  public static @NonNull String name (@Nullable String data) {
    return read(data).optString(NAME);
  }

  /** From a chat that doesn't allow saving, forwarding and screenshots. */
  public static boolean isProtected (@Nullable String data) {
    return read(data).optBoolean(PROTECTED);
  }

  /** Also from a protected chat, for whoever turned that on. */
  public static boolean canBeSaved (@Nullable String data) {
    return !isProtected(data) || XgramSettings.instance().saveProtected();
  }

  /** What the pages are drawn with, set before the file. In Kotlin, only the library itself can do this. */
  @SuppressLint("RestrictedApi")
  public static void useScope (@NonNull PdfView view, @NonNull CoroutineScope scope) {
    view.setBackgroundScope$pdf_viewer(scope);
  }

  private static @NonNull JSONObject read (@Nullable String data) {
    if (data != null) {
      try {
        return new JSONObject(data);
      } catch (JSONException ignored) { }
    }
    return new JSONObject();
  }

  @UiThread
  public static void openOutside (@NonNull BaseActivity activity, @NonNull File file) {
    if (!Intents.openFile(activity, file, TYPE)) {
      UI.showToast(R.string.NoAppToOpen, Toast.LENGTH_SHORT);
    }
  }
}
