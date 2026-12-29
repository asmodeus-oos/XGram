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

import android.graphics.RectF
import android.view.View
import android.view.ViewConfiguration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.viewinterop.AndroidView
import com.fahadali.xgram.XgramSettings
import com.fahadali.xgram.appearance.XgramM3Preview
import com.fahadali.xgram.appearance.XgramMotion
import com.fahadali.xgram.appearance.XgramR6B5Pages
import com.fahadali.xgram.chats.XgramFilters
import com.fahadali.xgram.chats.XgramSavedPeek
import com.fahadali.xgram.chats.XgramSavedTopics
import com.fahadali.xgram.compose.ConfirmSpec
import com.fahadali.xgram.compose.LocalXgramHost
import com.fahadali.xgram.compose.XgramComposeHost
import com.fahadali.xgram.compose.ui.MaxPageWidth
import com.fahadali.xgram.compose.ui.SlideMenuRows
import com.fahadali.xgram.compose.ui.rememberPageSettled
import com.fahadali.xgram.compose.ui.str
import com.fahadali.xgram.compose.ui.tgxIcon
import com.fahadali.xgram.compose.ui.xgramNoSwipeBack
import com.fahadali.xgram.export.XgramExport
import com.fahadali.xgram.xdrive.XDriveItems
import com.fahadali.xgram.xdrive.XDriveKind
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.drinkless.tdlib.TdApi
import org.thunderdog.challegram.R
import org.thunderdog.challegram.core.Lang
import org.thunderdog.challegram.data.ContentPreview
import org.thunderdog.challegram.telegram.Tdlib
import org.thunderdog.challegram.tool.UI
import org.thunderdog.challegram.widget.ForceTouchView

private val COVER_HEIGHT = 104.dp

/** How many of a chat's newest messages are read for its pictures. */
private const val PEEK = 12

/** Where something was saved from (the chips). */
private enum class SavedFrom(val title: Int) {
  CHANNELS(R.string.Channels), GROUPS(R.string.Groups), PEOPLE(R.string.People), BOTS(R.string.CategoryBots);

  companion object {
    /** Null: your own notes, and people who hide who they are. */
    fun of(tdlib: Tdlib, topic: TdApi.SavedMessagesTopic): SavedFrom? {
      val chatId = (topic.type as? TdApi.SavedMessagesTopicTypeSavedFromChat)?.chatId ?: return null
      return when {
        tdlib.isChannel(chatId) -> CHANNELS
        tdlib.isBotChat(chatId) -> BOTS
        tdlib.isUserChat(chatId) -> PEOPLE
        else -> GROUPS
      }
    }
  }
}

/** What is in a saved chat: how many messages, and the newest few. */
private class SavedPeek(val count: Int, val messages: List<TdApi.Message>)

/**
 * Reads what is in the saved chats on screen, two at a time (Telegram gives the count only with the messages). Kept while
 * the app runs, so the page comes back as it was; each visit asks once more, which TDLib answers from this phone.
 */
@Stable
private class SavedPeeks(private val tdlib: Tdlib) {
  val known = mutableStateMapOf<Long, SavedPeek>()
  private val asked = HashMap<Long, Long>()
  private val waiting = LinkedHashMap<Long, Long>()
  /** How many rows and covers want each chat: for a moment two do, when one takes the other's place. */
  private val wanted = HashMap<Long, Int>()
  private var running = 0

  /** Goes up with every visit, for the rows to ask again. */
  var visits by mutableIntStateOf(0)
    private set

  /** The page is opened or come back to: something may have been deleted. */
  fun visit() {
    asked.clear()
    waiting.clear()
    visits++
  }

  fun want(topicId: Long, lastId: Long) {
    wanted[topicId] = (wanted[topicId] ?: 0) + 1
    if (asked[topicId] == lastId) return
    waiting[topicId] = lastId
    next()
  }

