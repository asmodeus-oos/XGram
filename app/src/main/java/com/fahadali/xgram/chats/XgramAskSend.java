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

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ImageDecoder;
import android.graphics.drawable.Animatable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.UiThread;
import androidx.annotation.WorkerThread;

import com.fahadali.xgram.XgramSettings;
import com.fahadali.xgram.appearance.XgramExpressive;

import org.drinkless.tdlib.TdApi;
import org.thunderdog.challegram.Log;
import org.thunderdog.challegram.R;
import org.thunderdog.challegram.component.sticker.TGStickerObj;
import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.data.TD;
import org.thunderdog.challegram.loader.ImageFile;
import org.thunderdog.challegram.loader.ImageReceiver;
import org.thunderdog.challegram.loader.gif.GifFile;
import org.thunderdog.challegram.loader.gif.GifReceiver;
import org.thunderdog.challegram.navigation.ViewController;
import org.thunderdog.challegram.telegram.Tdlib;
import org.thunderdog.challegram.tool.Screen;
import org.thunderdog.challegram.tool.UI;

import java.util.ArrayDeque;

import me.vkryl.core.lambda.FutureBool;

/**
 * XGram: Ask before sending (Message box and sending): a tapped sticker or GIF is shown on a sheet with Cancel and Send
 * first. Send in the menu of a held one is an answer already and doesn't ask. Voice and video messages have no sheet:
 * letting go opens the preview they already have (RecordAudioVideoController.finishRecording).
 */
public final class XgramAskSend {
  /** What is sent right now was already confirmed. Main thread only. */
  private static boolean confirmed;
  private static final long ASK_AGAIN_AFTER = 400L;
  private static long lastAsked;
  private static final ArrayDeque<Object> fromKeyboard = new ArrayDeque<>();

  private XgramAskSend () { }

  /** {@code send} sends without a question; returns what it returns. */
  @UiThread
  public static boolean withoutAsking (@NonNull FutureBool send) {
    final boolean before = confirmed;
    confirmed = true;
    try {
      return send.getBoolValue();
    } finally {
      confirmed = before;
    }
  }

  @UiThread
  public static boolean asks (@Nullable TdApi.Sticker sticker) {
    // a custom emoji goes in the message box, not in the chat
    return !confirmed && sticker != null && !(sticker.fullType instanceof TdApi.StickerFullTypeCustomEmoji) && XgramSettings.instance().askSendStickers();
  }

  @UiThread
  public static boolean asks (@Nullable TdApi.Animation animation) {
    return !confirmed && animation != null && XgramSettings.instance().askSendGifs();
  }

  /** What the phone's keyboard sends: its stickers and GIFs, not a photo. */
  public static boolean asksFromKeyboard (@NonNull TdApi.InputMessageContent content) {
    return content instanceof TdApi.InputMessageSticker ? XgramSettings.instance().askSendStickers() :
      content instanceof TdApi.InputMessageAnimation && XgramSettings.instance().askSendGifs();
  }

  @UiThread
  public static void show (@NonNull ViewController<?> c, @NonNull TdApi.Sticker sticker, @NonNull Runnable send) {
    final TdlibPreview preview = new TdlibPreview(c.context(), c.tdlib(), sticker, null);
    preview.setContentDescription(sticker.emoji);
    ask(c, false, preview, send);
  }

  @UiThread
  public static void show (@NonNull ViewController<?> c, @NonNull TdApi.Animation animation, @NonNull Runnable send) {
    ask(c, true, new TdlibPreview(c.context(), c.tdlib(), null, animation), send);
  }

  /** {@code picture} from {@link #decode}, or null: the question alone. */
  @UiThread
  public static void show (@NonNull ViewController<?> c, boolean isGif, @Nullable Drawable picture, @NonNull Runnable send) {
    ask(c, isGif, picture != null ? new DrawablePreview(c.context(), picture, isGif) : null, send);
  }

