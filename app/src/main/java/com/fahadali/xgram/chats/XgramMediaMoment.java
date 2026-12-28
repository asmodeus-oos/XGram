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

import android.net.Uri;
import android.text.Editable;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.drinkless.tdlib.TdApi;
import org.thunderdog.challegram.R;
import org.thunderdog.challegram.component.chat.InputView;
import org.thunderdog.challegram.core.Lang;
import org.thunderdog.challegram.data.TGMessage;
import org.thunderdog.challegram.mediaview.MediaViewController;
import org.thunderdog.challegram.mediaview.data.MediaItem;
import org.thunderdog.challegram.navigation.ViewController;
import org.thunderdog.challegram.player.TGPlayerController;
import org.thunderdog.challegram.telegram.Tdlib;
import org.thunderdog.challegram.telegram.TdlibUi;
import org.thunderdog.challegram.tool.Strings;
import org.thunderdog.challegram.tool.UI;
import org.thunderdog.challegram.ui.MessagesController;
import org.thunderdog.challegram.util.StringList;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import me.vkryl.core.collection.IntList;
import tgx.td.data.MessageWithProperties;

/**
 * Reply at 0:34: a reply to a video, a voice message, a round video or a song at the moment that plays. The time goes first in
 * the text ("0:34 ..."), which Telegram marks in every app; a tap on such a time, in anybody's message, plays from there.
 */
public final class XgramMediaMoment {
  private XgramMediaMoment () { }

  // Replying

  private static @Nullable TdApi.Message offered;
  private static int offeredSecond;

  @NonNull
  public static String label (int second) {
    return Lang.getString(R.string.XgramReplyAtMoment, Strings.buildDuration(second));
  }

  /** Right after Reply, while something of this message plays or is paused past its first second. */
  public static void fill (@NonNull MessagesController m, @NonNull TGMessage msg, @NonNull IntList ids, @NonNull IntList icons, @NonNull StringList strings) {
    // An open menu is asked for its options again (More): the moment stays the one it shows, though the message plays on
    if (!(m.xgramIsMenuOpen() && offered != null && offered.chatId == msg.getChatId() && msg.getMessage(offered.id) != null)) {
      offered = null;
      for (TdApi.Message message : msg.getAllMessages()) {
        final long position = positionOf(msg, message);
        if (position >= 1000L) {
          offered = message;
          offeredSecond = (int) (position / 1000L);
          break;
        }
      }
    }
    if (offered != null) {
      ids.append(R.id.btn_xgramReplyAtMoment);
      strings.append(label(offeredSecond));
      icons.append(R.drawable.baseline_schedule_24); // follows the icon pack; the sending clock does not
    }
  }

  private static long positionOf (@NonNull TGMessage msg, @NonNull TdApi.Message message) {
    switch (message.content.getConstructor()) {
      case TdApi.MessageVideo.CONSTRUCTOR:
        return XgramInlineVideo.positionOf(message);
      case TdApi.MessageVoiceNote.CONSTRUCTOR:
      case TdApi.MessageVideoNote.CONSTRUCTOR:
      case TdApi.MessageAudio.CONSTRUCTOR: {
        final TGPlayerController player = msg.tdlib().context().player();
        return player.getPlayState(msg.tdlib(), message) != TGPlayerController.STATE_NONE ? player.getPlayPosition(msg.tdlib(), message) : -1;
      }
      default:
        return -1;
    }
  }

  /** The option was picked: the time it was opened with, not where the message plays by now. */
  public static void replyFromMenu (@NonNull MessagesController c) {
    final TdApi.Message message = offered;
    offered = null;
    if (message != null) {
      reply(c, message, offeredSecond, 0L);
    }
  }

  /** @param delay before the keyboard opens: the media viewer closes first */
  public static void reply (@NonNull MessagesController c, @NonNull TdApi.Message message, int second, long delay) {
    c.tdlib().getMessageProperties(message, properties -> c.tdlib().ui().post(() -> {
      if (properties == null || c.isDestroyed()) {
        return;
      }
      c.showReply(new MessageWithProperties(message, properties), null, 0, "", true, false);
      final InputView input = c.xgramInputView();
      if (input != null) {
        putTime(input, second);
      }
      UI.post(() -> {
        if (!c.isDestroyed()) {
          c.showKeyboard();
        }
      }, delay);
    }));
  }

  private static final Pattern TIME = Pattern.compile("^\\d{1,3}(?::\\d{2}){1,2} ");

