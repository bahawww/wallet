package com.ivy.navigation

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Stack
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random

@Stable
@Singleton
class Navigation @Inject constructor() {
  /** One state, so that the transition never sees a new screen with the old direction. */
  internal var change: ScreenChange by mutableStateOf(ScreenChange(from = null, to = null))
    private set

  val currentScreen: Screen?
    get() = change.to?.screen

  /** Counts what changes in the stack and the modals without a new screen, so that [isAtRoot] is read again. */
  private var edits by mutableIntStateOf(0)

  @Deprecated("Legacy code. Don't use it, please.")
  val modalBackHandling: Stack<ModalBackHandler> = ObservedStack { edits++ }

  @Deprecated("Legacy code. Use Compose `BackHandler {}` instead.")
  val onBackPressed: MutableMap<Screen, () -> Boolean> = mutableMapOf()

  private val backStack: Stack<ScreenEntry> = Stack()

  /**
   * The states of the screens are saved by this number. Android restores them after it ended the app,
   * so a number of that time must not come back for another screen.
   */
  private var opened = Random.nextInt(until = Int.MAX_VALUE / 2)
  var lastScreen: Screen? = null
    private set

  /** What [back] was given, until it is read or the next step. */
  private var result: Any? = null

  /** The screens from the bottom to the current one. */
  val stack: List<Screen>
    get() {
      // Both are read, so that whoever asks is told about the next change
      val current = change.to
      edits
      return backStack.map { it.screen } + listOfNotNull(current?.screen)
    }

  /** The entry that the panes of a wide window show: the topmost that is not a dialog. */
  internal val paneEntry: ScreenEntry?
    get() {
      val current = change.to
      edits
      if (current?.screen?.pane != PaneRole.Dialog) return current
      return backStack.lastOrNull { it.screen.pane != PaneRole.Dialog } ?: current
    }

  /** The openings from the bottom to the current one. */
  internal val entries: List<ScreenEntry>
    get() {
      change
      edits
      return backStack.toList() + listOfNotNull(change.to)
    }

  /** A window wide enough for two panes. Set by NavigationRoot. */
  var twoPane: Boolean = false

  /** The default of the tab root for the right pane. Not in the stack. */
  var paneDefault: Screen? by mutableStateOf(null)

  /** The icon of an empty right pane. Null while the list is still loading. */
  var paneEmptyIcon: Int? by mutableStateOf(null)

  /** Where the next [navigateTo] comes from. Cleared after each move. */
  var touchSide: PaneSide? = null

  /** The pane that has the focus, when no finger named a side. */
  var focusSide: PaneSide? = null

  /** The opening of [paneDefault] while it is shown, so a tap on it keeps the same entry. */
  internal var defaultEntry: ScreenEntry? by mutableStateOf(null)
    private set

  /** True when there is no screen to go back to and no 2.0 modal to close. Back is up to the screen then. */
  @Suppress("DEPRECATION")
  val isAtRoot: Boolean
    get() = previous == null && modalBackHandling.isEmpty()

  /** The screen that [back] would show. */
  internal val previous: ScreenEntry?
    get() {
      // Both are read, so that whoever asks is told about the next change
      change
      edits
      return backStack.lastOrNull()
    }

  /** Back only leaves the screen: the back gesture can show where it goes. */
  @Suppress("DEPRECATION")
  internal val isPlainBack: Boolean
    get() = previous != null && modalBackHandling.isEmpty() && currentScreen !in onBackPressed

  @Deprecated("Legacy code. Don't use it, please.")
  data class ModalBackHandler(
    val id: UUID,
    val onBackPressed: () -> Boolean
  )

  fun navigateTo(screen: Screen) {
    if (screen == lastScreen) return
    result = null
    if (!twoPane) {
      push(screen)
      return
    }
    navigateInPanes(screen)
  }

  /** Puts [MainScreen] under a page that was opened without a list, as a widget or a notification does. */
  fun insertPaneRoot() {
    if (backStack.any { it.screen == MainScreen } || currentScreen == MainScreen) return
    opened++
    val root = ScreenEntry(MainScreen, depth = 1, id = opened)
    val rest = entries
    backStack.clear()
    backStack.push(root)
    rest.dropLast(1).forEachIndexed { index, entry ->
      entry.depth = index + 2
      backStack.push(entry)
    }
    change.to?.let { it.depth = rest.size + 1 }
    edits++
  }

  private fun navigateInPanes(screen: Screen) {
    val role = screen.pane
    if (role == PaneRole.Dialog || role == PaneRole.Full) {
      touchSide = null
      push(screen)
      return
    }
    val side = touchSide ?: focusSide ?: PaneSide.Right
    touchSide = null
    if (side == PaneSide.Left) {
      dropAboveLeft()
      push(screen)
      return
    }
    promoteDefault()
    push(screen)
  }

  private fun dropAboveLeft() {
    val pages = entries.filter { it.screen.pane != PaneRole.Dialog }
    // A list on top is the right pane, unless it is the tab root
    val below = pages.dropLast(1).lastOrNull { it.screen.pane == PaneRole.List }
    val left = below ?: pages.lastOrNull { it.screen.pane == PaneRole.List } ?: return
    while (change.to != null && change.to !== left && !backStack.empty()) {
      val below = backStack.pop()
      lastScreen = below.screen
      show(below)
    }
    edits++
  }