  private static void ask (ViewController<?> c, boolean isGif, @Nullable Preview preview, Runnable send) {
    final long now = SystemClock.uptimeMillis();
    if (lastAsked != 0 && now - lastAsked < ASK_AGAIN_AFTER) {
      return; // a double tap: one sheet
    }
    lastAsked = now;
    final String question = Lang.getString(isGif ? R.string.XgramAskSendGif : R.string.XgramAskSendSticker);
    final boolean isExpressive = XgramExpressive.isEnabled();
    final ViewController.Options.Builder b = new ViewController.Options.Builder();
    if (isExpressive) {
      b.title(question);
    } else {
      b.info(question);
    }
    final ViewController.Options options = b
      .item(new ViewController.OptionItem(R.id.btn_send, Lang.getString(R.string.Send), ViewController.OptionColor.BLUE, R.drawable.deproko_baseline_send_24))
      .cancelItem()
      .build()
      .xgramSetSheetOnly()
      .xgramSetPicture(preview);
    options.setIgnoreOtherPopUps(true); // over an open sticker pack, which stays after Cancel
    final boolean[] isAnswered = new boolean[1]; // the sheet still takes taps while it goes away
    c.showOptions(options, (itemView, id) -> {
      if (id == R.id.btn_send && !isAnswered[0]) {
        isAnswered[0] = true;
        send.run();
      }
      return true;
    });
  }

  /**
   * What the phone's keyboard gave can only be read while its {@code InputContentInfo} is around: the last ones stay,
   * for the sheet and for the upload after it.
   */
  @UiThread
  public static void hold (@NonNull Object contentInfo) {
    fromKeyboard.addLast(contentInfo);
    if (fromKeyboard.size() > 4) {
      fromKeyboard.removeFirst();
    }
  }

