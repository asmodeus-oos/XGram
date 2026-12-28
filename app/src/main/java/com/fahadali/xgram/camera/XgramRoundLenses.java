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
package com.fahadali.xgram.camera;

import android.content.Context;
import android.graphics.Rect;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CameraMetadata;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.os.Build;
import android.util.Range;
import android.util.Size;
import android.util.SizeF;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;

import org.thunderdog.challegram.Log;

/**
 * What the phone's cameras can show in a round video (XgramRoundCamera): the front and the back camera every app gets,
 * how far out each can zoom, and a wide-angle camera of its own on the back where the phone has it as one (many phones
 * have it as the zoom below 1× of the usual camera instead).
 */
@RequiresApi(Build.VERSION_CODES.N)
final class XgramRoundLenses {
  /** A view counts as wider from this much on; less isn't worth a button. */
  private static final float WIDER = 1.08f;
  /** A second back camera is the wide-angle one when it sees this much more (a macro or a depth camera doesn't). */
  private static final float WIDE_LENS = 1.25f;
  private static final float MAX_ZOOM = 10f;

  final @Nullable Side front, back;

  private XgramRoundLenses (@Nullable Side front, @Nullable Side back) {
    this.front = front;
    this.back = back;
  }

  boolean hasWider (int maxResolution) {
    return (front != null && front.hasWider(maxResolution)) || (back != null && back.hasWider(maxResolution));
  }

  /** The cameras of one side of the phone. */
  static final class Side {
    final @NonNull Lens main;
    final @Nullable Lens wide;

    Side (@NonNull Lens main, @Nullable Lens wide) {
      this.main = main;
      this.wide = wide;
    }

    /** Whether it can show more than round videos of this quality show anyway. */
    boolean hasWider (int maxResolution) {
      return wide != null || main.zoomsOut(main.size(maxResolution), maxResolution);
    }
  }

  static final class Lens {
    final String id;
    final boolean isFront;
    final int sensorOrientation;
    /** 1 is the whole picture of the lens; below 1 the phone goes on to a wider one by itself. */
    final float minZoom, maxZoom;
    /** Zoom is a ratio (Android 11 and later), otherwise a part cut out of {@link #active}. */
    final boolean hasZoomRatio;
    final Rect active;
    final Size[] sizes;
    /** CONTROL_AF_MODE_*, -1: the lens doesn't focus. */
    final int focusMode;
    final @Nullable Range<Integer> frameRate;
    final boolean canStabilize;
    /** How much it sees: the short side of its sensor for its focal length (0: unknown). */
    private final float reach;

    private Lens (String id, CameraCharacteristics info) {
      this.id = id;
      this.isFront = isFront(info);
      final Integer orientation = info.get(CameraCharacteristics.SENSOR_ORIENTATION);
      this.sensorOrientation = orientation != null ? orientation : 90;

      final Rect active = info.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE);
      final StreamConfigurationMap streams = info.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
      final Size[] sizes = streams != null ? streams.getOutputSizes(SurfaceTexture.class) : null;
      if (active == null || active.isEmpty() || sizes == null || sizes.length == 0) {
        throw new IllegalArgumentException("no picture sizes: " + id);
      }
      this.active = active;
      this.sizes = sizes;

