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
@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.fahadali.xgram.compose.pages

import android.os.SystemClock
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.fahadali.xgram.appearance.XgramMotion
import com.fahadali.xgram.appearance.XgramR6B5Pages
import com.fahadali.xgram.chats.XgramHiddenChats
import com.fahadali.xgram.compose.ConfirmSpec
import com.fahadali.xgram.compose.LocalXgramHost
import com.fahadali.xgram.compose.XgramComposeHost
import com.fahadali.xgram.compose.ui.MaxPageWidth
import com.fahadali.xgram.compose.ui.SlideMenuRows
import com.fahadali.xgram.compose.ui.SwipeState
import com.fahadali.xgram.compose.ui.rememberPageSettled
import com.fahadali.xgram.compose.ui.rememberSwipeState
import com.fahadali.xgram.compose.ui.str
import com.fahadali.xgram.compose.ui.swipeAway
import com.fahadali.xgram.compose.ui.swipedRow
import com.fahadali.xgram.compose.ui.tgxIcon
import com.fahadali.xgram.files.XgramDownloads
import com.fahadali.xgram.files.XgramUploads
import com.fahadali.xgram.xdrive.XDriveActions
import com.fahadali.xgram.xdrive.XDriveItems
import com.fahadali.xgram.xdrive.XDriveTransfers
import kotlinx.coroutines.delay
import org.drinkless.tdlib.TdApi
import org.thunderdog.challegram.R
import org.thunderdog.challegram.core.Lang
import org.thunderdog.challegram.data.TD
import org.thunderdog.challegram.telegram.DownloadsListUpdateListener
import org.thunderdog.challegram.telegram.FileUpdateListener
import org.thunderdog.challegram.telegram.Tdlib
import org.thunderdog.challegram.telegram.TdlibManager
import org.thunderdog.challegram.tool.Strings

/** A file on the list. Its numbers change on the main thread, with TDLib's updates. */
@Stable
private class DownloadItem(entry: TdApi.FileDownload) {
  val fileId: Int = entry.fileId
  val key: String = "f:" + entry.fileId
  val message: TdApi.Message = entry.message
  val addDate: Int = entry.addDate

  /** The message's own file, which the player and the viewer look at too; null for one inside a link's preview, until it is read. */
  var file: TdApi.File? = XDriveItems.fileOf(entry.message)?.takeIf { it.id == entry.fileId }
    private set

  var completeDate by mutableIntStateOf(entry.completeDate)
  var isPaused by mutableStateOf(entry.isPaused)
  var loaded by mutableLongStateOf(0L)
    private set
  var size by mutableLongStateOf(0L)
    private set
  /** All of it is on this phone. */
  var isHere by mutableStateOf(entry.completeDate != 0)
    private set

  init {
    file?.let { read(it) }
  }

  val isFinished: Boolean get() = completeDate != 0 || isHere
  /** It was finished, and the file was cleared from the phone since. */
  val isGone: Boolean get() = completeDate != 0 && !isHere
  val isRunning: Boolean get() = !isFinished && !isPaused
  val progress: Float get() = if (size > 0L) (loaded.toDouble() / size).toFloat().coerceIn(0f, 1f) else 0f

  /** Returns how much came since the last time. */
  fun read(now: TdApi.File): Long {
    val mine = file
    if (mine == null) {
      file = now
    } else if (mine !== now) {
      mine.local = now.local
      mine.remote = now.remote
      mine.size = now.size
      mine.expectedSize = now.expectedSize
    }
    val before = loaded
    loaded = now.local.downloadedSize
    size = maxOf(now.size, now.expectedSize)
    isHere = TD.isFileLoaded(now)
    return (loaded - before).coerceAtLeast(0L)
  }
}

/** Bytes a second, evened out; 0 while nothing moves. */
@Stable
private class Speed {
  var value by mutableLongStateOf(0L)
    private set

  /** Runs while something is on its way; [moved]: all bytes so far. */
  suspend fun measure(moved: () -> Long) {
    try {
      var before = moved()
      var at = SystemClock.elapsedRealtime()
      while (true) {
        delay(1000)
        val now = SystemClock.elapsedRealtime()
        val total = moved()
        val last = (total - before) * 1000L / (now - at).coerceAtLeast(1L)
        value = if (value == 0L) last else (value * 6 + last * 4) / 10
        before = total
        at = now
      }
    } finally {
      value = 0L
    }
  }
}

