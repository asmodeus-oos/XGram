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
package com.fahadali.xgram.compose

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Rect
import android.os.Build
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.fahadali.xgram.XgramTestKeyboard
import me.vkryl.android.widget.FrameLayoutFix
import org.thunderdog.challegram.config.Config
import org.thunderdog.challegram.navigation.HeaderView
import org.thunderdog.challegram.tool.UI
import org.thunderdog.challegram.tool.Views
import org.thunderdog.challegram.widget.RootFrameLayout

/**
 * The view of a Compose page. Telegram X puts a page below its header (NavigationLayout's top padding is the header
 * plus the status bar); this view pulls itself up by that much, so the page spans the whole height and draws its own
 * Material 3 app bar behind the status bar and the see-through header. The top inset comes from the same place and
 * formula as NavigationLayout.applyTopInset, so both stay in step. The view has no background: Compose paints it.
 * With [pullUnderHeader] false it stays below the header (Telegram X pages drawn in Compose).
 */
@SuppressLint("ViewConstructor")
class XgramComposeRoot(
  context: Context,
  owner: XgramComposeOwner,
  private val onTopInset: (Int) -> Unit,
  private val pullUnderHeader: Boolean = true,
  content: @Composable () -> Unit
) : FrameLayoutFix(context), RootFrameLayout.InsetsChangeListener {
  private companion object {
    /** After the keyboard came: a few frames later, and once its slide and the window's are over (ms). */
    val PUSH_CHECKS = longArrayOf(48L, 160L, 420L)
  }

  private var rootFrame: RootFrameLayout? = null

  val composeView: ComposeView = run { XgramComposeFlags.ensure(); ComposeView(context) }.apply {
    // Kept while Telegram X detaches the view of a covered page; disposed with the page.
    setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnLifecycleDestroyed(owner.lifecycle))
    setViewTreeLifecycleOwner(owner)
    setViewTreeViewModelStoreOwner(owner)
    setViewTreeSavedStateRegistryOwner(owner)
    // OnBackPressedDispatcherOwner: the activity's, from the decor view.
    setContent(content)
  }

  init {
    addView(composeView, FrameLayoutFix.newParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    layoutParams = FrameLayoutFix.newParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    // ViewController.onFocus calls requestFocus() on the page's view. This view takes it itself: passed on to the
    // ComposeView, Compose would move focus to the first text field (the search bar) and open it. A tap on a field
    // still moves focus into Compose.
    isFocusable = true
    isFocusableInTouchMode = true
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      defaultFocusHighlightEnabled = false
    }
  }

  override fun onAttachedToWindow() {
    super.onAttachedToWindow()
    makeRoomMyself()
    val root = Views.findAncestor(this, RootFrameLayout::class.java, true)
    rootFrame = root
    if (root != null) {
      root.addInsetsChangeListener(this)
      applyTopInset(root.topInset)
    }
  }

  /** A field on the page has the cursor, right before the keyboard comes. */
  override fun requestChildFocus(child: View?, focused: View?) {
    makeRoomMyself()
    super.requestChildFocus(child, focused)
  }

  /**
   * The page puts what belongs above the keyboard there itself. While the chat search is open, the
   * window is in the mode in which Android pushes all of it up as well, also on a page opened from there: XDrive's message box went up twice, far above the keyboard.
   */
  private fun makeRoomMyself() {
    UI.setSoftInputMode(UI.getContext(context), Config.DEFAULT_WINDOW_PARAMS)
  }

  /**
   * The room for the keyboard changed: what reads it while it is laid out (XDrive's message box) is in its new place in this
   * same frame. A frame later was too late: Android had looked for the field with the cursor before, saw it under the
   * keyboard and pushed the whole window up, on top of the room the page makes.
   */
  fun layOutNow() {
    if (XgramTestKeyboard.isLate()) {
      return
    }
    Snapshot.sendApplyNotifications()
    composeView.getChildAt(0)?.requestLayout()
    for (delay in PUSH_CHECKS) {
      postDelayed(undoPush, delay)
    }
  }

  private val undoPush = Runnable { undoPush() }

  /** Pushed up all the same though the field is clear of the keyboard: Android looks again where it is, and lets go. */
  private fun undoPush() {
    val root = rootView ?: return
    val at = IntArray(2)
    root.getLocationInWindow(at)
    val focused = if (isAttachedToWindow && at[1] < 0) findFocus() else null
    if (focused == null || focused === this) {
      return
    }
    val field = Rect()
    focused.getFocusedRect(field)
    focused.requestRectangleOnScreen(field, true)
  }

  override fun onDetachedFromWindow() {
    super.onDetachedFromWindow()
    removeCallbacks(undoPush)
    rootFrame?.removeInsetsChangeListener(this)
    rootFrame = null
  }

  override fun onInsetsChanged(
    viewGroup: RootFrameLayout?,
    effectiveInsets: Rect?,
    effectiveInsetsWithoutIme: Rect?,
    systemInsets: Rect?,
    systemInsetsWithoutIme: Rect?,
    isUpdate: Boolean
  ) {
    if (effectiveInsets != null) {
      applyTopInset(effectiveInsets.top)
    }
  }

  private fun applyTopInset(top: Int) {
    onTopInset(top)
    if (!pullUnderHeader) {
      // A Telegram X page drawn in Compose (compose.tgx): it keeps Telegram X's header and sits below it.
      return
    }
    val pull = HeaderView.getSize(false) + top
    val params = layoutParams as? ViewGroup.MarginLayoutParams ?: return
    if (params.topMargin != -pull) {
      params.topMargin = -pull
      layoutParams = params
    }
  }
}
