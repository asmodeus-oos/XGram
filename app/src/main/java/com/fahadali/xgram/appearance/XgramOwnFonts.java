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
package com.fahadali.xgram.appearance;

import android.app.Activity;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Typeface;
import android.graphics.fonts.Font;
import android.graphics.fonts.FontFamily;
import android.graphics.fonts.FontStyle;
import android.net.Uri;
import android.os.Build;
import android.provider.OpenableColumns;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;
import androidx.annotation.UiThread;
import androidx.annotation.WorkerThread;

import com.fahadali.xgram.XgramSettings;

import org.json.JSONArray;
import org.json.JSONObject;
import org.thunderdog.challegram.BaseActivity;
import org.thunderdog.challegram.Log;
import org.thunderdog.challegram.R;
import org.thunderdog.challegram.core.Background;
import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.tool.UI;
import org.thunderdog.challegram.unsorted.AppContext;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Fonts of your own (Appearance > Font > Add a font): TTF and OTF files, alone or in a ZIP as Google Fonts and most font
 * sites give them. What a file is (its family, how bold, italic, a variable font) is read from the font itself, not from
 * its name, so the files of one family become one choice. They are kept in the app's own files, so they stay when the file
 * they came from is gone, and through updates; they aren't in a backup of the settings.
 * <p>
 * {@link XgramFonts} draws with them. A weight that is missing takes the nearest one there is (the system thickens it where
 * that is far off), and letters the font doesn't have come from Google Sans, then from the phone.
 */
public final class XgramOwnFonts {
  private XgramOwnFonts () { }

  private static final int REQUEST_PICK = 0x5a72;
  /** No font is larger (the large ones for Chinese are about 20 MB), and a ZIP that is a trap isn't unpacked forever. */
  private static final long MAX_FILE = 48L * 1024L * 1024L, MAX_ZIP = 256L * 1024L * 1024L;
  private static final int MAX_FILES = 200;

  /** One file of a family. */
  public static final class Face {
    final String file;
    final int index; // in a collection (.ttc)
    final int weight;
    final boolean italic;
    /** The weights of a variable font; 0: it has only its own. */
    final int minWeight, maxWeight;

    Face (String file, int index, int weight, boolean italic, int minWeight, int maxWeight) {
      this.file = file;
      this.index = index;
      this.weight = weight;
      this.italic = italic;
      this.minWeight = minWeight;
      this.maxWeight = maxWeight;
    }

    boolean isVariable () {
      return maxWeight > minWeight;
    }

    int nearest (int wanted) {
      return isVariable() ? Math.max(minWeight, Math.min(maxWeight, wanted)) : weight;
    }
  }

  public static final class Family {
    public final String id, name;
    final List<Face> faces;

    Family (String id, String name, List<Face> faces) {
      this.id = id;
      this.name = name;
      this.faces = faces;
    }
  }

  /** Needs a typeface with a fallback of our choice. */
  public static boolean isAvailable () {
    return Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q;
  }

  private static File dir () {
    return new File(AppContext.get().getFilesDir(), "xgram_fonts");
  }

  // What there is

  private static @Nullable List<Family> families;

  /** By name. */
  @NonNull
  public static synchronized List<Family> all () {
    if (families == null) {
      final List<Family> list = new ArrayList<>();
      final File[] dirs = isAvailable() ? dir().listFiles() : null;
      if (dirs != null) {
        for (File d : dirs) {
          final Family family = d.isDirectory() && !d.getName().endsWith(".tmp") ? load(d) : null;
          if (family != null) {
            list.add(family);
          }
        }
      }
      Collections.sort(list, (a, b) -> a.name.compareToIgnoreCase(b.name));
      families = list;
    }
    return new ArrayList<>(families);
  }

  @Nullable
  public static Family find (@Nullable String id) {
    if (id != null) {
      for (Family family : all()) {
        if (family.id.equals(id)) {
          return family;
        }
      }
    }
    return null;
  }

  private static @Nullable Family load (File d) {
    try (InputStream in = new FileInputStream(new File(d, "family.json"))) {
      final JSONObject o = new JSONObject(new String(readAll(in, 1 << 20), StandardCharsets.UTF_8));
      final JSONArray a = o.getJSONArray("faces");
      final List<Face> faces = new ArrayList<>();
      for (int i = 0; i < a.length(); i++) {
        final JSONObject f = a.getJSONObject(i);
        if (new File(d, f.getString("file")).isFile()) {
          faces.add(new Face(f.getString("file"), f.optInt("index"), f.getInt("weight"), f.optBoolean("italic"), f.optInt("min"), f.optInt("max")));
        }
      }
      return faces.isEmpty() ? null : new Family(d.getName(), o.getString("name"), faces);
    } catch (Throwable t) {
      Log.e("XgramOwnFonts: unable to read %s", t, d.getName());
      return null;
    }
  }

