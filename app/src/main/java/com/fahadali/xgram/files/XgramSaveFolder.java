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

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.SystemClock;
import android.provider.DocumentsContract;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.annotation.UiThread;
import androidx.annotation.WorkerThread;

import com.fahadali.xgram.XgramSettings;

import org.thunderdog.challegram.BaseActivity;
import org.thunderdog.challegram.Log;
import org.thunderdog.challegram.R;
import org.thunderdog.challegram.U;
import org.thunderdog.challegram.core.Background;
import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.navigation.ViewController;
import org.thunderdog.challegram.tool.UI;
import org.thunderdog.challegram.unsorted.AppContext;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Where Save puts what comes from chats (Data and storage > Saved files): files and music go to Downloads and Music, photos,
 * videos and GIFs to the gallery, unless a folder is picked for them. Android's folder picker gives access to it. A folder
 * that can't be written to any more (deleted, its card taken out) is said so, and the usual place gets the file.
 */
public final class XgramSaveFolder {
  private XgramSaveFolder () { }

  public static final int FILES = 0, MEDIA = 1;

  private static final int REQUEST_FOLDER = 10141;
  /** Many files saved at once say it once. */
  private static final long SAY_AGAIN_AFTER = 10_000;
  private static volatile long saidAt;

  public static boolean isSet (int kind) {
    return !XgramSettings.instance().saveFolder(kind).isEmpty();
  }

  /** The folder's name, or the usual place's. */
  public static String text (int kind) {
    return isSet(kind) ? XgramSettings.instance().saveFolderName(kind) :
      Lang.getString(kind == MEDIA ? R.string.XgramSaveFolderGallery : R.string.XgramSaveFolderDownloads);
  }

  /** What a menu calls saving: with a folder of one's own, not the usual place's name. */
  public static @StringRes int menu (int kind, @StringRes int usual) {
    return isSet(kind) ? R.string.Save : usual;
  }

  // Picking

  /** A tap on the setting: the picker, or what to do with the folder that is picked. */
  @UiThread
  public static void open (@NonNull ViewController<?> c, int kind, @NonNull Runnable onChanged) {
    if (!isSet(kind)) {
      pick(c.context(), kind, onChanged);
      return;
    }
    c.showOptions(text(kind), new int[] {R.id.btn_edit, R.id.btn_default},
      new String[] {Lang.getString(R.string.XgramSaveFolderChange), Lang.getString(kind == MEDIA ? R.string.XgramSaveFolderToGallery : R.string.XgramSaveFolderToDownloads)},
      null, new int[] {R.drawable.baseline_folder_24, kind == MEDIA ? R.drawable.baseline_image_24 : R.drawable.baseline_file_download_24}, (itemView, id) -> {
        if (id == R.id.btn_edit) {
          pick(c.context(), kind, onChanged);
        } else if (id == R.id.btn_default) {
          set(kind, null, null);
          onChanged.run();
        }
        return true;
      });
  }

  @UiThread
  private static void pick (@NonNull BaseActivity activity, int kind, @NonNull Runnable onChanged) {
    final Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
      .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
    activity.putActivityResultHandler(REQUEST_FOLDER, (requestCode, resultCode, data) -> {
      final Uri tree = resultCode == Activity.RESULT_OK && data != null ? data.getData() : null;
      if (tree == null) {
        return;
      }
      Background.instance().post(() -> {
        final Context context = AppContext.get();
        try {
          context.getContentResolver().takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        } catch (Throwable t) {
          Log.w("Save folder: no lasting access", t);
          UI.showToast(R.string.XgramSaveFolderDenied, Toast.LENGTH_LONG);
          return;
        }
        final String name = nameOf(context, tree);
        UI.post(() -> {
          set(kind, tree, name);
          onChanged.run();
        });
      });
    });
    try {
      activity.startActivityForResult(intent, REQUEST_FOLDER);
    } catch (Throwable t) {
      UI.showToast(R.string.NoFilePicker, Toast.LENGTH_SHORT);
    }
  }

  /** "Music/Lessons" on the phone or its card; another app's folder with the app's name. */
  @WorkerThread
  private static String nameOf (Context context, Uri tree) {
    final String id = DocumentsContract.getTreeDocumentId(tree);
    if (U.isExternalStorageDocument(tree)) {
      final int start = id.indexOf(':') + 1;
      if (start > 0 && start < id.length()) {
        return id.substring(start);
      }
    }
    final String name = XgramStorageFolders.folderName(context, tree, id);
    final String app = U.isExternalStorageDocument(tree) || U.isDownloadsDocument(tree) ? null : XgramStorageFolders.appName(context, tree);
    return app != null ? name + " (" + app + ")" : name;
  }