@Stable
private class DownloadsState(val host: XgramComposeHost) : DownloadsListUpdateListener, FileUpdateListener, XgramHiddenChats.Listener {
  val tdlib: Tdlib = host.tdlib
  private val items = mutableStateMapOf<Int, DownloadItem>()
  private var isClosed = false

  var isLoaded by mutableStateOf(false)
    private set
  var searching by mutableStateOf(false)
  var query by mutableStateOf("")
  /** Goes up when chats are hidden or shown again. */
  private var hiddenChanges by mutableIntStateOf(0)

  val downSpeed = Speed()
  val upSpeed = Speed()
  /** Bytes that came since the page opened. */
  var received = 0L
    private set

  private fun isShown(chatId: Long): Boolean = !XgramHiddenChats.isHidden(tdlib, chatId) && !tdlib.hasPasscode(chatId)

  /** What you are sending. */
  val sending: XgramUploads = XgramUploads.of(tdlib)
  private val allUploads: List<XgramUploads.Upload> by derivedStateOf {
    hiddenChanges
    host.version // a chat may have got a passcode meanwhile
    sending.items.filter { isShown(it.chatId) }
  }
  val runningUploads: List<XgramUploads.Upload> by derivedStateOf { allUploads.filter { it.error == null } }
  val isAnySending: Boolean by derivedStateOf { runningUploads.isNotEmpty() }

  /** Newest first, without the files of hidden and locked chats: their names say what is in them. */
  private val all: List<DownloadItem> by derivedStateOf {
    hiddenChanges
    host.version
    items.values.filter { isShown(it.message.chatId) }
      .sortedWith(compareByDescending<DownloadItem> { if (it.isFinished && it.completeDate != 0) it.completeDate else it.addDate }.thenByDescending { it.fileId })
  }
  val isEmpty: Boolean by derivedStateOf { all.isEmpty() && allUploads.isEmpty() }
  val allActive: List<DownloadItem> by derivedStateOf { all.filter { !it.isFinished } }
  val isAnyRunning: Boolean by derivedStateOf { allActive.any { it.isRunning } }

  private val words: String get() = if (searching) query.trim() else ""

  private fun isFound(message: TdApi.Message, words: String): Boolean =
    words.isEmpty() || XDriveItems.shownTitle(message).contains(words, ignoreCase = true) || chatOf(message).contains(words, ignoreCase = true)

  private val shown: List<DownloadItem> by derivedStateOf {
    val words = words
    all.filter { isFound(it.message, words) }
  }
  val uploads: List<XgramUploads.Upload> by derivedStateOf {
    val words = words
    allUploads.filter { isFound(it.message, words) }
  }
  val active: List<DownloadItem> by derivedStateOf { shown.filter { !it.isFinished } }
  val finished: List<DownloadItem> by derivedStateOf { shown.filter { it.isFinished } }

  fun chatOf(message: TdApi.Message): String = tdlib.chatTitle(message.chatId) ?: ""

  fun open() {
    tdlib.listeners().subscribeToDownloadsListUpdates(this)
    XgramHiddenChats.addListener(this)
    load("")
  }

  fun close() {
    isClosed = true
    tdlib.listeners().unsubscribeFromDownloadsListUpdates(this)
    XgramHiddenChats.removeListener(this)
    items.keys.toList().forEach { tdlib.listeners().removeFileListener(it, this) }
  }

  fun closeSearch() {
    searching = false
    query = ""
  }

  private fun post(act: () -> Unit) {
    tdlib.ui().post { if (!isClosed) act() }
  }

  private fun load(offset: String) {
    tdlib.send(TdApi.SearchFileDownloads("", false, false, offset, 100), Tdlib.ResultHandler<TdApi.FoundFileDownloads> { result, _ ->
      post {
        result?.files?.forEach { if (it != null) put(it) }
        val next = result?.nextOffset
        if (next.isNullOrEmpty()) isLoaded = true else load(next)
      }
    })
  }