  /** The keyboard's sticker or GIF, moving when it can. Null when this phone can't read it. */
  @WorkerThread
  public static @Nullable Drawable decode (@NonNull Uri uri) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
      return null;
    }
    try {
      return ImageDecoder.decodeDrawable(ImageDecoder.createSource(UI.getContext().getContentResolver(), uri), (decoder, info, source) -> {
        final int largest = Math.max(info.getSize().getWidth(), info.getSize().getHeight());
        final int needed = Screen.dp(GIF_HEIGHT);
        if (largest > needed * 2) {
          decoder.setTargetSampleSize(largest / needed);
        }
      });
    } catch (Throwable t) {
      Log.e("XGram: no picture of what the keyboard sends", t);
      return null;
    }
  }

  // The picture on the sheet

  private static final float STICKER_HEIGHT = 148f;
  private static final float GIF_HEIGHT = 196f;

  /** The sticker or the GIF in the middle of the sheet's width, in its own proportions. */
  private abstract static class Preview extends View {
    private final int padTop = Screen.dp(XgramExpressive.isEnabled() ? 10f : 16f), padBottom = Screen.dp(8f);
    final int radius;
    private final float ratio;
    int left, top, right, bottom;

    Preview (Context context, boolean isGif, int width, int height) {
      super(context);
      this.radius = isGif ? Screen.dp(16f) : 0;
      this.ratio = width > 0 && height > 0 ? Math.max(.4f, Math.min(3f, (float) width / (float) height)) : 1f;
      // on a low window (a phone on its side) it leaves room for the buttons
      final int picture = Math.min(Screen.dp(isGif ? GIF_HEIGHT : STICKER_HEIGHT), (int) (Screen.currentHeight() * .35f));
      setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, padTop + picture + padBottom));
    }

    @Override
    protected void onSizeChanged (int w, int h, int oldw, int oldh) {
      super.onSizeChanged(w, h, oldw, oldh);
      final float boxWidth = Math.max(0, w - Screen.dp(32f)), boxHeight = Math.max(0, h - padTop - padBottom);
      final float width = Math.min(boxWidth, boxHeight * ratio), height = ratio > 0f ? width / ratio : 0f;
      left = Math.round((w - width) / 2f);
      top = Math.round(padTop + (boxHeight - height) / 2f);
      right = Math.round(left + width);
      bottom = Math.round(top + height);
      onLayoutPicture();
    }

    abstract void onLayoutPicture ();
  }

  /** From Telegram: a sticker, or a GIF over its thumbnail. */
  @SuppressLint("ViewConstructor")
  private static final class TdlibPreview extends Preview {
    private final ImageReceiver preview, image;
    private final GifReceiver gif;
    private final @Nullable ImageFile previewFile, imageFile;
    private final @Nullable GifFile gifFile;
    private final boolean hasPlaceholder;

    TdlibPreview (Context context, Tdlib tdlib, @Nullable TdApi.Sticker sticker, @Nullable TdApi.Animation animation) {
      super(context, animation != null, animation != null ? animation.width : sticker != null ? sticker.width : 0, animation != null ? animation.height : sticker != null ? sticker.height : 0);
      this.preview = new ImageReceiver(this, radius);
      this.image = new ImageReceiver(this, radius);
      this.gif = new GifReceiver(this);
      this.gif.setRadius(radius);
      this.hasPlaceholder = animation != null;
      if (animation != null) {
        this.previewFile = animation.thumbnail != null ? TD.toImageFile(tdlib, animation.thumbnail) : null;
        if (previewFile != null) {
          previewFile.setScaleType(ImageFile.CENTER_CROP);
        }
        this.imageFile = null;
        this.gifFile = new GifFile(tdlib, animation);
        this.gifFile.setScaleType(ImageFile.CENTER_CROP);
      } else {
        final TGStickerObj obj = new TGStickerObj(tdlib, sticker, null, sticker != null ? sticker.fullType : null);
        this.previewFile = obj.getImage();
        this.imageFile = obj.getFullImage();
        this.gifFile = obj.getFullAnimation();
      }
    }

    @Override
    void onLayoutPicture () {
      preview.setBounds(left, top, right, bottom);
      image.setBounds(left, top, right, bottom);
      gif.setBounds(left, top, right, bottom);
    }

    @Override
    protected void onAttachedToWindow () {
      super.onAttachedToWindow();
      preview.attach();
      image.attach();
      gif.attach();
      preview.requestFile(previewFile);
      image.requestFile(imageFile);
      gif.requestFile(gifFile);
    }

    @Override
    protected void onDetachedFromWindow () {
      super.onDetachedFromWindow();
      preview.destroy();
      image.destroy();
      gif.destroy();
    }

    @Override
    protected void onDraw (@NonNull Canvas c) {
      final boolean isMoving = gifFile != null;
      if (isMoving ? gif.needPlaceholder() : image.needPlaceholder()) {
        if (hasPlaceholder && preview.needPlaceholder()) {
          preview.drawPlaceholder(c);
        }
        preview.draw(c);
      }
      if (isMoving) {
        gif.draw(c);
      } else {
        image.draw(c);
      }
    }
  }

  /** From the phone's keyboard, before it is a message. */
  @SuppressLint("ViewConstructor")
  private static final class DrawablePreview extends Preview {
    private final Drawable picture;
    private final android.graphics.Path shape = new android.graphics.Path();

    DrawablePreview (Context context, @NonNull Drawable picture, boolean isGif) {
      super(context, isGif, picture.getIntrinsicWidth(), picture.getIntrinsicHeight());
      this.picture = picture;
      picture.setCallback(this);
    }

    @Override
    void onLayoutPicture () {
      picture.setBounds(left, top, right, bottom);
      shape.rewind();
      shape.addRoundRect(new android.graphics.RectF(left, top, right, bottom), radius, radius, android.graphics.Path.Direction.CW);
    }

    @Override
    protected boolean verifyDrawable (@NonNull Drawable who) {
      return who == picture || super.verifyDrawable(who);
    }

    @Override
    protected void onAttachedToWindow () {
      super.onAttachedToWindow();
      if (picture instanceof Animatable) {
        ((Animatable) picture).start();
      }
    }

    @Override
    protected void onDetachedFromWindow () {
      super.onDetachedFromWindow();
      if (picture instanceof Animatable) {
        ((Animatable) picture).stop();
      }
    }

    @Override
    protected void onDraw (@NonNull Canvas c) {
      final int saved = c.save();
      if (radius > 0) {
        c.clipPath(shape);
      }
      picture.draw(c);
      c.restoreToCount(saved);
    }
  }
}