  /** It went off the screen before its turn came. */
  fun forget(topicId: Long) {
    val left = (wanted[topicId] ?: 0) - 1
    if (left > 0) {
      wanted[topicId] = left
    } else {
      wanted.remove(topicId)
      waiting.remove(topicId)
    }
  }

  private fun next() {
    while (running < 2) {
      val (topicId, lastId) = waiting.entries.firstOrNull() ?: return
      waiting.remove(topicId)
      asked[topicId] = lastId
      running++
      read(topicId, emptyList(), 3)
    }
  }

  /** TDLib may answer with fewer than asked for: it goes on from the last one, [more] times at most. */
  private fun read(topicId: Long, before: List<TdApi.Message>, more: Int) {
    val function = TdApi.GetSavedMessagesTopicHistory(topicId, before.lastOrNull()?.id ?: 0L, 0, PEEK)
    tdlib.send(function, Tdlib.ResultHandler<TdApi.Messages> { result, _ ->
      tdlib.ui().post {
        val found = result?.messages?.filterNotNull()?.filter { new -> before.none { it.id == new.id } } ?: emptyList()
        val all = before + found
        if (found.isNotEmpty() && more > 0 && all.size < minOf(PEEK, result?.totalCount ?: 0)) {
          read(topicId, all, more - 1)
        } else {
          running--
          if (result != null || all.isNotEmpty()) {
            val shown = all.filter { !XgramFilters.isXDriveIndex(tdlib, it) }
            known[topicId] = SavedPeek(maxOf(result?.totalCount ?: 0, all.size) - (all.size - shown.size), shown)
          }
          next()
        }
      }
    })
  }

  companion object {
    private val all = HashMap<Long, SavedPeeks>()

    /** By the user, not the account's slot, which is used again after a log out. */
    fun of(tdlib: Tdlib): SavedPeeks {
      val userId = tdlib.myUserId()
      val found = all[userId]
      return if (found != null && found.tdlib === tdlib) found else SavedPeeks(tdlib).also { all[userId] = it }
    }
  }
}

@Stable
private class SavedChatsState(val host: XgramComposeHost) : XgramSavedTopics.Listener {
  val tdlib: Tdlib = host.tdlib
  val peeks = SavedPeeks.of(tdlib)

  var topics by mutableStateOf(XgramSavedTopics.list(tdlib))
    private set
  /** Telegram has sent all of them. */
  var isComplete by mutableStateOf(false)

  var searching by mutableStateOf(false)
  var query by mutableStateOf("")
  var from by mutableStateOf<SavedFrom?>(null)

  private var gridState by mutableStateOf(XgramSettings.instance().savedChatsGrid())
  var grid: Boolean
    get() = gridState
    set(value) {
      gridState = value
      XgramSettings.instance().setSavedChatsGrid(value)
    }

  /** The chips there are chats for; one kind only needs none. */
  val kinds: List<SavedFrom> by derivedStateOf {
    val found = topics.mapNotNullTo(HashSet()) { SavedFrom.of(tdlib, it) }
    if (found.size > 1) SavedFrom.entries.filter { it in found } else emptyList()
  }

  val shown: List<TdApi.SavedMessagesTopic> by derivedStateOf {
    val words = if (searching) query.trim() else ""
    val only = from.takeIf { it in kinds }
    topics.filter { topic ->
      (only == null || SavedFrom.of(tdlib, topic) == only) &&
        (words.isEmpty() || isNamed(topic, words) || messagesOf(topic).firstOrNull()?.let { lineOf(it).contains(words, ignoreCase = true) } == true)
    }
  }

  /** By its chat's name, or one of the chat's usernames, typed with the @ or without. */
  private fun isNamed(topic: TdApi.SavedMessagesTopic, words: String): Boolean {
    if (XgramSavedTopics.title(tdlib, topic).contains(words, ignoreCase = true)) return true
    val chatId = (topic.type as? TdApi.SavedMessagesTopicTypeSavedFromChat)?.chatId ?: return false
    val username = words.removePrefix("@")
    return tdlib.chatUsernames(chatId)?.activeUsernames?.any { it.contains(username, ignoreCase = true) } == true
  }