  private fun put(entry: TdApi.FileDownload) {
    if (entry.message == null) return
    val item = DownloadItem(entry)
    if (item.isGone) return
    if (items.put(item.fileId, item) == null) tdlib.listeners().addFileListener(item.fileId, this)
    if (item.file == null) {
      tdlib.send(TdApi.GetFile(item.fileId), Tdlib.ResultHandler<TdApi.File> { file, _ ->
        if (file != null) post {
          item.read(file)
          if (item.isGone && items[item.fileId] === item) take(item.fileId)
        }
      })
    }
  }

  private fun take(fileId: Int) {
    if (items.remove(fileId) != null) tdlib.listeners().removeFileListener(fileId, this)
  }

  // Updates (TDLib thread)

  override fun updateFileAddedToDownloads(fileDownload: TdApi.FileDownload, counts: TdApi.DownloadedFileCounts) = post { put(fileDownload) }

  override fun updateFileDownload(fileId: Int, completeDate: Int, isPaused: Boolean, counts: TdApi.DownloadedFileCounts) = post {
    items[fileId]?.let {
      it.completeDate = completeDate
      it.isPaused = isPaused
    }
  }

  override fun updateFileRemovedFromDownloads(fileId: Int, counts: TdApi.DownloadedFileCounts) = post { take(fileId) }

  override fun onUpdateFile(updateFile: TdApi.UpdateFile) {
    val file = updateFile.file
    post {
      items[file.id]?.let {
        received += it.read(file)
        if (it.isGone) take(file.id) // TDLib takes it off its list as well
      }
    }
  }

  override fun onHiddenChatsChanged(accountId: Int, chatIds: LongArray) = post { hiddenChanges++ }

  // What the rows do

  fun pause(item: DownloadItem) {
    val file = item.file ?: return
    item.isPaused = true // at once, the update says the same
    stopInXDrive(item)
    XgramDownloads.pause(tdlib, file)
  }

  /** One that XDrive asked for: it knows then that you stopped it, and shows no error. */
  private fun stopInXDrive(item: DownloadItem) {
    if (item.message.chatId == tdlib.selfChatId()) XDriveTransfers.of(tdlib).stopDownload(item.fileId)
  }

  fun resume(item: DownloadItem) {
    val file = item.file ?: return
    item.isPaused = false
    XgramDownloads.resume(tdlib, file)
  }

  fun toggleAll() {
    val pause = isAnyRunning
    allActive.forEach { if (it.isPaused != pause) if (pause) pause(it) else resume(it) }
  }

  fun tap(item: DownloadItem) {
    when {
      item.isRunning -> pause(item)
      !item.isHere -> resume(item)
      item.message.content is TdApi.MessageText -> showInChat(item) // a file in a link's preview
      else -> XDriveActions.open(host, item.message, all.filter { it.isHere }.map { it.message })
    }
  }

  fun showInChat(item: DownloadItem) = XDriveActions.showInChat(host.controller, item.message)

  fun showInChat(upload: XgramUploads.Upload) = XDriveActions.showInChat(host.controller, upload.message)

  /** Its message goes with it, and what you wrote under the file: asked first. */
  fun cancel(upload: XgramUploads.Upload) {
    val isFailed = upload.error != null
    host.confirm(
      ConfirmSpec(
        text = Lang.getString(if (isFailed) R.string.XgramUploadsRemoveAsk else R.string.XgramUploadsStopAsk, XDriveItems.shownTitle(upload.message)),
        confirm = Lang.getString(if (isFailed) R.string.XgramXDriveUploadRemove else R.string.XgramXDriveUploadStop), destructive = true
      ) { if (upload in sending.items) sending.cancel(upload) }
    )
  }

  /** Off the list; the file stays on the phone. */
  fun remove(item: DownloadItem) {
    if (!item.isFinished) stopInXDrive(item)
    take(item.fileId) // at once, the update says the same
    XgramDownloads.remove(tdlib, item.fileId, item.file, item.isFinished, false)
  }

  fun removeByKey(key: String) {
    items.values.firstOrNull { it.key == key }?.let { remove(it) }
  }

  fun deleteFromPhone(item: DownloadItem) {
    host.confirm(
      ConfirmSpec(text = Lang.getString(R.string.XgramDownloadsDeleteAsk, XDriveItems.shownTitle(item.message)), confirm = Lang.getString(R.string.Delete), destructive = true) {
        item.file?.let {
          TdlibManager.instance().player().stopPlaybackIfPlayingAnyOf(arrayOf(it))
          host.activity.closeFilePip(arrayOf(it))
        }
        XgramDownloads.remove(tdlib, item.fileId, item.file, item.isFinished, true)
      }
    )
  }

