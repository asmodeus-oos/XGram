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

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Rect;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraMetadata;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.TotalCaptureResult;
import android.hardware.camera2.params.OutputConfiguration;
import android.hardware.camera2.params.SessionConfiguration;
import android.opengl.Matrix;
import android.os.Build;
import android.util.Size;
import android.view.Surface;

import androidx.annotation.AnyThread;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;

import com.fahadali.xgram.XgramSettings;

import org.thunderdog.challegram.Log;
import org.thunderdog.challegram.loader.ImageGalleryFile;
import org.thunderdog.challegram.tool.UI;
import org.thunderdog.challegram.ui.camera.CameraFeatures;
import org.thunderdog.challegram.ui.camera.legacy.CameraApi;
import org.thunderdog.challegram.ui.camera.legacy.CameraManagerLegacy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import me.vkryl.core.lambda.RunnableData;

/**
 * The camera of round videos on Android's newer interface (camera2), for the wide-angle button (Media, links and camera >
 * Wide angle in round videos): Android's old one (CameraApiLegacy) only knows one lens on each side of the phone and
 * never zooms out. Used only where it can show more, and CameraManagerLegacy goes back to the old one when it fails.
 *
 * Everything here runs on the camera thread, except what says otherwise.
 */
@RequiresApi(Build.VERSION_CODES.N)
public final class XgramRoundCamera extends CameraApi {
  /** Zoom is a step here as in Android's old interface, so that pinching works the same with both. */
  private static final int ZOOM_STEPS = 200;
  /** The camera is given up when no picture has come by then. */
  private static final int PICTURE_TIMEOUT_MS = 4000;
  private static final int MAX_FAILURES = 2;

  /** How often in a row it didn't start, and how often the back's own wide-angle camera didn't. */
  private static volatile int failures, wideLensFailures;

  /** Round videos can use this camera and get something out of it: something here shows more than the old one. */
  @AnyThread
  public static boolean isAvailable (Context context, int maxResolution) {
    if (failures >= MAX_FAILURES || !XgramSettings.instance().roundWide()) {
      return false;
    }
    return canShowMore(context, maxResolution);
  }

  @AnyThread
  public static boolean canShowMore (Context context, int maxResolution) {
    final XgramRoundLenses lenses = XgramRoundLenses.get(context);
    return lenses != null && lenses.hasWider(maxResolution);
  }

  /** It didn't start; after the second time, round videos stay with Android's old interface until XGram starts again. */
  @AnyThread
  public static void onFailed () {
    failures++;
  }

  private @Nullable XgramRoundLenses.Side side;
  private @Nullable XgramRoundLenses.Lens lens;
  private boolean isFirstSideFront;
  private @Nullable XgramRoundLenses lenses;

  private @Nullable Size size;
  private float normalZoom = 1f, zoomRatio = 1f;
  /** Whether this side can show more, and whether it does now. */
  private boolean hasWide, isWide;
  /** The widest view is asked for: on the other side again too, if that has one. */
  private boolean wantsWide;
  private boolean wideLensFailed;
  /** The camera to go back to when the one a recording is changing to doesn't come (-1: none). */
  private int previousCamera = -1;
  private boolean isPreparing, isChangingLens;

  /** Counts every opening and closing: whatever answers with an older number is too late. */
  private volatile int opening;
  private @Nullable CameraDevice device;
  private @Nullable CameraCaptureSession session;
  private @Nullable CaptureRequest.Builder request;
  private @Nullable Surface surface;
  private boolean hasPicture;

  public XgramRoundCamera (Context context, CameraManagerLegacy manager) {
    super(context, manager);
  }

  static int compare (Size a, Size b, int maxResolution) {
    return comparePreviewSizes(a.getWidth(), a.getHeight(), b.getWidth(), b.getHeight(), (long) maxResolution * maxResolution, 16f / 9f);
  }

  // Which camera, and what it shows