      Range<Float> zoom = null;
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        zoom = info.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE);
      }
      if (zoom != null && zoom.getLower() > 0f && zoom.getUpper() >= 1f) {
        this.hasZoomRatio = true;
        this.minZoom = Math.min(1f, zoom.getLower());
        this.maxZoom = Math.min(MAX_ZOOM, zoom.getUpper());
      } else {
        final Float digital = info.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM);
        this.hasZoomRatio = false;
        this.minZoom = 1f;
        this.maxZoom = digital != null ? Math.max(1f, Math.min(MAX_ZOOM, digital)) : 1f;
      }

      final int[] focusModes = info.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES);
      this.focusMode = has(focusModes, CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_VIDEO) ? CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_VIDEO :
        has(focusModes, CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_PICTURE) ? CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_PICTURE : -1;
      this.canStabilize = has(info.get(CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES), CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_ON);
      this.frameRate = frameRate(info.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES));

      final float[] focalLengths = info.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS);
      final SizeF sensor = info.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE);
      final Size pixels = info.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE);
      if (focalLengths != null && focalLengths.length > 0 && focalLengths[0] > 0f && sensor != null && pixels != null && pixels.getWidth() > 0 && pixels.getHeight() > 0) {
        final float width = sensor.getWidth() * active.width() / pixels.getWidth(), height = sensor.getHeight() * active.height() / pixels.getHeight();
        this.reach = Math.min(width, height) / focalLengths[0];
      } else {
        this.reach = 0f;
      }
    }

    /** 30 pictures a second, fewer in the dark (down to 15) for a brighter picture. */
    private static @Nullable Range<Integer> frameRate (@Nullable Range<Integer>[] ranges) {
      Range<Integer> best = null;
      if (ranges != null) {
        for (Range<Integer> range : ranges) {
          if (range.getUpper() == 30 && range.getLower() >= 15 && (best == null || range.getLower() < best.getLower())) {
            best = range;
          }
        }
      }
      return best;
    }

    /** The size round videos of this quality were always recorded from (CameraApiLegacy picks it the same way). */
    Size usualSize (int maxResolution) {
      Size best = sizes[0];
      for (Size size : sizes) {
        if (XgramRoundCamera.compare(size, best, maxResolution) < 0) {
          best = size;
        }
      }
      return best;
    }

    /**
     * The size to record from: a 4:3 one, at least as sharp as the usual one. A round video is a square out of the
     * middle, and out of a 16:9 picture that is only three quarters of what the lens sees.
     */
    Size size (int maxResolution) {
      final Size usual = usualSize(maxResolution);
      Size best = null;
      for (Size size : sizes) {
        if (Math.abs((float) size.getWidth() / size.getHeight() - 4f / 3f) > .03f || size.getHeight() < usual.getHeight() || size.getWidth() > 1920) {
          continue;
        }
        if (best == null || size.getWidth() < best.getWidth()) {
          best = size;
        }
      }
      final float zoom = best != null ? square(best) / square(usual) : 1f;
      return zoom > WIDER && zoom <= maxZoom ? best : usual; // without enough zoom it couldn't look as it did before
    }

    /** The size to go on with in a recording that began with {@code first}: the same, or one of the same shape. */
    Size sizeLike (@NonNull Size first) {
      Size best = sizes[0];
      for (Size size : sizes) {
        if (size.equals(first)) {
          return size;
        }
        final int byShape = Float.compare(shapeDifference(size, first), shapeDifference(best, first));
        if (byShape < 0 || (byShape == 0 && Math.abs(size.getHeight() - first.getHeight()) < Math.abs(best.getHeight() - first.getHeight()))) {
          best = size;
        }
      }
      return best;
    }

    private static float shapeDifference (Size a, Size b) {
      final float difference = Math.abs((float) a.getWidth() / a.getHeight() - (float) b.getWidth() / b.getHeight());
      return difference < .02f ? 0f : difference;
    }

    /** The zoom at which {@code size} shows what {@code usual} shows without any: how round videos looked before. */
    float normalZoom (Size usual, Size size) {
      return Math.max(minZoom, Math.min(maxZoom, square(size) / square(usual)));
    }

    /** Whether zooming out all the way shows more, recorded in this size, than round videos of this quality show anyway. */
    boolean zoomsOut (Size size, int maxResolution) {
      return normalZoom(usualSize(maxResolution), size) / minZoom >= WIDER;
    }

    /** The side of the square in the middle of a picture of this size, on the sensor (the picture is as much of it as fits). */
    private float square (Size size) {
      return Math.min(active.height(), (float) active.width() * size.getHeight() / size.getWidth());
    }
  }

  // Reading them

  private static @Nullable XgramRoundLenses last;
  private static boolean isRead;

  /** What was read last, or now if nothing was. Null: none that can be used. */
  static synchronized @Nullable XgramRoundLenses get (Context context) {
    return isRead ? last : read(context);
  }

  /**
   * Reads them again: on a foldable, the front camera is another one when the phone is folded. Null when the usual camera
   * of a side can't be used this way: round videos would lose that side, so all of it stays with Android's old interface.
   */
  static synchronized @Nullable XgramRoundLenses read (Context context) {
    isRead = true;
    try {
      final CameraManager cameras = manager(context);
      Lens front = null, back = null, wide = null;
      for (String id : cameras.getCameraIdList()) {
        final Lens lens;
        try {
          final CameraCharacteristics info = cameras.getCameraCharacteristics(id);
          if (!isCamera(info) || (isFront(info) && front != null)) { // the first front one, as every app does: further ones can be the other screen's
            continue;
          }
          if (isOld(info)) {
            throw new IllegalArgumentException("an old camera");
          }
          lens = new Lens(id, info);
        } catch (Throwable t) {
          Log.w(Log.TAG_CAMERA, "XGram: can't use camera %s", t, id);
          if (front == null || back == null) {
            last = null;
            return null;
          }
          continue;
        }
        if (lens.isFront) {
          front = lens;
        } else if (back == null) {
          back = lens;
        } else if (back.minZoom > .95f && back.reach > 0f && lens.reach >= back.reach * WIDE_LENS && (wide == null || lens.reach > wide.reach)) {
          wide = lens;
        }
      }
      last = front != null || back != null ? new XgramRoundLenses(front != null ? new Side(front, null) : null, back != null ? new Side(back, wide) : null) : null;
      return last;
    } catch (Throwable t) {
      Log.w(Log.TAG_CAMERA, "XGram: can't read the cameras", t);
      return null;
    }
  }

  static CameraManager manager (Context context) {
    return (CameraManager) context.getApplicationContext().getSystemService(Context.CAMERA_SERVICE);
  }

  private static boolean isFront (CameraCharacteristics info) {
    final Integer facing = info.get(CameraCharacteristics.LENS_FACING);
    return facing != null && facing == CameraMetadata.LENS_FACING_FRONT;
  }

  /** On the phone itself, and takes ordinary pictures (Android's old interface knows no others either). */
  private static boolean isCamera (CameraCharacteristics info) {
    final Integer facing = info.get(CameraCharacteristics.LENS_FACING);
    return facing != null && (facing == CameraMetadata.LENS_FACING_FRONT || facing == CameraMetadata.LENS_FACING_BACK) &&
      has(info.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES), CameraMetadata.REQUEST_AVAILABLE_CAPABILITIES_BACKWARD_COMPATIBLE);
  }

  /** Made for Android's old interface: nothing to gain from the newer one. */
  private static boolean isOld (CameraCharacteristics info) {
    final Integer level = info.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL);
    return level == null || level == CameraMetadata.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY;
  }

  private static boolean has (@Nullable int[] values, int value) {
    if (values != null) {
      for (int item : values) {
        if (item == value) {
          return true;
        }
      }
    }
    return false;
  }
}