  fun clearFinished() {
    host.confirm(ConfirmSpec(text = Lang.getString(R.string.XgramDownloadsClearAsk), confirm = Lang.getString(R.string.Clear)) {
      XgramDownloads.clearFinished(tdlib)
      // One that was paused here and came another way (its video was watched): for TDLib it isn't finished
      items.values.filter { it.isHere && it.completeDate == 0 }.forEach { remove(it) }
    })
  }

  /** A copy for other apps: the gallery, Music, or Downloads (or the folder picked in Data and storage). */
  fun save(item: DownloadItem) {
    TD.getDownloadedFile(tdlib, item.message)?.let { TD.saveFile(host.activity, it) }
  }
}

/**
 * Uploads and downloads. On top what you are sending, with how far it is and what couldn't be sent (XgramUploads). Below it the files,
 * videos and music you tapped to download, from all chats: those on their way first, then the finished ones. A tap pauses, goes on or
 * opens; a swipe takes a finished one off the list. TDLib keeps the downloads (XgramDownloads) and goes on after a restart. One page
 * for both designs.
 */
@Composable
fun DownloadsPage() {
  val host = LocalXgramHost.current
  val state = remember(host.tdlib) { DownloadsState(host) }
  DisposableEffect(state) {
    state.open()
    onDispose { state.close() }
  }
  LaunchedEffect(state, state.isAnyRunning) { if (state.isAnyRunning) state.downSpeed.measure { state.received } }
  LaunchedEffect(state, state.isAnySending) { if (state.isAnySending) state.upSpeed.measure { state.sending.bytes } }
  SearchBack(host, state, state.searching) { state.closeSearch() }
  val hidesKeyboard = rememberHidesKeyboard(state.searching)
  val cs = MaterialTheme.colorScheme
  Surface(color = cs.surfaceContainer, contentColor = cs.onSurface, modifier = Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize()) {
      SearchTopBar(
        host, str(R.string.XgramTransfers), null, str(R.string.Search),
        state.searching, state.query, { state.query = it }, { state.closeSearch() }
      ) {
        if (!state.isEmpty) IconButton(onClick = { state.searching = true }) { Icon(tgxIcon(R.drawable.baseline_search_24), contentDescription = str(R.string.Search)) }
      }
      DownloadsList(state, Modifier.weight(1f).fillMaxWidth().nestedScroll(hidesKeyboard))
    }
  }
}

