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
package com.fahadali.xgram.files

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.fahadali.xgram.chats.XgramHiddenChats
import com.fahadali.xgram.chats.XgramQuote
import com.fahadali.xgram.xdrive.XDriveIndex
import com.fahadali.xgram.xdrive.XDriveItems
import com.fahadali.xgram.xdrive.XDriveTransfers
import org.drinkless.tdlib.TdApi
import org.thunderdog.challegram.data.TD
import org.thunderdog.challegram.telegram.FileUpdateListener
import org.thunderdog.challegram.telegram.Tdlib

/**
 * What you are sending, from all chats: how far each file is, and those that couldn't be sent, until they are sent again or
 * removed. It is on the page of the downloads (compose/pages/DownloadsPage.kt), where files, videos, music and pictures stay after
 * that ([XgramSentFiles]), and in the ring over the chat list ([XgramDownloads]). TDLib has no list of its own for this: it tells about every message as it is sent, and once more after a
 * restart about those still on their way, so they are kept here while the app runs. One per account. Main thread.
 */
@Stable
class XgramUploads private constructor(private val tdlib: Tdlib) : FileUpdateListener {
  @Stable
  class Upload internal constructor(message: TdApi.Message, messageId: Long, internal val fileId: Int) {
    val key: String = "s:" + message.chatId + ":" + messageId
    val chatId: Long = message.chatId
    var message by mutableStateOf(message)
      internal set
    /** Kept here: Telegram X writes the new id into the message itself once it is sent, on TDLib's thread. */
    var id: Long = messageId
      internal set
    var sent by mutableLongStateOf(0L)
      internal set
    var size by mutableLongStateOf(0L)
      internal set
    /** Why it couldn't be sent, or null: it is on its way. */
    var error by mutableStateOf<String?>(null)
      internal set
    /** Not where Stars have to be paid for it: its chat asks for them. */
    val canRetry: Boolean get() = (message.sendingState as? TdApi.MessageSendingStateFailed)?.let { it.canRetry && it.requiredPaidMessageStarCount == 0L } == true
    val progress: Float get() = if (size > 0L) (sent.toDouble() / size).toFloat().coerceIn(0f, 1f) else 0f
  }

  /** In the order they are sent. */
  val items = mutableStateListOf<Upload>()

  /** What was sent since the first of those on their way, and how many: their progress together doesn't jump back when one is done. */
  var done by mutableLongStateOf(0L)
    private set
  var doneCount by mutableIntStateOf(0)
    private set

  /** Bytes sent since the app started, for the speed. */
  var bytes = 0L
    private set

  private fun find(chatId: Long, messageId: Long): Upload? = items.firstOrNull { it.id == messageId && it.chatId == chatId }

  private fun isHidden(chatId: Long): Boolean = XgramHiddenChats.isHidden(tdlib, chatId) || tdlib.hasPasscode(chatId)

  private fun add(message: TdApi.Message, messageId: Long, file: TdApi.File) {
    if (find(message.chatId, messageId) != null || isHidden(message.chatId)) return
    val upload = Upload(message, messageId, file.id)
    read(upload, file)
    items.add(upload)
    tdlib.listeners().addFileListener(file.id, this)
    changed()
  }

  private fun remove(upload: Upload) {
    items.remove(upload)
    if (items.none { it.fileId == upload.fileId }) tdlib.listeners().removeFileListener(upload.fileId, this)
  }

  private fun read(upload: Upload, file: TdApi.File) {
    upload.size = maxOf(file.size, file.expectedSize)
    upload.sent = if (file.remote?.isUploadingCompleted == true) upload.size else file.remote?.uploadedSize ?: 0L
  }

  /** The ring over the chat list follows. [isSent]: the last one arrived, it wasn't stopped. */
  private fun changed(isSent: Boolean = false) {
    var total = done
    var sent = done
    var isRunning = false
    for (upload in items) {
      if (upload.error != null || isHidden(upload.chatId)) continue
      isRunning = true
      total += maxOf(upload.size, upload.sent)
      sent += upload.sent
    }
    if (!isRunning) {
      done = 0L
      doneCount = 0
    }
    XgramDownloads.onUploads(tdlib, isRunning, total, sent, isSent)
  }

  override fun onUpdateFile(updateFile: TdApi.UpdateFile) {
    val file = updateFile.file
    tdlib.ui().post {
      var isChanged = false
      for (upload in items) {
        if (upload.fileId != file.id || upload.error != null) continue
        val before = upload.sent
        read(upload, file)
        bytes += (upload.sent - before).coerceAtLeast(0L)
        isChanged = true
      }
      if (isChanged) changed()
    }
  }

  private fun onSent(message: TdApi.Message, messageId: Long, oldMessageId: Long) {
    val upload = find(message.chatId, oldMessageId) ?: return
    remove(upload)
    if (isKept(message) && message.schedulingState == null) { // a scheduled one goes out later, as another message
      XgramSentFiles.add(tdlib.id(), message.chatId, messageId)
      sentListeners.forEach { it.onSent(message) }
    }
    done += upload.size
    doneCount++
    changed(true)
  }

  private fun onFailed(message: TdApi.Message, messageId: Long, file: TdApi.File, oldMessageId: Long, error: TdApi.Error) {
    if (find(message.chatId, oldMessageId) == null) add(message, messageId, file)
    val upload = find(message.chatId, oldMessageId) ?: find(message.chatId, messageId) ?: return
    upload.message = message
    upload.id = messageId
    upload.error = TD.toErrorString(error)
    changed()
  }