  override fun onSavedTopicsChanged(tdlib: Tdlib) {
    if (tdlib === this.tdlib) topics = XgramSavedTopics.list(tdlib)
  }

  /** The newest messages in it: its last one, and below it those read before. */
  fun messagesOf(topic: TdApi.SavedMessagesTopic): List<TdApi.Message> {
    val last = topic.lastMessage?.takeIf { !XgramFilters.isXDriveIndex(tdlib, it) }
    val read = peeks.known[topic.id]?.messages ?: emptyList()
    return if (last != null) listOf(last) + read.filter { it.id < last.id } else read
  }

  /** "12 items", once it is known. */
  fun countOf(topic: TdApi.SavedMessagesTopic): String? = peeks.known[topic.id]?.count?.takeIf { it > 0 }?.let { itemCount(it) }

  fun dateOf(topic: TdApi.SavedMessagesTopic): String? =
    XgramR6B5Pages.shortDate((messagesOf(topic).firstOrNull()?.date ?: topic.lastMessage?.date ?: 0).toLong()).takeIf { it.isNotEmpty() }

  /** The newest words in it, as many as there are; hidden logins stay hidden. */
  fun wordsOf(message: TdApi.Message): String =
    if (XDriveItems.isHidden(message)) XDriveItems.shownTitle(message) else XDriveItems.wordsOf(message)?.trim() ?: lineOf(message)

  /** Everything is listed: no chip, no search. */
  val isWhole: Boolean
    get() = from.takeIf { it in kinds } == null && !(searching && query.isNotBlank())

  /** What a message is, on one line: its words, a file's name, a link's title. Logins stay hidden, as in XDrive. */
  fun lineOf(message: TdApi.Message): String =
    if (XDriveItems.kindOf(message) == XDriveKind.OTHER) ContentPreview.getChatListPreview(tdlib, message.chatId, message, false).buildText(false).replace('\n', ' ')
    else XDriveItems.shownTitle(message)

  fun open(topic: TdApi.SavedMessagesTopic) {
    XgramSavedTopics.topicPage(host.activity, tdlib, topic.id)?.let { host.open(it) }
  }

  /** What was saved from it, as a card that grows out of [row] (XgramSavedPeek). False: previews are off, a menu opens instead. */
  fun peek(topic: TdApi.SavedMessagesTopic, page: View, row: ForceTouchView.ForceTouchContext.XgramRow, onOpened: () -> Unit): Boolean =
    XgramSavedPeek.open(host.controller, page, row, topic, countOf(topic) ?: dateOf(topic), isWhole, { onOpened() }) { id ->
      when (id) {
        R.id.btn_xgramSavedPin -> togglePin(topic)
        R.id.btn_xgramSavedUp -> XgramSavedTopics.movePinned(tdlib, topic.id, true)
        R.id.btn_xgramSavedDown -> XgramSavedTopics.movePinned(tdlib, topic.id, false)
        R.id.btn_xgramExportChat -> export(topic)
        R.id.btn_xgramSavedDelete -> delete(topic)
      }
    }

  fun togglePin(topic: TdApi.SavedMessagesTopic) =
    XgramSavedTopics.setPinned(tdlib, topic.id, !topic.isPinned) { max -> UI.showToast(Lang.getString(R.string.XgramSavedPinLimit, max.toString()), android.widget.Toast.LENGTH_LONG) }

  fun export(topic: TdApi.SavedMessagesTopic) = XgramExport.prompt(host.controller, tdlib.selfChatId(), TdApi.MessageTopicSavedMessages(topic.id))