  // Drawing with them

  private static final Map<String, Typeface> cache = new HashMap<>();

  /** Null when it can't be loaded. Each one is built once. */
  @Nullable
  public static synchronized Typeface typeface (@NonNull Family family, int weight, boolean italic) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
      return null;
    }
    final String key = family.id + '/' + weight + (italic ? "i" : "");
    if (!cache.containsKey(key)) {
      Typeface typeface = null;
      try {
        typeface = build(family, weight, italic);
      } catch (Throwable t) {
        Log.e("XgramOwnFonts: unable to load %s", t, family.name);
      }
      cache.put(key, typeface);
    }
    return cache.get(key);
  }

  @RequiresApi(Build.VERSION_CODES.Q)
  private static Typeface build (Family family, int weight, boolean italic) throws IOException {
    Face best = null;
    int bestScore = Integer.MAX_VALUE;
    for (Face face : family.faces) {
      // The slant counts more than the weight: an upright bold is no italic
      // Medium and bold are how the app stresses something (names, bold text): rather too bold than not at all
      final int score = Math.abs(face.nearest(weight) - weight) + (face.italic != italic ? 10000 : 0) + (weight >= 500 && face.nearest(weight) < 500 ? 1000 : 0);
      if (score < bestScore) {
        bestScore = score;
        best = face;
      }
    }
    if (best == null) {
      return null;
    }
    final int actual = best.nearest(weight);
    final int style = weight >= 500 && actual < 500 ? Math.max(700, weight) : weight; // nothing bold in it: the system thickens it, but for bold only
    final Font.Builder font = new Font.Builder(new File(new File(dir(), family.id), best.file))
      .setTtcIndex(best.index)
      .setWeight(actual)
      .setSlant(best.italic ? FontStyle.FONT_SLANT_ITALIC : FontStyle.FONT_SLANT_UPRIGHT);
    if (best.isVariable()) {
      font.setFontVariationSettings("'wght' " + actual);
    }
    // The style that is asked for: the system slants and thickens what the font hasn't got
    final Typeface.CustomFallbackBuilder typeface = new Typeface.CustomFallbackBuilder(new FontFamily.Builder(font.build()).build())
      .setStyle(new FontStyle(style, italic ? FontStyle.FONT_SLANT_ITALIC : FontStyle.FONT_SLANT_UPRIGHT));
    final FontFamily missing = XgramFonts.googleSansFamily(weight, italic);
    if (missing != null) {
      typeface.addCustomFallback(missing);
    }
    return typeface.build();
  }

  // Adding

  public interface Callback {
    /** {@code added}: the families that are new or have more files now; empty: there was no font in what was picked. */
    @UiThread
    void onAdded (@NonNull List<Family> added);
  }

  /** The phone's file picker, then the fonts in what was picked. */
  @UiThread
  public static void pick (@NonNull BaseActivity activity, @NonNull Callback callback) {
    if (org.thunderdog.challegram.unsorted.Settings.instance().pmc().getBoolean("xgram_test_fonts", false)) { // for a place without a file picker (the simulator)
      take(activity, Collections.singletonList(Uri.fromFile(new File(android.os.Environment.getExternalStorageDirectory(), "Pictures/XGram/fonts.zip"))), callback);
      return;
    }
    // Every file: phones know no type for fonts, and gray them out when asked for one
    final Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
    activity.putActivityResultHandler(REQUEST_PICK, (requestCode, resultCode, data) -> {
      if (resultCode != Activity.RESULT_OK || data == null) {
        return;
      }
      final List<Uri> uris = new ArrayList<>();
      final ClipData clip = data.getClipData();
      if (clip != null) {
        for (int i = 0; i < clip.getItemCount(); i++) {
          uris.add(clip.getItemAt(i).getUri());
        }
      } else if (data.getData() != null) {
        uris.add(data.getData());
      }
      take(activity, uris, callback);
    });
    try {
      activity.startActivityForResult(intent, REQUEST_PICK);
    } catch (Throwable t) {
      Log.e("XgramOwnFonts: no file picker", t);
      activity.putActivityResultHandler(REQUEST_PICK, null);
      UI.showToast(R.string.XgramFontAddNoPicker, Toast.LENGTH_LONG);
    }
  }

  private static void take (BaseActivity activity, List<Uri> uris, Callback callback) {
    final Context context = activity.getApplicationContext();
    Background.instance().post(() -> {
      final List<Family> added = add(context, uris);
      UI.post(() -> {
        if (added.isEmpty()) {
          UI.showToast(R.string.XgramFontAddNone, Toast.LENGTH_LONG);
        }
        callback.onAdded(added);
      });
    });
  }

  private static final class Found {
    final File file;
    final String family;
    final Face face;

    Found (File file, String family, Face face) {
      this.file = file;
      this.family = family;
      this.face = face;
    }
  }

  @WorkerThread
  private static List<Family> add (Context context, List<Uri> uris) {
    if (!isAvailable()) {
      return Collections.emptyList();
    }
    final File temp = new File(dir(), "import.tmp");
    delete(temp);
    final List<Found> found = new ArrayList<>();
    try {
      if (!temp.mkdirs()) {
        throw new IOException("Unable to create " + temp);
      }
      for (Uri uri : uris) {
        try (InputStream raw = context.getContentResolver().openInputStream(uri)) {
          if (raw == null) {
            continue;
          }
          final BufferedInputStream in = new BufferedInputStream(raw, 64 * 1024);
          in.mark(4);
          final boolean isZip = in.read() == 'P' && in.read() == 'K';
          in.reset();
          if (isZip) {
            unzip(in, temp, found);
          } else {
            take(in, temp, found);
          }
        } catch (Throwable t) {
          Log.e("XgramOwnFonts: unable to read %s", t, nameOf(context, uri));
        }
      }
      return keep(found);
    } catch (Throwable t) {
      Log.e("XgramOwnFonts: unable to add fonts", t);
      return Collections.emptyList();
    } finally {
      delete(temp);
    }
  }

  private static String nameOf (Context context, Uri uri) {
    try (Cursor c = context.getContentResolver().query(uri, new String[] {OpenableColumns.DISPLAY_NAME}, null, null, null)) {
      return c != null && c.moveToFirst() ? c.getString(0) : "a file";
    } catch (Throwable t) {
      return "a file";
    }
  }

  static String extractZipFileName (@Nullable String entryName) {
    if (entryName == null || entryName.isEmpty()) {
      return "";
    }
    int sep = Math.max(entryName.lastIndexOf('/'), entryName.lastIndexOf('\\'));
    return entryName.substring(sep + 1).toLowerCase(Locale.US);
  }

  private static void unzip (InputStream in, File temp, List<Found> found) throws IOException {
    try (ZipInputStream zip = new ZipInputStream(in)) {
      long total = 0;
      int count = 0;
      for (ZipEntry entry; (entry = zip.getNextEntry()) != null; ) {
        // Its name says only whether to look at it: the file gets one of ours, so no name leads out of the folder
        final String name = extractZipFileName(entry.getName());
        if (entry.isDirectory() || name.isEmpty() || name.startsWith("._")
            || !(name.endsWith(".ttf") || name.endsWith(".otf") || name.endsWith(".ttc") || name.endsWith(".otc"))) {
          continue;
        }
        if (++count > MAX_FILES || total >= MAX_ZIP) {
          break;
        }
        long remaining = MAX_ZIP - total;
        total += take(zip, temp, found, Math.min(MAX_FILE, remaining));
      }
    }
  }

  /** One font file, if it is one. Returns how much was read. */
  private static long take (InputStream in, File temp, List<Found> found) throws IOException {
    return take(in, temp, found, MAX_FILE);
  }

  private static long take (InputStream in, File temp, List<Found> found, long maxBytes) throws IOException {
    final File file = new File(temp, found.size() + ".font");
    long size = 0;
    boolean isWhole = true;
    try (FileOutputStream out = new FileOutputStream(file)) {
      final byte[] chunk = new byte[64 * 1024];
      for (int n; (n = in.read(chunk)) != -1; ) {
        size += n;
        if (size > maxBytes) {
          isWhole = false;
          break;
        }
        out.write(chunk, 0, n);
      }
    }
    final Found font = isWhole ? read(file) : null;
    if (font != null) {
      found.add(font);
    } else {
      delete(file);
    }
    return size;
  }

  /** Families of what was found, each in a folder of its own; one that is there already gets the files it hadn't. */
  private static synchronized List<Family> keep (List<Found> found) throws Exception {
    final Map<String, List<Found>> byName = new LinkedHashMap<>();
    for (Found f : found) {
      List<Found> list = byName.get(f.family);
      if (list == null) {
        byName.put(f.family, list = new ArrayList<>());
      }
      list.add(f);
    }
    final List<Family> added = new ArrayList<>();
    for (Map.Entry<String, List<Found>> e : byName.entrySet()) {
      final String id = idOf(e.getKey());
      final Family before = find(id);
      final List<Found> list = e.getValue();
      boolean hasVariable = before != null && hasVariable(before.faces);
      for (Found f : list) {
        hasVariable |= f.face.isVariable();
      }
      final File d = new File(dir(), id);
      if (!d.isDirectory() && !d.mkdirs()) {
        throw new IOException("Unable to create " + d);
      }
      final List<Face> faces = before != null ? new ArrayList<>(before.faces) : new ArrayList<>();
      for (Found f : list) {
        if (hasVariable && !f.face.isVariable()) {
          continue; // Google Fonts put the single weights in the ZIP as well: the variable font has them all
        }
        final String name = (f.face.isVariable() ? "variable" : Integer.toString(f.face.weight)) + (f.face.italic ? "-italic" : "") + (f.face.index > 0 ? "-" + f.face.index : "") + ".font";
        final File target = new File(d, name);
        delete(target);
        if (!f.file.renameTo(target)) {
          throw new IOException("Unable to move " + name);
        }
        for (int i = faces.size() - 1; i >= 0; i--) {
          if (faces.get(i).file.equals(name)) {
            faces.remove(i); // the same one again, maybe newer
          }
        }
        faces.add(new Face(name, f.face.index, f.face.weight, f.face.italic, f.face.minWeight, f.face.maxWeight));
      }
      if (faces.isEmpty()) {
        continue;
      }
      final JSONArray a = new JSONArray();
      for (Face f : faces) {
        a.put(new JSONObject().put("file", f.file).put("index", f.index).put("weight", f.weight).put("italic", f.italic).put("min", f.minWeight).put("max", f.maxWeight));
      }
      final byte[] json = new JSONObject().put("name", e.getKey()).put("faces", a).toString().getBytes(StandardCharsets.UTF_8);
      try (FileOutputStream out = new FileOutputStream(new File(d, "family.json"))) {
        out.write(json);
      }
      added.add(new Family(id, e.getKey(), faces));
    }
    families = null;
    final java.util.Iterator<String> keys = cache.keySet().iterator();
    while (keys.hasNext()) {
      final String key = keys.next();
      for (Family f : added) {
        if (key.startsWith(f.id + '/')) {
          keys.remove();
          break;
        }
      }
    }
    return added;
  }

  private static boolean hasVariable (List<Face> faces) {
    for (Face f : faces) {
      if (f.isVariable()) {
        return true;
      }
    }
    return false;
  }

  private static String idOf (String name) {
    final StringBuilder b = new StringBuilder();
    for (int i = 0; i < name.length() && b.length() < 40; i++) {
      final char c = Character.toLowerCase(name.charAt(i));
      if (c >= 'a' && c <= 'z' || c >= '0' && c <= '9') {
        b.append(c);
      }
    }
    return b.append('_').append(Integer.toHexString(name.hashCode())).toString();
  }

  /** The one in use can't be removed: it is drawn with until the app starts again. */
  public static boolean canRemove (@NonNull Family family) {
    return !family.id.equals(XgramSettings.instance().appFontOwn()) || XgramSettings.instance().appFont() != XgramFonts.OWN;
  }

  public static synchronized void remove (@NonNull Family family) {
    if (canRemove(family)) {
      delete(new File(dir(), family.id));
      families = null;
    }
  }

  private static void delete (File file) {
    final File[] files = file.listFiles();
    if (files != null) {
      for (File f : files) {
        delete(f);
      }
    }
    if (file.exists() && !file.delete()) {
      Log.w("XgramOwnFonts: unable to delete %s", file.getName());
    }
  }

  private static byte[] readAll (InputStream in, int max) throws IOException {
    final java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
    final byte[] chunk = new byte[8192];
    for (int n; (n = in.read(chunk)) != -1; ) {
      out.write(chunk, 0, n);
      if (out.size() > max) {
        throw new IOException("Too large");
      }
    }
    return out.toByteArray();
  }

  // What a font file says about itself (OpenType: the tables "name", "OS/2" and "fvar")

  @RequiresApi(Build.VERSION_CODES.Q)
  private static @Nullable Found readChecked (File file) throws IOException {
    try (RandomAccessFile in = new RandomAccessFile(file, "r")) {
      long at = 0;
      int tag = in.readInt();
      if (tag == 0x74746366) { // ttcf: a collection, its first font
        in.seek(12);
        at = in.readInt() & 0xffffffffL;
        in.seek(at);
        tag = in.readInt();
      }
      if (tag != 0x00010000 && tag != 0x4f54544f /* OTTO */ && tag != 0x74727565 /* true */) {
        return null; // no font, or one for web pages (WOFF), which Android can't read
      }
      final int tables = in.readUnsignedShort();
      long name = 0, os2 = 0, fvar = 0;
      for (int i = 0; i < tables; i++) {
        in.seek(at + 12 + i * 16L);
        final int t = in.readInt();
        in.readInt();
        final long offset = in.readInt() & 0xffffffffL;
        if (t == 0x6e616d65) {
          name = offset;
        } else if (t == 0x4f532f32) {
          os2 = offset;
        } else if (t == 0x66766172) {
          fvar = offset;
        }
      }
      int weight = 400;
      boolean italic = false;
      if (os2 != 0) {
        in.seek(os2 + 4);
        weight = in.readUnsignedShort();
        if (weight > 0 && weight < 10) {
          weight *= 100; // old fonts count from 1 to 9
        }
        weight = Math.max(1, Math.min(1000, weight));
        in.seek(os2 + 62);
        italic = (in.readUnsignedShort() & (1 | 1 << 9)) != 0; // italic or oblique
      }
      int min = 0, max = 0;
      if (fvar != 0) {
        in.seek(fvar + 4);
        final int axes = in.readUnsignedShort();
        in.readUnsignedShort();
        final int count = in.readUnsignedShort(), size = in.readUnsignedShort();
        for (int i = 0; i < count; i++) {
          in.seek(fvar + axes + (long) i * size);
          if (in.readInt() == 0x77676874) { // wght
            min = Math.max(1, in.readInt() >> 16);
            in.readInt();
            max = Math.min(1000, in.readInt() >> 16);
          }
        }
      }
      final String family = name != 0 ? familyName(in, name) : null;
      if (family == null) {
        return null;
      }
      final Face face = new Face(file.getName(), 0, weight, italic, min, max);
      // Android has the last word: a file that is broken further in fails here, not once the app draws with it
      new FontFamily.Builder(new Font.Builder(file).build()).build();
      return new Found(file, family, face);
    }
  }

  private static @Nullable Found read (File file) {
    try {
      return Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ? readChecked(file) : null;
    } catch (Throwable t) {
      Log.w("XgramOwnFonts: not a font", t);
      return null;
    }
  }

  private static @Nullable String familyName (RandomAccessFile in, long name) throws IOException {
    in.seek(name + 2);
    final int count = in.readUnsignedShort();
    final long strings = name + in.readUnsignedShort();
    String best = null;
    int bestScore = -1;
    for (int i = 0; i < count; i++) {
      in.seek(name + 6 + i * 12L);
      final int platform = in.readUnsignedShort();
      in.readUnsignedShort();
      final int language = in.readUnsignedShort(), id = in.readUnsignedShort(), length = in.readUnsignedShort(), offset = in.readUnsignedShort();
      if (id != 1 && id != 16 || length == 0 || length > 512) {
        continue;
      }
      // 16: the family with all its weights, where 1 is only for four of them ("Roboto Light"); English; Windows' names
      final int score = (id == 16 ? 4 : 0) + (platform == 3 ? 2 : 0) + (platform == 3 ? language == 0x409 ? 1 : 0 : 1);
      if (score > bestScore) {
        final byte[] data = new byte[length];
        in.seek(strings + offset);
        in.readFully(data);
        final String text = new String(data, platform == 1 ? StandardCharsets.ISO_8859_1 : StandardCharsets.UTF_16BE).trim();
        if (!text.isEmpty()) {
          best = text;
          bestScore = score;
        }
      }
    }
    if (best == null) {
      return null;
    }
    if (bestScore < 4) {
      // Only the short name: without the weight at its end the files of one family find each other
      final String shorter = best.replaceFirst("(?i)[ -]+(thin|hairline|extra ?light|ultra ?light|light|medium|semi ?bold|demi ?bold|extra ?bold|ultra ?bold|black|heavy)$", "");
      best = shorter.isEmpty() ? best : shorter;
    }
    return best.length() > 60 ? best.substring(0, 60) : best;
  }

  /** "Added Inter and Lora." */
  @NonNull
  public static String addedText (@NonNull List<Family> added) {
    final StringBuilder names = new StringBuilder();
    for (Family family : added) {
      if (names.length() > 0) {
        names.append(", ");
      }
      names.append(family.name);
    }
    return Lang.getString(R.string.XgramFontAdded, names.toString());
  }
}