  private fun onDeleted(chatId: Long, messageIds: LongArray) {
    if (XgramSentFiles.remove(tdlib.id(), chatId, messageIds)) sentListeners.forEach { it.onSentGone(chatId, messageIds) }
    val gone = items.filter { it.chatId == chatId && it.id in messageIds }
    if (gone.isEmpty()) return
    gone.forEach { remove(it) }
    changed()
  }

  private fun clear() {
    if (items.isEmpty()) return
    items.toList().forEach { remove(it) }
    changed()
  }

  // What was sent stays on the page

  interface SentListener {
    fun onSent(message: TdApi.Message)
    fun onSentGone(chatId: Long, messageIds: LongArray)
  }

  private val sentListeners = ArrayList<SentListener>()

  fun addSentListener(listener: SentListener) {
    sentListeners.add(listener)
  }

  fun removeSentListener(listener: SentListener) {
    sentListeners.remove(listener)
  }

  /** What was sent, chat by chat as TDLib finds it; [onDone] once that is all. Those deleted meanwhile leave the list. */
  fun loadSent(onFound: (TdApi.Message) -> Unit, onDone: () -> Unit) {
    val ids = XgramSentFiles.ids(tdlib.id())
    val asks = ids.indices.step(2).groupBy({ ids[it] }, { ids[it + 1] }).flatMap { (chatId, messageIds) -> messageIds.chunked(100).map { chatId to it.toLongArray() } }
    var left = asks.size
    if (left == 0) {
      onDone()
      return
    }
    asks.forEach { (chatId, messageIds) ->
      tdlib.send(TdApi.GetMessages(chatId, messageIds), Tdlib.ResultHandler<TdApi.Messages> { result, _ ->
        tdlib.ui().post {
          val found = result?.messages
          if (found != null && found.size == messageIds.size) { // else there is no connection, or the chat isn't known now
            val gone = messageIds.filterIndexed { i, _ -> found[i] == null }
            if (gone.isNotEmpty()) XgramSentFiles.remove(tdlib.id(), chatId, gone.toLongArray())
            val still = XgramSentFiles.ids(tdlib.id()).toHashSet() // cleared while it was asked
            found.forEach { if (it != null && it.id in still && isKept(it)) onFound(it) }
          }
          if (--left == 0) onDone()
        }
      })
    }
  }

  /** Off the page; the message and the file stay where they are. */
  fun forget(message: TdApi.Message) {
    XgramSentFiles.remove(tdlib.id(), message.chatId, longArrayOf(message.id))
  }

  fun forgetAll() = XgramSentFiles.clear(tdlib.id())

  /** Sends one that failed again, with the others of its album that failed: sent one by one, they would arrive apart. */
  fun retry(upload: Upload) {
    val album = upload.message.mediaAlbumId
    val ids = items.filter { it === upload || (album != 0L && it.chatId == upload.chatId && it.message.mediaAlbumId == album && it.error != null && it.canRetry) }
      .map { it.id }.sorted().toLongArray()
    if (upload.chatId == tdlib.selfChatId()) {
      XDriveTransfers.of(tdlib).retry(ids, upload.message) // into the folder they were meant for
    } else {
      XgramQuote.resend(tdlib, upload.chatId, ids)
    }
  }

  /** Stops it, or removes one that failed: its message goes. */
  fun cancel(upload: Upload) = tdlib.deleteMessages(upload.chatId, longArrayOf(upload.id), true)

  companion object {
    private val all = HashMap<Int, XgramUploads>()

    @JvmStatic
    fun of(tdlib: Tdlib): XgramUploads = all[tdlib.id()]?.takeIf { it.tdlib === tdlib } ?: XgramUploads(tdlib).also { all[tdlib.id()] = it }

    // TDLib thread

    /** Not from secret, hidden and locked chats, as with the downloads: the files' names and pictures stay in them. */
    private fun fileOf(message: TdApi.Message): TdApi.File? =
      if (XgramDownloads.isSecret(message.chatId) || XDriveIndex.isIndexDocument(message)) null else XDriveItems.fileOf(message)

    /** Worth finding again, as with the downloads, and pictures: you look for them where you sent them. Not voice and round messages. */
    private fun isKept(message: TdApi.Message): Boolean = message.content is TdApi.MessagePhoto || XgramDownloads.isListed(message)

    /** A message begins its way. One whose file Telegram has already (forwarded, sent before) has nothing to upload. */
    @JvmStatic
    fun onSending(tdlib: Tdlib, message: TdApi.Message) {
      if (message.sendingState !is TdApi.MessageSendingStatePending) return
      val file = fileOf(message) ?: return
      val messageId = message.id
      if (file.remote?.isUploadingCompleted != true) tdlib.ui().post { of(tdlib).add(message, messageId, file) }
    }

    @JvmStatic
    fun onSent(tdlib: Tdlib, update: TdApi.UpdateMessageSendSucceeded) {
      val message = update.message
      val messageId = message.id
      tdlib.ui().post { of(tdlib).onSent(message, messageId, update.oldMessageId) }
    }

    @JvmStatic
    fun onFailed(tdlib: Tdlib, update: TdApi.UpdateMessageSendFailed) {
      val file = fileOf(update.message) ?: return
      val messageId = update.message.id
      tdlib.ui().post { of(tdlib).onFailed(update.message, messageId, file, update.oldMessageId, update.error) }
    }

    @JvmStatic
    fun onDeleted(tdlib: Tdlib, chatId: Long, messageIds: LongArray) = tdlib.ui().post { of(tdlib).onDeleted(chatId, messageIds) }

    /** TDLib was closed (also when you log out); it tells again what is still on its way once it is back. */
    @JvmStatic
    fun onClosed(tdlib: Tdlib) = tdlib.ui().post { of(tdlib).clear() }
  }
}