  /** In front of what is written already; another time that was there goes. */
  private static void putTime (@NonNull InputView input, int second) {
    final Editable text = input.getText();
    if (text == null) {
      return;
    }
    final String time = Strings.buildDuration(second) + " ";
    final Matcher matcher = TIME.matcher(text);
    if (matcher.find()) {
      text.replace(0, matcher.end(), time);
    } else {
      text.insert(0, time);
    }
    input.setSelection(text.length());
  }

  // A tap on a time

  /** {@code second} was tapped in the text of {@code from}: its own media plays from there, or that of the message it answers. */
  public static void open (@NonNull TGMessage from, int second) {
    final Tdlib tdlib = from.tdlib();
    TdApi.Message message = XgramQuote.textMessage(from);
    if (message == null) {
      message = from.getMessage();
    }
    final ViewController<?> context = from.controller();
    if (play(context, tdlib, message, second)) {
      return;
    }
    if (!(message.replyTo instanceof TdApi.MessageReplyToMessage)) {
      return;
    }
    tdlib.send(new TdApi.GetRepliedMessage(message.chatId, message.id), (replied, error) -> tdlib.ui().post(() -> {
      if (context.isDestroyed()) {
        return;
      }
      if (replied == null) {
        UI.showToast(R.string.MessageNotFound, Toast.LENGTH_SHORT);
      } else {
        play(context, tdlib, replied, second);
      }
    }));
  }

  private static boolean play (@NonNull ViewController<?> context, @NonNull Tdlib tdlib, @NonNull TdApi.Message message, int second) {
    if (message.selfDestructType != null) {
      return false; // to be watched once, from its start
    }
    switch (message.content.getConstructor()) {
      case TdApi.MessageVideo.CONSTRUCTOR: {
        final MediaItem item = MediaItem.valueOf(context.context(), tdlib, message);
        if (item == null) {
          return false;
        }
        XgramInlineVideo.stop(); // no second sound under the viewer
        XgramInlineVideo.startViewerAt(item.getTargetFile(), clamp(second, ((TdApi.MessageVideo) message.content).video.duration));
        MediaViewController.openFromMedia(context, item, new TdApi.SearchMessagesFilterPhotoAndVideo(), false);
        return true;
      }
      case TdApi.MessageVoiceNote.CONSTRUCTOR:
        return playTrack(context, tdlib, message, second, ((TdApi.MessageVoiceNote) message.content).voiceNote.duration);
      case TdApi.MessageAudio.CONSTRUCTOR:
        return playTrack(context, tdlib, message, second, ((TdApi.MessageAudio) message.content).audio.duration);
      case TdApi.MessageVideoNote.CONSTRUCTOR:
        return playTrack(context, tdlib, message, second, ((TdApi.MessageVideoNote) message.content).videoNote.duration);
      case TdApi.MessageText.CONSTRUCTOR: {
        final TdApi.LinkPreview preview = ((TdApi.MessageText) message.content).linkPreview;
        final String url = preview != null ? youTubeAt(preview.url, second) : null;
        if (url == null) {
          return false;
        }
        tdlib.ui().openUrl(context, url, new TdlibUi.UrlOpenParameters());
        return true;
      }
      default:
        return false;
    }
  }

  private static long clamp (int second, int duration) {
    return Math.max(0, duration > 0 ? Math.min(second, duration - 1) : second) * 1000L;
  }

  private static boolean playTrack (@NonNull ViewController<?> context, @NonNull Tdlib tdlib, @NonNull TdApi.Message message, int second, int duration) {
    final TGPlayerController player = tdlib.context().player();
    final long position = clamp(second, duration);
    final boolean isRound = message.content.getConstructor() == TdApi.MessageVideoNote.CONSTRUCTOR;
    if (player.getPlayState(tdlib, message) != TGPlayerController.STATE_PLAYING) {
      player.playPauseMessage(tdlib, message, null);
    }
    if (isRound) {
      context.context().getRoundVideoController().xgramSeekTo(position);
    } else {
      tdlib.context().audio().seekTo(position, duration * 1000L);
    }
    return true;
  }

  /** The video's link with the time in it, null when it isn't one of YouTube's. */
  @Nullable
  private static String youTubeAt (@Nullable String url, int second) {
    if (url == null) {
      return null;
    }
    final Uri uri = Uri.parse(url);
    final String host = uri.getHost();
    if (host == null || !(host.equals("youtu.be") || host.equals("youtube.com") || host.endsWith(".youtube.com"))) {
      return null;
    }
    final Uri.Builder builder = uri.buildUpon().clearQuery();
    for (String name : uri.getQueryParameterNames()) {
      if (!name.equals("t") && !name.equals("start")) {
        builder.appendQueryParameter(name, uri.getQueryParameter(name));
      }
    }
    return builder.appendQueryParameter("t", Integer.toString(second)).build().toString();
  }
}
