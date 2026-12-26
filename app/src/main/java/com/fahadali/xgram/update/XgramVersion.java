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
package com.fahadali.xgram.update;

import org.thunderdog.challegram.BuildConfig;

/**
 * XGram's version. People see 0.30.0 (version.xgram in version.properties); the full one, 0.30.0.1838.605, goes on with
 * the Telegram X version and the XGram build on it. It is in the APK's name, and tells one build from another where
 * several have the same version: CI and test builds, logs.
 */
public final class XgramVersion {
  private XgramVersion () { }

  /** 0.30.0 */
  public static String name () {
    return name(BuildConfig.ORIGINAL_VERSION_NAME);
  }

  /** 0.30.0 (1838.605) */
  public static String withBuild () {
    return withBuild(BuildConfig.ORIGINAL_VERSION_NAME);
  }

  /** The line under Settings: a Stable is the only build with its version, any other one says which it is. */
  public static String shown () {
    return XgramUpdates.installedKind() == XgramUpdates.KIND_STABLE ? name() : withBuild();
  }

  /** 0.30.0 (1838.605) arm64, for logs and reports. */
  public static String full () {
    return withBuild() + " " + BuildConfig.FLAVOR.replace("latest", "").toLowerCase(java.util.Locale.US);
  }

  /** Of a build found in a channel, by the version in its file's name: a Stable is the only one with its version. */
  static String shown (String full, boolean isStable) {
    return isStable ? name(full) : withBuild(full);
  }

  static String name (String full) {
    final int build = buildStart(full);
    return build != -1 ? full.substring(0, build) : full;
  }

  static String withBuild (String full) {
    final int build = buildStart(full);
    return build != -1 ? full.substring(0, build) + " (" + full.substring(build + 1) + ")" : full;
  }

  /** The dot before the last two numbers; -1 when there is no version before them. */
  private static int buildStart (String full) {
    final int last = full.lastIndexOf('.');
    return last > 0 ? full.lastIndexOf('.', last - 1) : -1;
  }
}