  @Override
  protected boolean prepareCamera () {
    XgramRoundLenses lenses = XgramRoundLenses.read(context);
    if (lenses == null) {
      lenses = this.lenses; // the phone doesn't answer now: as they were
    }
    if (lenses == null) {
      return false;
    }
    this.lenses = lenses;
    setNumberOfCameras(lenses.front != null && lenses.back != null ? 2 : 1);
    isFirstSideFront = lenses.back == null || (lenses.front != null && manager.preferFrontFacingCamera());
    final XgramRoundLenses.Side side = sideAt(getRequestedCameraIndex());
    if (side == null) {
      return false;
    }

    final boolean isNewVideo = !xgramHasRoundRecorder();
    if (isNewVideo) {
      wantsWide = XgramSettings.instance().roundWideOn();
      previousCamera = -1;
    }
    final int maxResolution = manager.getMaxResolution();
    // One recording keeps one size, whatever camera it goes on with
    final Size first = isNewVideo ? null : size;
    hasWide = widestLens(side) != side.main || side.main.zoomsOut(first != null ? side.main.sizeLike(first) : side.main.size(maxResolution), maxResolution);
    isWide = wantsWide && hasWide;

    final XgramRoundLenses.Lens lens = isWide ? widestLens(side) : side.main;
    final Size size = this.size = first != null ? lens.sizeLike(first) : lens.size(maxResolution);
    this.side = side;
    this.lens = lens;
    normalZoom = lens.normalZoom(lens.usualSize(maxResolution), size);
    final float ratio = isWide ? lens.minZoom : normalZoom;

    final CameraFeatures features = new CameraFeatures(true);
    if (lens.isFront) {
      features.add(CameraFeatures.FEATURE_FACING_FRONT);
    }
    if (lens.maxZoom > lens.minZoom * 1.05f) {
      features.add(CameraFeatures.FEATURE_ZOOM);
      features.setMaxZoom(ZOOM_STEPS);
      final List<Integer> ratios = new ArrayList<>(ZOOM_STEPS + 1);
      for (int i = 0; i <= ZOOM_STEPS; i++) {
        ratios.add(Math.round(100f * lens.minZoom * (float) Math.pow(lens.maxZoom / lens.minZoom, (float) i / ZOOM_STEPS)));
      }
      features.xgramSetZoomRatios(ratios);
    }
    setCameraDeviceFeatures(features);
    isPreparing = true;
    xgramSetZoom(features.canZoom() ? features.xgramIndexOf(ratio) : 0f);
    isPreparing = false;
    zoomRatio = ratio;

    manager.setAspectRatio(isTurned() ? size.getHeight() : size.getWidth(), isTurned() ? size.getWidth() : size.getHeight());
    manager.xgramOnRoundWide(hasWide, isWide);
    return true;
  }

  private @Nullable XgramRoundLenses.Side sideAt (int index) {
    final XgramRoundLenses lenses = this.lenses;
    if (lenses == null) {
      return null;
    }
    return isFrontAt(index) ? lenses.front : lenses.back;
  }

  private boolean isFrontAt (int index) {
    return (index == 0) == isFirstSideFront;
  }

  private XgramRoundLenses.Lens widestLens (XgramRoundLenses.Side side) {
    return side.wide != null && !wideLensFailed && wideLensFailures < MAX_FAILURES ? side.wide : side.main;
  }

  @Override
  protected void onNextCameraSourceRequested () {
    if (mNumberOfCameras > 1) {
      previousCamera = xgramIsCapturing() ? getRequestedCameraIndex() : -1;
      changeSide(getNextCameraIndex());
    }
  }

  private void changeSide (int next) {
    final boolean isActive = isCameraActive;
    manager.resetRenderState(true);
    final boolean forward = next >= getRequestedCameraIndex(), toFront = isFrontAt(next);
    manager.onCameraSourceChange(false, forward, toFront);
    if (isActive) {
      setCameraActive(false);
    }
    setRequestedCameraIndex(next);
    if (isActive) {
      setCameraActive(true);
    }
    manager.onCameraSourceChange(true, forward, toFront);
  }

  /** The widest view of this side, or back to the usual one. */
  @AnyThread
  public void setWide (boolean wide) {
    if (!checkCameraThread()) {
      post(() -> setWide(wide), 0);
      return;
    }
    final CameraFeatures features = mFeatures;
    if (!isCameraActive || side == null || lens == null || features == null || !hasWide || isWide == wide) {
      return;
    }
    final XgramRoundLenses.Lens target = wide ? widestLens(side) : side.main;
    if (target == lens) {
      xgramSetZoom(features.xgramIndexOf(wide ? lens.minZoom : normalZoom));
    } else if (xgramCanChangeCamera()) {
      // Another camera of the phone: the recording goes on with the last picture until the new one has its first
      wantsWide = wide;
      reopen();
    } else {
      return;
    }
    UI.post(() -> XgramSettings.instance().setRoundWideOn(wide)); // the next video starts like this
  }

  private void reopen () {
    isChangingLens = true;
    setCameraActive(false);
    setCameraActive(true);
    isChangingLens = false;
  }