  @UiThread
  private static void set (int kind, @Nullable Uri tree, @Nullable String name) {
    final XgramSettings settings = XgramSettings.instance();
    final String before = settings.saveFolder(kind);
    settings.setSaveFolder(kind, tree != null ? tree.toString() : null, name);
    if (before.isEmpty() || before.equals(settings.saveFolder(FILES)) || before.equals(settings.saveFolder(MEDIA))) {
      return;
    }
    // Android gets its access back, unless the attach menu lists the folder: it reads it
    boolean isListed = false;
    for (XgramStorageFolders.Pinned folder : XgramStorageFolders.list(AppContext.get())) {
      isListed |= before.equals(folder.tree.toString());
    }
    try {
      AppContext.get().getContentResolver().releasePersistableUriPermission(Uri.parse(before),
        isListed ? Intent.FLAG_GRANT_WRITE_URI_PERMISSION : Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
    } catch (Throwable t) {
      Log.w("Save folder: cannot give the access back", t);
    }
  }

  // Saving

  /**
   * Copies {@code source} into the folder that is picked; another file of that name stays, the new one gets a number.
   * @return the folder's name, or null when none is picked or it can't be written to: the usual place is next then.
   */
  @WorkerThread
  public static @Nullable String save (int kind, @NonNull File source, @NonNull String name) {
    final String address = XgramSettings.instance().saveFolder(kind);
    if (address.isEmpty() || !source.isFile()) {
      return null;
    }
    final String folderName = XgramSettings.instance().saveFolderName(kind);
    final ContentResolver resolver = AppContext.get().getContentResolver();
    Uri target = null;
    try {
      final Uri tree = Uri.parse(address);
      final Uri folder = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree));
      target = DocumentsContract.createDocument(resolver, folder, XgramSaveTo.typeOf(name), name);
      if (target == null) {
        throw new IOException("No file");
      }
      copy(resolver, source, target);
      return folderName;
    } catch (Throwable t) {
      Log.w("Save folder: cannot save", t);
      if (target != null) {
        try {
          DocumentsContract.deleteDocument(resolver, target); // the unfinished one
        } catch (Throwable t2) {
          Log.w("Save folder: cannot delete the unfinished file", t2);
        }
      }
      final long now = SystemClock.elapsedRealtime();
      if (saidAt == 0 || now - saidAt > SAY_AGAIN_AFTER) {
        saidAt = now;
        UI.showToast(Lang.getString(R.string.XgramSaveFolderFailed, folderName), Toast.LENGTH_LONG);
      }
      return null;
    }
  }

  private static void copy (ContentResolver resolver, File source, Uri target) throws IOException {
    long copied = 0;
    // Closing the output is part of the copy: a full disk may only say no then
    try (InputStream in = new FileInputStream(source); OutputStream out = resolver.openOutputStream(target, "w")) {
      if (out == null) {
        throw new IOException("No stream");
      }
      final byte[] buffer = new byte[128 * 1024];
      int count;
      while ((count = in.read(buffer)) != -1) {
        out.write(buffer, 0, count);
        copied += count;
      }
      out.flush();
    }
    if (copied != source.length()) {
      throw new IOException("Only " + copied + " of " + source.length());
    }
  }

  /** A photo, video or GIF, named as in the gallery. */
  @WorkerThread
  public static @Nullable String saveMedia (@NonNull String path, int type) {
    if (!isSet(MEDIA)) {
      return null;
    }
    final String extension = type == U.TYPE_PHOTO ? null : U.getExtension(path);
    final String name = type == U.TYPE_PHOTO ? U.getFileTimestamp() + ".jpg" :
      "VID_" + U.getFileTimestamp() + "." + (extension != null ? extension : type == U.TYPE_GIF ? "gif" : "mp4");
    return save(MEDIA, new File(path), name);
  }

  public static void sayDone (@NonNull String folderNames) {
    UI.showToast(Lang.getString(R.string.XgramSaveFolderDone, folderNames), Toast.LENGTH_SHORT);
  }
}
