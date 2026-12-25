package com.ivy.navigation

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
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

  @Deprecated("Legacy code. Don't use it, please.")
  val modalBackHandling: Stack<ModalBackHandler> = Stack()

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

  @Deprecated("Legacy code. Don't use it, please.")
  data class ModalBackHandler(
    val id: UUID,
    val onBackPressed: () -> Boolean
  )

  fun navigateTo(screen: Screen) {
    if (screen == lastScreen) return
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

  fun back(): Boolean {
    if (!backStack.empty()) {
      val entry = backStack.pop()
      lastScreen = entry.screen
      show(entry)
      return true
    }
    return false
  }

  private fun show(entry: ScreenEntry) {
    change = ScreenChange(from = change.to, to = entry)
  }

  fun resetBackStack() {
    while (!backStackEmpty()) {
      popBackStack()
    }
    lastScreen = null
  }
}

/**
 * One opening of a screen and how deep it is. A deeper screen is always drawn above the others.
 * Not a data class: the same screen opened twice must not continue with the state of the first one.
 */
internal class ScreenEntry(val screen: Screen, val depth: Int, val id: Int)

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