  fun delete(topic: TdApi.SavedMessagesTopic) {
    host.confirm(ConfirmSpec(text = XgramSavedTopics.deleteQuestion(tdlib, topic), confirm = Lang.getString(R.string.XgramInboxDelete), destructive = true) { XgramSavedTopics.delete(tdlib, topic.id) })
  }

  fun closeSearch() {
    searching = false
    query = ""
  }
}

/**
 * From chats (Saved by chat without XDrive): what you saved, by the chat it came from. Pinned ones are covers with their newest
 * pictures, the others rows, or covers too (the button on top). A long press shows what is in it, with pin, move, export and
 * delete. The classic design has XgramSavedTopicsController.
 */
@Composable
fun SavedChatsPage() {
  val host = LocalXgramHost.current
  val state = remember(host.tdlib) { SavedChatsState(host) }
  DisposableEffect(state) {
    var isOpen = true
    XgramSavedTopics.addListener(state)
    state.onSavedTopicsChanged(state.tdlib)
    XgramSavedTopics.loadAll(state.tdlib) { if (isOpen) state.isComplete = true }
    onDispose {
      isOpen = false
      XgramSavedTopics.removeListener(state)
    }
  }
  val visit = host.version
  LaunchedEffect(state, visit) { state.peeks.visit() }
  SearchBack(host, state, state.searching) { state.closeSearch() }
  val hidesKeyboard = rememberHidesKeyboard(state.searching)
  val cs = MaterialTheme.colorScheme
  Surface(color = cs.surfaceContainer, contentColor = cs.onSurface, modifier = Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize()) {
      SavedTopBar(state)
      if (state.kinds.isNotEmpty()) SavedChips(state)
      SavedChatsList(state, Modifier.weight(1f).fillMaxWidth().nestedScroll(hidesKeyboard))
    }
  }
}

/** Back, the page's name and how many chats there are; or the search. */
@Composable
private fun SavedTopBar(state: SavedChatsState) {
  val count = state.topics.size
  SearchTopBar(
    state.host, str(R.string.XgramSavedByChat), if (count > 0) Lang.plural(R.string.xChats, count.toLong()) else null, str(R.string.XgramKeySearchChats),
    state.searching, state.query, { state.query = it }, { state.closeSearch() }
  ) {
    if (count > 0) {
      IconButton(onClick = { state.searching = true }) { Icon(tgxIcon(R.drawable.baseline_search_24), contentDescription = str(R.string.XgramKeySearchChats)) }
      IconButton(onClick = { state.grid = !state.grid }) {
        Icon(tgxIcon(if (state.grid) R.drawable.baseline_view_list_24 else R.drawable.baseline_grid_view_24), contentDescription = str(if (state.grid) R.string.XgramXDriveViewList else R.string.XgramXDriveViewGrid))
      }
    }
  }
}

