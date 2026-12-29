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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.fahadali.xgram.XgramSettings
import com.fahadali.xgram.appearance.XgramMotion
import com.fahadali.xgram.appearance.XgramR6B5Pages
import com.fahadali.xgram.chats.XgramFilters
import com.fahadali.xgram.chats.XgramSavedTopics
import com.fahadali.xgram.compose.ConfirmSpec
import com.fahadali.xgram.compose.LocalXgramHost
import com.fahadali.xgram.compose.XgramComposeHost
import com.fahadali.xgram.compose.ui.BackArrow
import com.fahadali.xgram.compose.ui.MaxPageWidth
import com.fahadali.xgram.compose.ui.SlideMenuRows
import com.fahadali.xgram.compose.ui.menuContainerColor
import com.fahadali.xgram.compose.ui.rememberPageSettled
import com.fahadali.xgram.compose.ui.str
import com.fahadali.xgram.compose.ui.tgxIcon
import com.fahadali.xgram.compose.ui.xgramNoSwipeBack
import com.fahadali.xgram.export.XgramExport
import com.fahadali.xgram.xdrive.XDriveItems
import com.fahadali.xgram.xdrive.XDriveKind
import kotlin.math.roundToInt
import org.drinkless.tdlib.TdApi
import org.thunderdog.challegram.R
import org.thunderdog.challegram.core.Lang
import org.thunderdog.challegram.data.ContentPreview
import org.thunderdog.challegram.telegram.Tdlib
import org.thunderdog.challegram.tool.UI