  private fun promoteDefault() {
    val chosen = paneDefault ?: return
    val panes = panesOf(stack, twoPane = true, default = chosen)
    if (!panes.rightIsDefault) return
    val kept = defaultEntry?.takeIf { it.screen == chosen }
    if (kept != null) {
      change.to?.let(backStack::push)
      lastScreen = chosen
      show(kept)
    } else {
      push(chosen)
    }
  }

  private fun push(screen: Screen) {
    if (lastScreen != null) {
      change.to?.let(backStack::push)
    }
    lastScreen = screen
    // After a back stack reset the same screen can be opened again
    if (screen == currentScreen) return
    opened++
    show(ScreenEntry(screen, depth = (change.to?.depth ?: 0) + 1, id = opened))
  }

  fun backStackEmpty() = backStack.empty()

  /** False for a screen that nobody can come back to. */
  internal fun isOpen(entry: ScreenEntry): Boolean = entry == change.to || entry in backStack

  /** The ids of the current screen and of all that are below it. */
  internal fun openIds(): Set<Int> = backStack.mapTo(HashSet()) { it.id }.apply {
    change.to?.let { add(it.id) }
    defaultEntry?.let { add(it.id) }
  }

  private fun popBackStack() {
    backStack.pop()
  }

  @Deprecated("Legacy code. Don't use it, please.")
  fun onBackPressed(): Boolean {
    if (modalBackHandling.isNotEmpty()) {
      return modalBackHandling.peek().onBackPressed()
    }
    val specialHandling = onBackPressed.getOrDefault(currentScreen) { false }.invoke()
    return specialHandling || back()
  }

  /** [result] is for the screen that comes back, which reads it with [takeResult]. */
  fun back(result: Any? = null): Boolean {
    if (!backStack.empty()) {
      this.result = result
      val entry = backStack.pop()
      lastScreen = entry.screen
      show(entry)
      return true
    }
    return false
  }

  /** What the screen that was just left came back with. It can be read once. */
  fun takeResult(): Any? = result.also { result = null }

  /** Takes the screens below the current one for which [drop] is true out of the stack: what they show is gone. */
  fun forget(drop: (Screen) -> Boolean) {
    if (backStack.removeAll { drop(it.screen) }) edits++
  }

  /**
   * Goes back to [screen], without the screens for which [drop] is true. When [screen] is not below
   * the current one, it is put there first, so it still comes as a step back.
   */
  fun backTo(screen: Screen, drop: (Screen) -> Boolean = { false }) {
    forget(drop)
    val current = change.to
    if (current?.screen == screen) return
    if (backStack.lastOrNull()?.screen != screen) {
      val depth = (backStack.lastOrNull()?.depth ?: 0) + 1
      opened++
      backStack.push(ScreenEntry(screen, depth = depth, id = opened))
      current?.let { it.depth = maxOf(it.depth, depth + 1) }
    }
    back()
  }

  private fun show(entry: ScreenEntry) {
    change = ScreenChange(from = change.to, to = entry)
  }

  fun resetBackStack() {
    while (!backStackEmpty()) {
      popBackStack()
    }
    lastScreen = null
    result = null
    paneDefault = null
    paneEmptyIcon = null
    defaultEntry = null
    touchSide = null
    edits++
  }

  /** Keeps one opening of the default while the tab root is on top. */
  internal fun rememberDefault(screen: Screen?) {
    if (screen == null) {
      defaultEntry = null
      return
    }
    if (defaultEntry?.screen != screen) {
      opened++
      defaultEntry = ScreenEntry(screen, depth = (change.to?.depth ?: 0) + 1, id = opened)
    }
  }
}

/** A stack that says when it changes: all that the 2.0 modals do with it is add and remove. */
private class ObservedStack<T>(private val onChange: () -> Unit) : Stack<T>() {
  override fun add(element: T): Boolean = super.add(element).also { onChange() }

  override fun remove(element: T): Boolean = super.remove(element).also { onChange() }
}

/**
 * One opening of a screen and how deep it is. A deeper screen is always drawn above the others.
 * Not a data class: the same screen opened twice must not continue with the state of the first one.
 */
internal class ScreenEntry(val screen: Screen, var depth: Int, val id: Int)

internal data class ScreenChange(val from: ScreenEntry?, val to: ScreenEntry?) {
  /** The screen that comes or goes, while the other one stays below it. */
  val upper: ScreenEntry?
    get() = if (from != null && to != null && from.depth > to.depth) from else to
}

internal const val InPlace = 0f
internal const val OutOfSight = 1f
internal const val Covered = -1f

/**
 * Where [entry] comes from or goes to: [OutOfSight] when it is above the other screen and [Covered]
 * when it is below it. The first screen of the app is there at once.
 */
internal fun ScreenChange.awayPlaceOf(entry: ScreenEntry?): Float {
  val other = if (entry == to) from else to
  return when {
    entry == null || other == null -> InPlace
    entry.depth < other.depth -> Covered
    else -> OutOfSight
  }
}