  @Override
  protected void onZoomChanged (float zoom) {
    final CameraFeatures features = mFeatures;
    if (isPreparing || side == null || lens == null || features == null) {
      return;
    }
    zoomRatio = Math.max(lens.minZoom, Math.min(lens.maxZoom, features.xgramRatioAt(zoom)));
    show();
    if (widestLens(side) == side.main) { // a wide-angle camera of its own stays the wide one, however far it is zoomed in
      final boolean isWide = hasWide && zoomRatio < normalZoom * .95f;
      if (this.isWide != isWide) {
        this.isWide = wantsWide = isWide;
        manager.xgramOnRoundWide(true, isWide);
      }
    }
  }

  // Opening it

  @SuppressLint("MissingPermission")
  @Override
  protected boolean openCamera (SurfaceTexture texture) {
    final XgramRoundLenses.Lens lens = this.lens;
    final Size size = this.size;
    if (texture == null || lens == null || size == null) {
      throw new IllegalStateException();
    }
    texture.setDefaultBufferSize(size.getWidth(), size.getHeight());
    surface = new Surface(texture);
    hasPicture = false;
    final int opening = ++this.opening;
    try {
      XgramRoundLenses.manager(context).openCamera(lens.id, new CameraDevice.StateCallback() {
        @Override
        public void onOpened (@NonNull CameraDevice camera) {
          if (opening != XgramRoundCamera.this.opening) {
            camera.close();
            return;
          }
          device = camera;
          startSession(camera, opening);
        }

        @Override
        public void onDisconnected (@NonNull CameraDevice camera) {
          camera.close();
          fail(opening, "disconnected", null);
        }

        @Override
        public void onError (@NonNull CameraDevice camera, int error) {
          camera.close();
          fail(opening, "error " + error, null);
        }
      }, getCameraHandler());
    } catch (Throwable t) {
      fail(opening, "can't open", t);
    }
    post(() -> {
      if (opening == this.opening && !hasPicture) {
        fail(opening, "no picture", null);
      }
    }, PICTURE_TIMEOUT_MS);
    return true;
  }

