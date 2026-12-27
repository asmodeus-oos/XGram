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

/**
 * Text and icons > Match the icon pack: the avatars' shape and the loading animation that go with each icon pack. While it
 * is on, {@link com.fahadali.xgram.XgramSettings#avatarCorners()} and {@code loadingShapes()} answer with these; picking a
 * shape of one's own turns it off.
 */
public final class XgramPackLook {
  private XgramPackLook () { }

  /** As {@link com.fahadali.xgram.XgramSettings#avatarCorners()} stores it. */
  public static int avatarOf (int pack) {
    switch (pack) {
      case XgramIconPack.PACK_LINE: return XgramAvatarShapes.EACH_ITS_OWN + 1 + XgramAvatarShapes.RING;
      case XgramIconPack.PACK_DUOTONE: return XgramAvatarShapes.EACH_ITS_OWN + 1 + XgramAvatarShapes.TWO_CIRCLES;
      case XgramIconPack.PACK_SOLAR: return XgramAvatarShapes.EACH_ITS_OWN + 1 + XgramAvatarShapes.SOFT_SQUARE;
      case XgramIconPack.PACK_PHOSPHOR: return XgramAvatarShapes.EACH_ITS_OWN + 1 + XgramAvatarShapes.HEXAGON;
      case XgramIconPack.PACK_MINGCUTE: return XgramAvatarShapes.EACH_ITS_OWN + 1 + XgramAvatarShapes.BLOSSOM;
      case XgramIconPack.PACK_PIXEL: return XgramAvatarShapes.EACH_ITS_OWN + 1 + XgramAvatarShapes.PIXELS;
      default: return 100; // Classic: Telegram's circle
    }
  }

  /** A set of {@link XgramLoadingShapes}. */
  public static int loadingOf (int pack) {
    switch (pack) {
      case XgramIconPack.PACK_LINE: return XgramLoadingShapes.OUTLINES;
      case XgramIconPack.PACK_DUOTONE: return XgramLoadingShapes.TWO_CIRCLES;
      case XgramIconPack.PACK_SOLAR: return XgramLoadingShapes.SQUARES;
      case XgramIconPack.PACK_PHOSPHOR: return XgramLoadingShapes.HEXAGONS;
      case XgramIconPack.PACK_MINGCUTE: return XgramLoadingShapes.BLOSSOMS;
      case XgramIconPack.PACK_PIXEL: return XgramLoadingShapes.PIXELS;
      default: return XgramLoadingShapes.MATERIAL;
    }
  }
}