@Composable
private fun DownloadsList(state: DownloadsState, modifier: Modifier) {
  val motion = MaterialTheme.motionScheme
  val isSettled = rememberPageSettled()
  val fadeIn = motion.defaultEffectsSpec<Float>().takeIf { isSettled }
  val fadeOut = motion.fastEffectsSpec<Float>().takeIf { isSettled }
  val move: FiniteAnimationSpec<IntOffset>? = motion.defaultSpatialSpec<IntOffset>().takeIf { isSettled && !XgramMotion.reduce() }
  val list = rememberLazyListState()
  val swipe = rememberSwipeState(state.host) { state.removeByKey(it) }
  val uploads = state.uploads
  val active = state.active
  val finished = state.finished
  val words = if (state.searching) state.query.trim() else ""
  val lastWords = remember { arrayOf(words) }
  if (lastWords[0] != words) {
    lastWords[0] = words
    list.requestScrollToItem(0)
  }
  // The first upload or download brings the card in over the first row: seen when the list is at its top
  val top = uploads.firstOrNull()?.key ?: (active.firstOrNull() ?: finished.firstOrNull())?.key
  remember(top, uploads.isEmpty(), active.isEmpty()) { if (Snapshot.withoutReadObservation { list.firstVisibleItemIndex } == 0) list.requestScrollToItem(0) }
  BoxWithConstraints(modifier) {
    if (state.isEmpty) {
      if (state.isLoaded) {
        EmptyNote(str(R.string.XgramDownloadsEmptyText), title = str(R.string.XgramDownloadsEmpty), icon = R.drawable.baseline_file_download_24)
      } else {
        Waiting(null)
      }
      return@BoxWithConstraints
    }
    if (uploads.isEmpty() && active.isEmpty() && finished.isEmpty()) {
      EmptyNote(str(R.string.NothingFound), icon = R.drawable.baseline_search_24)
      return@BoxWithConstraints
    }
    val side = ((maxWidth - MaxPageWidth) / 2 + 16.dp).coerceAtLeast(16.dp)
    val moving: LazyItemScope.() -> Modifier = { Modifier.animateItem(fadeIn, move, fadeOut) }
    fun LazyListScope.title(key: String, text: Int, action: @Composable () -> Unit) = item(key = key, contentType = "title") {
      Row(moving().fillMaxWidth().padding(start = 8.dp, top = 12.dp, bottom = 4.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(str(text), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f).semantics { heading() })
        action()
      }
    }
    // [from]: the first one's place among all rows, for the neighbours of a swiped one
    fun LazyListScope.rows(items: List<DownloadItem>, from: Int) = items(items.size, key = { items[it].key }, contentType = { "row" }) { i ->
      DownloadRow(state, items[i], swipe, from + i, first = i == 0, last = i == items.size - 1, modifier = moving().padding(bottom = 2.dp))
    }
    LazyColumn(
      state = list,
      contentPadding = PaddingValues(start = side, end = side, top = 4.dp, bottom = with(LocalDensity.current) { state.host.bottomInset.toDp() } + 16.dp),
      modifier = Modifier.fillMaxSize()
    ) {
      if (uploads.isNotEmpty()) {
        title("uploads", R.string.XgramUploads) { }
        if (words.isEmpty() && state.isAnySending) item(key = "allUploads", contentType = "all") { UploadsCard(state, moving().padding(bottom = 12.dp)) }
        items(uploads.size, key = { uploads[it].key }, contentType = { "upload" }) { i ->
          UploadRow(state, uploads[i], first = i == 0, last = i == uploads.size - 1, modifier = moving().padding(bottom = 2.dp))
        }
      }
      if (active.isNotEmpty()) {
        if (uploads.isNotEmpty()) title("downloads", R.string.XgramDownloads) { }
        if (words.isEmpty()) item(key = "all", contentType = "all") { DownloadsCard(state, moving().padding(bottom = 12.dp)) }
        rows(active, 0)
      }
      if (finished.isNotEmpty()) {
        title("finished", R.string.XgramDownloadsFinished) {
          if (words.isEmpty()) TextButton(onClick = { state.clearFinished() }) { Text(str(R.string.Clear)) }
        }
        rows(finished, active.size + 5)
      }
    }
  }
}

private val FLAT: (Float) -> Float = { 0f }

/** All downloads on their way together: how far, how fast, and one button to pause or go on with all of them. */
@Composable
private fun DownloadsCard(state: DownloadsState, modifier: Modifier) {
  val cs = MaterialTheme.colorScheme
  val active = state.allActive
  val isRunning = state.isAnyRunning
  TransfersCard(
    active.size, active.sumOf { it.loaded }, active.sumOf { it.size }, isRunning,
    if (isRunning) str(R.string.XgramDownloadsSpeed, Strings.buildSize(state.downSpeed.value)) else str(R.string.XgramDownloadsPaused),
    cs.primaryContainer, cs.onPrimaryContainer, cs.primary, modifier
  ) {
    FilledIconButton(onClick = { state.toggleAll() }, shapes = IconButtonDefaults.shapes(), modifier = Modifier.size(56.dp)) {
      Icon(
        tgxIcon(if (isRunning) R.drawable.baseline_pause_24 else R.drawable.baseline_file_download_24),
        contentDescription = str(if (isRunning) R.string.XgramDownloadsPauseAll else R.string.XgramDownloadsResumeAll)
      )
    }
  }
}

/** All uploads on their way together. Telegram can't pause an upload: a row's button stops it. */
@Composable
private fun UploadsCard(state: DownloadsState, modifier: Modifier) {
  val cs = MaterialTheme.colorScheme
  val running = state.runningUploads
  val done = state.sending.done
  val sent = done + running.sumOf { it.sent }
  TransfersCard(
    state.sending.doneCount + running.size, sent, done + running.sumOf { maxOf(it.size, it.sent) }, true,
    if (sent > done) str(R.string.XgramDownloadsSpeed, Strings.buildSize(state.upSpeed.value)) else str(R.string.XgramXDriveUploadWaiting),
    cs.tertiaryContainer, cs.onTertiaryContainer, cs.tertiary, modifier
  ) { }
}