  @SuppressWarnings("deprecation")
  private void startSession (CameraDevice camera, int opening) {
    try {
      request = createRequest(camera);
      final CameraCaptureSession.StateCallback callback = new CameraCaptureSession.StateCallback() {
        @Override
        public void onConfigured (@NonNull CameraCaptureSession session) {
          if (opening == XgramRoundCamera.this.opening) {
            XgramRoundCamera.this.session = session;
            show();
          }
        }

        @Override
        public void onConfigureFailed (@NonNull CameraCaptureSession session) {
          fail(opening, "can't configure", null);
        }
      };
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        final SessionConfiguration configuration = new SessionConfiguration(SessionConfiguration.SESSION_REGULAR,
          Collections.singletonList(new OutputConfiguration(surface)), command -> post(command, 0), callback);
        configuration.setSessionParameters(request.build());
        camera.createCaptureSession(configuration);
      } else {
        camera.createCaptureSession(Collections.singletonList(surface), callback, getCameraHandler());
      }
    } catch (Throwable t) {
      fail(opening, "can't start", t);
    }
  }

  private CaptureRequest.Builder createRequest (CameraDevice camera) throws Exception {
    final XgramRoundLenses.Lens lens = this.lens;
    final CaptureRequest.Builder request = camera.createCaptureRequest(CameraDevice.TEMPLATE_RECORD);
    request.addTarget(surface);
    request.set(CaptureRequest.CONTROL_MODE, CameraMetadata.CONTROL_MODE_AUTO);
    if (lens.focusMode != -1) {
      request.set(CaptureRequest.CONTROL_AF_MODE, lens.focusMode);
    }
    if (lens.frameRate != null) {
      request.set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, lens.frameRate);
    }
    // As in Android's old interface: only the front camera, which is held in a hand
    request.set(CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE, lens.isFront && lens.canStabilize ?
      CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_ON : CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_OFF);
    setZoom(request);
    return request;
  }

  private void setZoom (CaptureRequest.Builder request) {
    final XgramRoundLenses.Lens lens = this.lens;
    if (lens.hasZoomRatio && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      request.set(CaptureRequest.CONTROL_ZOOM_RATIO, zoomRatio);
    } else if (lens.maxZoom > 1f) {
      final int width = Math.round(lens.active.width() / zoomRatio), height = Math.round(lens.active.height() / zoomRatio);
      final int left = (lens.active.width() - width) / 2, top = (lens.active.height() - height) / 2;
      request.set(CaptureRequest.SCALER_CROP_REGION, new Rect(left, top, left + width, top + height));
    }
  }

  /** The camera's pictures from now on, with the zoom as it is set. */
  private void show () {
    final CameraCaptureSession session = this.session;
    final CaptureRequest.Builder request = this.request;
    if (session == null || request == null) {
      return;
    }
    final int opening = this.opening;
    try {
      setZoom(request);
      session.setRepeatingRequest(request.build(), hasPicture ? null : new CameraCaptureSession.CaptureCallback() {
        @Override
        public void onCaptureCompleted (@NonNull CameraCaptureSession session, @NonNull CaptureRequest request, @NonNull TotalCaptureResult result) {
          if (opening == XgramRoundCamera.this.opening && !hasPicture) {
            hasPicture = true;
            previousCamera = -1;
            failures = 0;
            if (side != null && lens == side.wide) {
              wideLensFailures = 0;
            }
            manager.onRenderedFirstFrame();
          }
        }
      }, getCameraHandler());
    } catch (Throwable t) {
      Log.w(Log.TAG_CAMERA, "XGram: can't show the camera", t); // still no picture: the timeout takes care of it
    }
  }

  /** The camera of this opening is gone or never came. */
  private void fail (int opening, String reason, @Nullable Throwable t) {
    post(() -> {
      if (opening != this.opening || !isCameraActive) {
        return;
      }
      Log.w(Log.TAG_CAMERA, "XGram: round video camera: %s", t, reason);
      if (side != null && side.wide != null && lens == side.wide) {
        // The phone doesn't let apps use its wide-angle camera: on with the usual one
        wideLensFailed = true;
        wideLensFailures++;
        reopen();
      } else if (previousCamera != -1) {
        // The other side didn't come: the recording goes on with the one it had
        final int back = previousCamera;
        previousCamera = -1;
        changeSide(back);
      } else if (!xgramIsCapturing()) {
        setCameraActive(false);
        manager.switchToLegacyApi();
      }
    }, 0);
  }

  @Override
  protected void closeCamera () {
    opening++;
    if (!isChangingLens) {
      manager.resetRenderState(false);
    }
    session = null;
    request = null;
    final CameraDevice device = this.device;
    this.device = null;
    if (device != null) {
      try {
        device.close();
      } catch (Throwable t) {
        Log.w(Log.TAG_CAMERA, "XGram: can't close the camera", t);
      }
    }
    if (surface != null) {
      surface.release();
      surface = null;
    }
    setCameraDeviceFeatures(null);
  }

  // Which way up

  @Override
  protected int calculateDisplayOrientation () {
    final XgramRoundLenses.Lens lens = this.lens;
    if (lens == null) {
      return 0;
    }
    return lens.isFront ? (360 - (lens.sensorOrientation + mDisplayOrientation) % 360) % 360 : (lens.sensorOrientation - mDisplayOrientation + 360) % 360;
  }

  private boolean isTurned () {
    return calculateDisplayOrientation() % 180 != 0;
  }

  /**
   * The pictures stand upright for the phone held upright, and aren't turned with the screen as Android's old interface
   * does it (Camera.setDisplayOrientation): that is done here, on the way from the screen to the picture.
   */
  @Override
  public void xgramTurn (float[] matrix) {
    final int degrees = mDisplayOrientation;
    if (degrees != 0) {
      Matrix.translateM(matrix, 0, .5f, .5f, 0f);
      Matrix.rotateM(matrix, 0, -degrees, 0f, 0f, 1f);
      Matrix.translateM(matrix, 0, -.5f, -.5f, 0f);
    }
  }

  @Override
  protected int getCameraOutputWidth () {
    return size != null ? size.getWidth() : 0;
  }

  @Override
  protected int getCameraOutputHeight () {
    return size != null ? size.getHeight() : 0;
  }

  @Override
  protected int getSensorOrientation () {
    return lens != null ? lens.sensorOrientation : 0;
  }

  // Not for round videos

  /** The size of the pictures doesn't follow the view: nothing to open again when that is laid out. */
  @Override
  protected boolean xgramFollowsViewSize () {
    return false;
  }

  @Override
  public boolean isVideoRecordSupported () {
    return true;
  }

  @Override
  protected void onPreviewSizeChanged (int newWidth, int newHeight) { }

  @Override
  protected void onDisplayOrientationChanged () { }

  @Override
  protected void onForcedOrientationChange () { }

  @Override
  protected void onResetRequestedSettings () { }

  @Override
  protected void onFlashModeChange (int newFlashMode) { }

  @Override
  protected void onTakePhoto (int trimWidth, int trimHeight, int orientation) {
    manager.onTakeMediaError(false);
  }

  @Override
  protected void onStartVideoCapture () {
    throw new UnsupportedOperationException();
  }

  @Override
  protected void onFinishVideoCapture (boolean saveFile, RunnableData<ImageGalleryFile> callback) { }
}