private val BAR_HEIGHT = 72.dp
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
        (words.isEmpty() || XgramSavedTopics.title(tdlib, topic).contains(words, ignoreCase = true) || messagesOf(topic).firstOrNull()?.let { lineOf(it).contains(words, ignoreCase = true) } == true)
    }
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
 * pictures, the others rows, or covers too (the button on top). A long press pins, moves, exports and deletes. The classic
 * design has XgramSavedTopicsController.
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
  val searching = state.searching
  DisposableEffect(searching) {
    if (searching) {
      host.setBackConsumer { state.closeSearch() }
      host.noSwipeBack(state, NO_SWIPE_ANYWHERE)
    }
    onDispose {
      host.setBackConsumer(null)
      host.noSwipeBack(state, null)
    }
  }
  val keyboard = LocalSoftwareKeyboardController.current
  val hidesKeyboard = remember(state, keyboard) {
    object : NestedScrollConnection {
      override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (state.searching && source == NestedScrollSource.UserInput && available.y != 0f) keyboard?.hide()
        return Offset.Zero
      }
    }
  }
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
  val host = state.host
  val cs = MaterialTheme.colorScheme
  val type = MaterialTheme.typography
  val motion = MaterialTheme.motionScheme
  val keyboard = LocalSoftwareKeyboardController.current
  val name = str(R.string.XgramSavedByChat)
  AnimatedContent(
    targetState = state.searching,
    modifier = Modifier.onGloballyPositioned { host.reportAppBarBottom(it.boundsInRoot().bottom.roundToInt()) }
      .fillMaxWidth().padding(top = with(LocalDensity.current) { host.topInset.toDp() }).height(BAR_HEIGHT),
    transitionSpec = { fadeIn(motion.defaultEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec()) },
    label = "savedTopBar"
  ) { searching ->
    Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
      if (searching || host.canGoBack) {
        IconButton(onClick = { if (searching) state.closeSearch() else host.back() }) { BackArrow(str(R.string.XgramXDriveBack)) }
      } else {
        Spacer(Modifier.width(12.dp))
      }
      if (searching) {
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) {
          focus.requestFocus()
          keyboard?.show()
        }
        Row(Modifier.weight(1f).height(56.dp).background(cs.surfaceContainerHigh, CircleShape).padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
          Icon(tgxIcon(R.drawable.baseline_search_24), contentDescription = null, tint = cs.onSurfaceVariant)
          Spacer(Modifier.width(12.dp))
          Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (state.query.isEmpty()) Text(str(R.string.XgramKeySearchChats), style = type.bodyLarge, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicTextField(
              value = state.query, onValueChange = { state.query = it }, singleLine = true,
              textStyle = type.bodyLarge.copy(color = cs.onSurface), cursorBrush = SolidColor(cs.primary),
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
              modifier = Modifier.fillMaxWidth().focusRequester(focus)
            )
          }
          if (state.query.isNotEmpty()) {
            IconButton(onClick = { state.query = "" }) { Icon(tgxIcon(R.drawable.baseline_close_24), contentDescription = str(R.string.Clear), tint = cs.onSurfaceVariant) }
          }
        }
        Spacer(Modifier.width(12.dp))
      } else {
        Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
          Text(name, style = type.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
          val count = state.topics.size
          if (count > 0) Text(Lang.plural(R.string.xChats, count.toLong()), style = type.bodyMedium, color = cs.onSurfaceVariant, maxLines = 1)
        }
        if (state.topics.isNotEmpty()) {
          IconButton(onClick = { state.searching = true }) { Icon(tgxIcon(R.drawable.baseline_search_24), contentDescription = str(R.string.XgramKeySearchChats)) }
          IconButton(onClick = { state.grid = !state.grid }) {
            Icon(tgxIcon(if (state.grid) R.drawable.baseline_view_list_24 else R.drawable.baseline_grid_view_24), contentDescription = str(if (state.grid) R.string.XgramXDriveViewList else R.string.XgramXDriveViewGrid))
          }
        }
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

/** A press opens it, a long press its options, and the same finger can go on to one of them. */
@Composable
private fun SavedPressable(state: SavedChatsState, topic: TdApi.SavedMessagesTopic, shape: RoundedCornerShape, modifier: Modifier, content: @Composable () -> Unit) {
  var menu by remember { mutableStateOf(false) }
  var options by remember { mutableStateOf<SavedOptions?>(null) }
  val slide = remember { SlideMenuRows() }
  val keyboard = LocalSoftwareKeyboardController.current
  Box(modifier) {
    Box(
      Modifier.fillMaxWidth().clip(shape).background(MaterialTheme.colorScheme.surfaceBright)
        .combinedClickable(
          onLongClickLabel = str(R.string.XgramXDriveFolderMenu, XgramSavedTopics.title(state.tdlib, topic)),
          onLongClick = {
            // Moving is among all pinned ones, so not while a chip or the search hides some
            val all = if (topic.isPinned && state.isWhole) state.topics.filter { it.isPinned } else emptyList()
            val place = all.indexOfFirst { it.id == topic.id }
            options = SavedOptions(topic.isPinned, place > 0, place >= 0 && place < all.size - 1)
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

private class SavedOption(val title: Int, val icon: Int, val onClick: () -> Unit)

/** Pin or unpin, one place up or down among the pinned ones, export; delete on its own. */
@Composable
private fun SavedMenu(state: SavedChatsState, topic: TdApi.SavedMessagesTopic, can: SavedOptions, expanded: Boolean, slide: SlideMenuRows, onDismiss: () -> Unit) {
  val error = MaterialTheme.colorScheme.error
  val tdlib = state.tdlib
  DropdownMenuPopup(expanded = expanded, onDismissRequest = onDismiss) {
    val options = ArrayList<SavedOption>()
    options.add(
      SavedOption(if (can.isPinned) R.string.Unpin else R.string.Pin, if (can.isPinned) R.drawable.deproko_baseline_pin_undo_24 else R.drawable.deproko_baseline_pin_24) {
        XgramSavedTopics.setPinned(tdlib, topic.id, !can.isPinned) { max -> UI.showToast(Lang.getString(R.string.XgramSavedPinLimit, max.toString()), android.widget.Toast.LENGTH_LONG) }
      }
    )
    if (can.canMoveUp) options.add(SavedOption(R.string.XgramComposeMoveUp, R.drawable.baseline_arrow_upward_24) { XgramSavedTopics.movePinned(tdlib, topic.id, true) })
    if (can.canMoveDown) options.add(SavedOption(R.string.XgramComposeMoveDown, R.drawable.baseline_arrow_downward_24) { XgramSavedTopics.movePinned(tdlib, topic.id, false) })
    options.add(
      SavedOption(R.string.XgramExportChat, R.drawable.baseline_file_download_24) { XgramExport.prompt(state.host.controller, tdlib.selfChatId(), TdApi.MessageTopicSavedMessages(topic.id)) }
    )
    DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, 2), containerColor = menuContainerColor) {
      options.forEachIndexed { i, option ->
        val row = slide.row {
          onDismiss()
          option.onClick()
        }
        DropdownMenuItem(
          onClick = { row.onClick() }, modifier = row.modifier, interactionSource = row.interactions,
          text = { Text(str(option.title)) }, shape = MenuDefaults.itemShape(i, options.size).shape,
          leadingIcon = { Icon(tgxIcon(option.icon), null) }
        )
      }
    }
    Spacer(Modifier.height(MenuDefaults.GroupSpacing))
    DropdownMenuGroup(shapes = MenuDefaults.groupShape(1, 2), containerColor = menuContainerColor) {
      val delete = slide.row {
        onDismiss()
        state.delete(topic)
      }
      DropdownMenuItem(
        onClick = { delete.onClick() }, modifier = delete.modifier, interactionSource = delete.interactions,
        text = { Text(str(R.string.XgramInboxDelete), color = error) }, shape = MenuDefaults.itemShape(0, 1).shape,
        leadingIcon = { Icon(tgxIcon(R.drawable.baseline_delete_24), null, tint = error) }
      )
    }
  }
}