@Composable
private fun TransfersCard(count: Int, moved: Long, size: Long, isRunning: Boolean, detail: String, container: Color, content: Color, accent: Color, modifier: Modifier, button: @Composable () -> Unit) {
  val type = MaterialTheme.typography
  val progress = if (size > 0L) (moved.toDouble() / size).toFloat().coerceIn(0f, 1f) else 0f
  val shown by animateFloatAsState(progress, MaterialTheme.motionScheme.slowEffectsSpec(), label = "transfers")
  Row(
    modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(container).padding(20.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
      CircularWavyProgressIndicator(
        progress = { shown.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxSize().clearAndSetSemantics { },
        color = accent, trackColor = content.copy(alpha = .16f),
        amplitude = if (isRunning && !XgramMotion.reduce()) WavyProgressIndicatorDefaults.indicatorAmplitude else FLAT
      )
      Text(str(R.string.XgramUpdPercent, (progress * 100f).toInt()), style = type.labelLarge, fontWeight = FontWeight.Bold, color = content, maxLines = 1)
    }
    Column(Modifier.weight(1f).padding(start = 18.dp, end = 12.dp)) {
      Text(Lang.plural(R.string.xFiles, count.toLong()), style = type.titleLarge, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
      Text(str(R.string.XgramXDriveUploadOf, Strings.buildSize(moved), Strings.buildSize(size)), style = type.bodyMedium, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
      Text(detail, style = type.bodyMedium, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    button()
  }
}

/** Something you are sending: how far it is and the chat it goes to; when it couldn't be sent, why, with Try again. A tap shows it in its chat. */
@Composable
private fun UploadRow(state: DownloadsState, upload: XgramUploads.Upload, first: Boolean, last: Boolean, modifier: Modifier) {
  val cs = MaterialTheme.colorScheme
  val type = MaterialTheme.typography
  val motion = MaterialTheme.motionScheme
  val message = upload.message
  val error = upload.error
  val name = XDriveItems.shownTitle(message)
  val top by animateDpAsState(if (first) 20.dp else 4.dp, motion.defaultEffectsSpec(), label = "uploadTop")
  val bottom by animateDpAsState(if (last) 20.dp else 4.dp, motion.defaultEffectsSpec(), label = "uploadBottom")
  var menu by remember { mutableStateOf(false) }
  var options by remember { mutableStateOf<List<List<RowOption>>>(emptyList()) }
  val slide = remember { SlideMenuRows() }
  val keyboard = LocalSoftwareKeyboardController.current
  val stopLabel = str(if (error != null) R.string.XgramXDriveUploadRemove else R.string.XgramXDriveUploadStop)
  Box(modifier) {
    Row(
      Modifier.fillMaxWidth().clip(RoundedCornerShape(top, top, bottom, bottom)).background(cs.surfaceBright)
        .combinedClickable(
          onClickLabel = str(R.string.XgramXDriveShowInChat),
          onLongClickLabel = str(R.string.XgramXDriveFolderMenu, name),
          onLongClick = {
            options = uploadOptions(state, upload)
            menu = true
            slide.onOpened()
          },
          onClick = {
            keyboard?.hide()
            state.showInChat(upload)
          }
        )
        .semantics(mergeDescendants = true) { role = Role.Button }
        .heightIn(min = 76.dp).padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      XDriveThumb(message, Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)))
      Column(Modifier.weight(1f).padding(start = 14.dp, end = 4.dp)) {
        Text(name, style = type.bodyLarge, color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (error != null) {
          Text(error, style = type.bodyMedium, color = cs.error, maxLines = 2, overflow = TextOverflow.Ellipsis)
          Text(state.chatOf(message), style = type.bodyMedium, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        } else {
          val how = if (upload.sent > 0L) str(R.string.XgramXDriveUploadOf, Strings.buildSize(upload.sent), Strings.buildSize(upload.size)) else str(R.string.XgramXDriveUploadWaiting)
          Text(listOf(how, state.chatOf(message)).filter { it.isNotEmpty() }.joinToString(" · "), style = type.bodyMedium, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
          val shown by animateFloatAsState(upload.progress, motion.slowEffectsSpec(), label = "upload")
          LinearWavyProgressIndicator(
            progress = { shown.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp, end = 8.dp), color = cs.tertiary,
            amplitude = if (upload.sent == 0L || XgramMotion.reduce()) FLAT else WavyProgressIndicatorDefaults.indicatorAmplitude
          )
        }
      }
      if (error != null && upload.canRetry) {
        IconButton(onClick = { state.sending.retry(upload) }) { Icon(tgxIcon(R.drawable.baseline_replay_24), contentDescription = str(R.string.XgramXDriveRetry), tint = cs.primary) }
      }
      IconButton(onClick = { state.cancel(upload) }) {
        Icon(tgxIcon(if (error != null) R.drawable.baseline_delete_24 else R.drawable.baseline_close_24), contentDescription = stopLabel, tint = cs.onSurfaceVariant)
      }
    }
    RowMenu(options, menu, slide) {
      menu = false
      slide.onClosed()
    }
  }
}

private fun uploadOptions(state: DownloadsState, upload: XgramUploads.Upload): List<List<RowOption>> {
  val isFailed = upload.error != null
  val use = ArrayList<RowOption>()
  use.add(RowOption(R.string.XgramXDriveShowInChat, R.drawable.baseline_chat_bubble_24) { state.showInChat(upload) })
  if (isFailed && upload.canRetry) use.add(RowOption(R.string.XgramXDriveRetry, R.drawable.baseline_replay_24) { state.sending.retry(upload) })
  return listOf(
    use,
    listOf(RowOption(if (isFailed) R.string.XgramXDriveUploadRemove else R.string.XgramXDriveUploadStop, if (isFailed) R.drawable.baseline_delete_24 else R.drawable.baseline_close_24, destructive = true) { state.cancel(upload) })
  )
}

/** A file: its picture and name, how far it is (or its size and when it came) and the chat it is from. */
@Composable
private fun DownloadRow(state: DownloadsState, item: DownloadItem, swipe: SwipeState, index: Int, first: Boolean, last: Boolean, modifier: Modifier) {
  state.host.version // Hide passwords and logins may have changed
  val cs = MaterialTheme.colorScheme
  val type = MaterialTheme.typography
  val motion = MaterialTheme.motionScheme
  val message = item.message
  val name = XDriveItems.shownTitle(message)
  val isSwiped = swipe.key == item.key
  val top by animateDpAsState(if (first || isSwiped) 20.dp else 4.dp, motion.defaultEffectsSpec(), label = "downloadTop")
  val bottom by animateDpAsState(if (last || isSwiped) 20.dp else 4.dp, motion.defaultEffectsSpec(), label = "downloadBottom")
  var menu by remember { mutableStateOf(false) }
  /** The menu is at the three dots, not at the held row. */
  var atDots by remember { mutableStateOf(false) }
  var options by remember { mutableStateOf<List<List<RowOption>>>(emptyList()) }
  val slide = remember { SlideMenuRows() }
  val keyboard = LocalSoftwareKeyboardController.current
  val openMenu = { dots: Boolean ->
    options = optionsOf(state, item)
    atDots = dots
    menu = true
  }
  val closeMenu = {
    menu = false
    slide.onClosed()
  }
  val removeLabel = str(if (item.isFinished) R.string.XgramDownloadsRemove else R.string.XgramDownloadsStop)
  Box(modifier.swipeAway(item.key, swipe, isNew = false, onlyFromList = true) { if (item.isFinished) index else -1 }) {
    Row(
      Modifier.swipedRow(item.key, swipe, index).fillMaxWidth().clip(RoundedCornerShape(top, top, bottom, bottom)).background(cs.surfaceBright)
        .combinedClickable(
          onClickLabel = str(if (item.isRunning) R.string.XgramBizBotPause else if (!item.isHere) R.string.XgramBizBotResume else R.string.Open),
          onLongClickLabel = str(R.string.XgramXDriveFolderMenu, name),
          onLongClick = {
            openMenu(false)
            slide.onOpened()
          },
          onClick = {
            if (!swipe.isBusy) {
              keyboard?.hide()
              state.tap(item)
            }
          }
        )
        .semantics(mergeDescendants = true) {
          role = Role.Button
          customActions = listOf(CustomAccessibilityAction(removeLabel) { state.remove(item); true })
        }
        .heightIn(min = 76.dp).padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      XDriveThumb(message, Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)))
      Column(Modifier.weight(1f).padding(start = 14.dp, end = 4.dp)) {
        Text(name, style = type.bodyLarge, color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(detailOf(state, item), style = type.bodyMedium, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (!item.isFinished) {
          val shown by animateFloatAsState(item.progress, motion.slowEffectsSpec(), label = "download")
          LinearWavyProgressIndicator(
            progress = { shown.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp, end = 8.dp),
            color = if (item.isPaused) cs.outline else cs.primary,
            amplitude = if (item.isPaused || XgramMotion.reduce()) FLAT else WavyProgressIndicatorDefaults.indicatorAmplitude
          )
        }
      }
      if (item.isHere) {
        Box {
          IconButton(onClick = { openMenu(true) }) { Icon(tgxIcon(R.drawable.baseline_more_vert_24), contentDescription = str(R.string.XgramXDriveFolderMenu, name), tint = cs.onSurfaceVariant) }
          RowMenu(options, menu && atDots, slide, closeMenu)
        }
      } else {
        IconButton(onClick = { if (item.isRunning) state.pause(item) else state.resume(item) }) {
          Icon(
            tgxIcon(if (item.isRunning) R.drawable.baseline_pause_24 else R.drawable.baseline_file_download_24), tint = cs.primary,
            contentDescription = str(if (item.isRunning) R.string.XgramBizBotPause else R.string.XgramBizBotResume)
          )
        }
      }
    }
    RowMenu(options, menu && !atDots, slide, closeMenu)
  }
}

@Composable
private fun detailOf(state: DownloadsState, item: DownloadItem): String {
  val size = Strings.buildSize(item.size)
  val parts = when {
    item.isHere -> listOf(size, XgramR6B5Pages.shortDate((if (item.completeDate != 0) item.completeDate else item.addDate).toLong()))
    item.isPaused -> listOf(str(R.string.XgramDownloadsPaused), str(R.string.XgramXDriveUploadOf, Strings.buildSize(item.loaded), size))
    else -> listOf(str(R.string.XgramXDriveUploadOf, Strings.buildSize(item.loaded), size))
  }
  return (parts + state.chatOf(item.message)).filter { it.isNotEmpty() }.joinToString(" · ")
}

/** What a row's menu offers, as it is when it opens. Protected chats: nothing that takes the file out of XGram. */
private fun optionsOf(state: DownloadsState, item: DownloadItem): List<List<RowOption>> {
  val controller = state.host.controller
  val message = item.message
  val use = ArrayList<RowOption>()
  use.add(RowOption(R.string.XgramXDriveShowInChat, R.drawable.baseline_chat_bubble_24) { state.showInChat(item) })
  if (item.isHere && message.canBeSaved) {
    if (message.content is TdApi.MessageDocument) use.add(RowOption(R.string.OpenInExternalApp, R.drawable.baseline_open_in_browser_24) { XDriveActions.openInApp(state.host, message) })
    val saveTo = when (message.content) {
      is TdApi.MessageVideo, is TdApi.MessageAnimation -> R.string.SaveToGallery
      is TdApi.MessageAudio -> R.string.SaveToMusic
      is TdApi.MessageDocument -> R.string.SaveToDownloads
      else -> 0
    }
    if (saveTo != 0) use.add(RowOption(saveTo, R.drawable.baseline_file_download_24) { state.save(item) })
    use.add(RowOption(R.string.Share, R.drawable.baseline_forward_24) { XDriveActions.share(controller, listOf(message)) })
  }
  val end = ArrayList<RowOption>()
  end.add(RowOption(if (item.isFinished) R.string.XgramDownloadsRemove else R.string.XgramDownloadsStop, R.drawable.baseline_close_24) { state.remove(item) })
  if (item.isHere) end.add(RowOption(R.string.XgramDownloadsDelete, R.drawable.baseline_delete_24, destructive = true) { state.deleteFromPhone(item) })
  return listOf(use, end)
}