@Composable
private fun SavedChips(state: SavedChatsState) {
  Row(
    Modifier.fillMaxWidth().xgramNoSwipeBack().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    state.kinds.forEach { kind ->
      val picked = state.from == kind
      FilterChip(
        selected = picked,
        onClick = { state.from = if (picked) null else kind },
        label = { Text(str(kind.title), maxLines = 1) },
        leadingIcon = if (picked) {
          { Icon(tgxIcon(R.drawable.baseline_check_24), contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
        } else {
          null
        }
      )
    }
  }
}

@Composable
private fun SavedChatsList(state: SavedChatsState, modifier: Modifier) {
  val motion = MaterialTheme.motionScheme
  val isSettled = rememberPageSettled()
  val fadeIn = motion.defaultEffectsSpec<Float>().takeIf { isSettled }
  val fadeOut = motion.fastEffectsSpec<Float>().takeIf { isSettled }
  val move = motion.defaultSpatialSpec<IntOffset>().takeIf { isSettled && !XgramMotion.reduce() }
  val list = rememberLazyGridState()
  val shown = state.shown
  // Another chip or other words: from the top, in the same frame
  val filter = state.from to if (state.searching) state.query.trim() else ""
  val first = remember { arrayOf(filter) }
  if (first[0] != filter) {
    first[0] = filter
    list.requestScrollToItem(0)
  }
  // Something new on top (the first pinned one, a new save) comes in over the first row: seen when the list is at its top
  val top = shown.firstOrNull()?.let { it.id to it.isPinned }
  remember(top) { if (Snapshot.withoutReadObservation { list.firstVisibleItemIndex } == 0) list.requestScrollToItem(0) }
  BoxWithConstraints(modifier) {
    if (state.topics.isEmpty()) {
      if (state.isComplete) EmptyNote(str(R.string.XgramSavedByChatEmpty), icon = R.drawable.baseline_bookmark_24) else Waiting(null)
      return@BoxWithConstraints
    }
    if (shown.isEmpty()) {
      EmptyNote(str(R.string.NothingFound), icon = R.drawable.baseline_search_24)
      return@BoxWithConstraints
    }
    val side = if (state.grid) 12.dp else ((maxWidth - MaxPageWidth) / 2 + 12.dp).coerceAtLeast(12.dp)
    val columns = ((maxWidth - side * 2) / 176.dp).toInt().coerceIn(2, 5)
    val pinned = shown.filter { it.isPinned }
    val others = shown.filter { !it.isPinned }
    val cell: @Composable (TdApi.SavedMessagesTopic, @Composable () -> Unit) -> Unit = { topic, content ->
      val lastId = topic.lastMessage?.id ?: 0L
      DisposableEffect(topic.id, lastId, state.peeks.visits) {
        state.peeks.want(topic.id, lastId)
        onDispose { state.peeks.forget(topic.id) }
      }
      content()
    }
    fun LazyGridScope.title(key: String, text: Int) = item(key = key, span = { GridItemSpan(maxLineSpan) }, contentType = "title") {
      Text(
        str(text), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.animateItem(fadeIn, move, fadeOut).padding(start = 12.dp, top = 16.dp, bottom = 8.dp).semantics { heading() }
      )
    }
    // [wide]: one alone on a phone takes the whole line, not half of it
    fun LazyGridScope.covers(topics: List<TdApi.SavedMessagesTopic>, wide: Boolean) =
      items(topics.size, key = { "t:" + topics[it].id }, span = { GridItemSpan(if (wide) maxLineSpan else 1) }, contentType = { "cover" }) { i ->
        cell(topics[i]) { SavedCover(state, topics[i], isSettled, Modifier.animateItem(fadeIn, move, fadeOut).padding(4.dp)) }
      }
    LazyVerticalGrid(
      columns = GridCells.Fixed(columns),
      state = list,
      contentPadding = PaddingValues(start = side, end = side, top = 4.dp, bottom = with(LocalDensity.current) { state.host.bottomInset.toDp() } + 16.dp),
      modifier = Modifier.fillMaxSize()
    ) {
      if (pinned.isNotEmpty()) {
        title("pinned", R.string.XgramSavedPinned)
        covers(pinned, wide = pinned.size == 1 && columns == 2)
        if (others.isNotEmpty()) title("others", R.string.XgramSavedOther)
      }
      if (state.grid) {
        covers(others, wide = false)
      } else {
        items(others.size, key = { "r:" + others[it].id }, span = { GridItemSpan(maxLineSpan) }, contentType = { "row" }) { i ->
          cell(others[i]) {
            SavedRow(state, others[i], first = i == 0, last = i == others.size - 1, modifier = Modifier.animateItem(fadeIn, move, fadeOut).padding(start = 4.dp, end = 4.dp, bottom = 2.dp))
          }
        }
      }
    }
  }
}

/** Telegram X's avatar of the chat, or the sign of your notes and of hidden people. */
@Composable
private fun SavedAvatar(state: SavedChatsState, topic: TdApi.SavedMessagesTopic, size: Dp) {
  val wrapper = remember(topic.id) { XgramSavedTopics.wrapper(state.tdlib, topic, "") }
  AndroidView(
    factory = { XgramR6B5Pages.AvatarView(it) }, modifier = Modifier.size(size),
    onReset = { it.setWrapper(null) }, update = { it.setWrapper(wrapper) }, onRelease = { it.destroy() }
  )
}

/** What a chat's menu offers, as it was when the menu opened: it doesn't change while it closes. */
private class SavedOptions(val isPinned: Boolean, val canMoveUp: Boolean, val canMoveDown: Boolean)

/** A press opens it, a long press shows what is in it with its options, and the same finger can go on to one of them. */
@Composable
private fun SavedPressable(state: SavedChatsState, topic: TdApi.SavedMessagesTopic, shape: RoundedCornerShape, modifier: Modifier, content: @Composable () -> Unit) {
  var menu by remember { mutableStateOf(false) }
  var options by remember { mutableStateOf<SavedOptions?>(null) }
  val slide = remember { SlideMenuRows() }
  val keyboard = LocalSoftwareKeyboardController.current
  val page = LocalView.current
  val density = LocalDensity.current
  val place = remember { arrayOfNulls<LayoutCoordinates>(1) }
  // Under a finger that stays it gives way, as the rows of the chat list do, and turns into a small card in the preview's color
  // by itself; then the preview takes its place
  var held by remember { mutableStateOf(false) }
  var hidden by remember { mutableStateOf(false) }
  val isReading = remember { booleanArrayOf(false) }
  val motion = MaterialTheme.motionScheme
  val given = animateFloatAsState(if (held) 1f else 0f, if (held) motion.slowSpatialSpec() else motion.fastSpatialSpec(), label = "held")
  val presses = remember { MutableInteractionSource() }
  val ripples = remember { MutableInteractionSource() }
  LaunchedEffect(presses) {
    var waits: Job? = null
    presses.interactions.collect { interaction ->
      ripples.emit(interaction)
      if (interaction is PressInteraction) {
        waits?.cancel()
        if (interaction !is PressInteraction.Press) {
          if (!isReading[0]) held = false
        } else if (XgramSavedPeek.isOn() && !XgramMotion.reduce()) {
          waits = launch {
            delay(XgramM3Preview.HOLD_AFTER_MS - ViewConfiguration.getTapTimeout()) // a press in a list is told that much later
            held = true
            ripples.emit(PressInteraction.Cancel(interaction)) // its own color says it now
          }
        }
      }
    }
  }
  val currentShape by rememberUpdatedState(shape)
  val row = remember(given) {
    object : ForceTouchView.ForceTouchContext.XgramRow {
      override fun read(out: RectF): Boolean {
        val at = place[0]?.takeIf { it.isAttached } ?: return false
        val corner = at.positionOnScreen()
        out.set(corner.x, corner.y, corner.x + at.size.width, corner.y + at.size.height)
        val by = (1f - heldScale(given.value)) / 2f
        out.inset(out.width() * by, out.height() * by)
        return true
      }

      override fun corner(): Float {
        val size = place[0]?.takeIf { it.isAttached }?.size?.toSize() ?: return 0f
        return with(density) { heldCorner(currentShape.topStart.toPx(size, density), given.value) }
      }

      override fun hide(hide: Boolean) {
        hidden = hide
      }
    }
  }
  val rest = MaterialTheme.colorScheme.surfaceBright
  val card = Color(XgramM3Preview.cardColor())
  Box(modifier.onGloballyPositioned { place[0] = it }.graphicsLayer {
    scaleX = heldScale(given.value)
    scaleY = scaleX
    alpha = if (hidden) 0f else 1f
  }) {
    Box(
      Modifier.fillMaxWidth()
        .graphicsLayer {
          val by = given.value
          clip = true
          this.shape = if (by == 0f) shape else RoundedCornerShape(
            heldCorner(shape.topStart.toPx(size, this), by), heldCorner(shape.topEnd.toPx(size, this), by),
            heldCorner(shape.bottomEnd.toPx(size, this), by), heldCorner(shape.bottomStart.toPx(size, this), by)
          )
        }
        .drawBehind { drawRect(lerp(rest, card, given.value.coerceIn(0f, 1f))) }
        .indication(ripples, ripple())
        .combinedClickable(
          interactionSource = presses, indication = null,
          onLongClickLabel = str(R.string.XgramXDriveFolderMenu, XgramSavedTopics.title(state.tdlib, topic)),
          onLongClick = hold@{
            val at = place[0]?.takeIf { it.isAttached }
            if (at != null) {
              isReading[0] = true
              held = !XgramMotion.reduce()
              val done = {
                isReading[0] = false
                held = false
              }
              if (state.peek(topic, page, row, done)) return@hold
              done()
            }
            // Moving is among all pinned ones, so not while a chip or the search hides some
            val all = if (topic.isPinned && state.isWhole) state.topics.filter { it.isPinned } else emptyList()
            val index = all.indexOfFirst { it.id == topic.id }
            options = SavedOptions(topic.isPinned, index > 0, index >= 0 && index < all.size - 1)
            menu = true
            slide.onOpened()
          },
          onClick = {
            keyboard?.hide()
            state.open(topic)
          }
        )
        .semantics(mergeDescendants = true) { role = Role.Button }
    ) { content() }
    options?.let {
      SavedMenu(state, topic, it, menu, slide) {
        menu = false
        slide.onClosed()
      }
    }
  }
}

/** What [SavedPressable] has given way: its scale, and one of its corners in pixels. */
private fun heldScale(by: Float): Float = 1f - (1f - XgramM3Preview.HELD_SCALE) * by

private fun Density.heldCorner(rest: Float, by: Float): Float = rest + (maxOf(rest, XgramM3Preview.HELD_CORNER.dp.toPx()) - rest) * by.coerceIn(0f, 1f)

/** One line for each thing: the chat, the newest message, how many there are and from when; the newest picture at the end. */
@Composable
private fun SavedRow(state: SavedChatsState, topic: TdApi.SavedMessagesTopic, first: Boolean, last: Boolean, modifier: Modifier) {
  state.host.version // Hide passwords and logins may have changed
  val cs = MaterialTheme.colorScheme
  val type = MaterialTheme.typography
  val messages = state.messagesOf(topic)
  val newest = messages.firstOrNull()
  val picture = messages.firstOrNull { hasPicture(it) } ?: messages.firstOrNull { XDriveItems.kindOf(it) in FILES || XDriveItems.kindOf(it) == XDriveKind.LINK && !XDriveItems.isHidden(it) }
  val top = if (first) 20.dp else 4.dp
  val bottom = if (last) 20.dp else 4.dp
  SavedPressable(state, topic, RoundedCornerShape(top, top, bottom, bottom), modifier) {
    Row(Modifier.fillMaxWidth().heightIn(min = 84.dp).padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
      SavedAvatar(state, topic, 48.dp)
      Column(Modifier.weight(1f).padding(start = 14.dp, end = 10.dp)) {
        Text(XgramSavedTopics.title(state.tdlib, topic), style = type.bodyLarge, color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (newest != null) Text(state.lineOf(newest), style = type.bodyMedium, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(listOfNotNull(state.countOf(topic), state.dateOf(topic)).joinToString(" · "), style = type.labelMedium, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
      if (picture != null) XDriveThumb(picture, Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)))
    }
  }
}

private val FILES = setOf(XDriveKind.FILE, XDriveKind.MUSIC, XDriveKind.VOICE)

private fun hasPicture(message: TdApi.Message): Boolean {
  if (XDriveItems.isHidden(message)) return false
  val (file, mini) = XDriveItems.thumbOf(message)
  return file != null || mini != null
}

/** A cover: the newest pictures (one, two or three), else files, else the newest words; under it the chat and how many there are. */
@Composable
private fun SavedCover(state: SavedChatsState, topic: TdApi.SavedMessagesTopic, isSettled: Boolean, modifier: Modifier) {
  state.host.version
  val cs = MaterialTheme.colorScheme
  val type = MaterialTheme.typography
  val motion = MaterialTheme.motionScheme
  val messages = state.messagesOf(topic)
  val tiles = messages.filter { hasPicture(it) }.ifEmpty { messages.filter { XDriveItems.kindOf(it) in FILES } }.take(3)
  SavedPressable(state, topic, RoundedCornerShape(20.dp), modifier) {
    Column(Modifier.fillMaxWidth()) {
      AnimatedContent(
        targetState = tiles, modifier = Modifier.fillMaxWidth().height(COVER_HEIGHT),
        transitionSpec = {
          if (isSettled) fadeIn(motion.defaultEffectsSpec()) togetherWith fadeOut(motion.defaultEffectsSpec()) else EnterTransition.None togetherWith ExitTransition.None
        },
        contentKey = { list -> list.map { it.id } }, label = "savedCover"
      ) { shown ->
        if (shown.isEmpty()) {
          Box(Modifier.fillMaxSize().background(cs.secondaryContainer).padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(messages.firstOrNull()?.let { state.wordsOf(it) } ?: "", style = type.bodyMedium, color = cs.onSecondaryContainer, maxLines = 4, overflow = TextOverflow.Ellipsis)
          }
        } else {
          Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            XDriveThumb(shown[0], Modifier.weight(if (shown.size == 3) 1.6f else 1f).fillMaxHeight(), iconSize = 32)
            if (shown.size == 2) {
              XDriveThumb(shown[1], Modifier.weight(1f).fillMaxHeight(), iconSize = 32)
            } else if (shown.size == 3) {
              Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                XDriveThumb(shown[1], Modifier.weight(1f).fillMaxWidth())
                XDriveThumb(shown[2], Modifier.weight(1f).fillMaxWidth())
              }
            }
          }
        }
      }
      Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        SavedAvatar(state, topic, 36.dp)
        Column(Modifier.weight(1f).padding(start = 10.dp)) {
          Text(XgramSavedTopics.title(state.tdlib, topic), style = type.titleSmall, color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
          // One of the two: both don't fit on a phone's half
          Text(state.countOf(topic) ?: state.dateOf(topic) ?: "", style = type.bodySmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
      }
    }
  }
}

/** Pin or unpin, one place up or down among the pinned ones, export; delete on its own. */
@Composable
private fun SavedMenu(state: SavedChatsState, topic: TdApi.SavedMessagesTopic, can: SavedOptions, expanded: Boolean, slide: SlideMenuRows, onDismiss: () -> Unit) {
  val tdlib = state.tdlib
  val options = ArrayList<RowOption>()
  options.add(
    RowOption(if (can.isPinned) R.string.Unpin else R.string.Pin, if (can.isPinned) R.drawable.deproko_baseline_pin_undo_24 else R.drawable.deproko_baseline_pin_24) { state.togglePin(topic) }
  )
  if (can.canMoveUp) options.add(RowOption(R.string.XgramComposeMoveUp, R.drawable.baseline_arrow_upward_24) { XgramSavedTopics.movePinned(tdlib, topic.id, true) })
  if (can.canMoveDown) options.add(RowOption(R.string.XgramComposeMoveDown, R.drawable.baseline_arrow_downward_24) { XgramSavedTopics.movePinned(tdlib, topic.id, false) })
  options.add(
    RowOption(R.string.XgramExportChat, R.drawable.baseline_file_download_24) { state.export(topic) }
  )
  val delete = RowOption(R.string.XgramInboxDelete, R.drawable.baseline_delete_24, destructive = true) { state.delete(topic) }
  RowMenu(listOf(options, listOf(delete)), expanded, slide, onDismiss)
}
