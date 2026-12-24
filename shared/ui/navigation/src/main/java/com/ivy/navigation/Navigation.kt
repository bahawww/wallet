package com.ivy.navigation

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Stack
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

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
    show(ScreenEntry(screen, (change.to?.depth ?: 0) + 1))
  }

  fun backStackEmpty() = backStack.empty()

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
internal class ScreenEntry(val screen: Screen, val depth: Int)

internal data class ScreenChange(val from: ScreenEntry?, val to: ScreenEntry?) {
  /** The screen that comes or goes, while the other one stays below it. */
  val upper: ScreenEntry?
    get() = if (from != null && to != null && from.depth > to.depth) from else to
}

/**
 * Whether [entry] comes or goes now. The others keep still and opaque, so nothing shows through,
 * also when one screen replaces another at the same depth.
 */
internal fun ScreenChange.isMoving(entry: ScreenEntry?): Boolean {
  if (entry == null || from == null || to == null) return false
  return if (entry == to) entry.depth > from.depth else entry.depth > to.depth
}

/**
 * The key of the container on [entry] that opens or closes now. Null for the opened screen itself,
 * because one of its rows can have the same key, and for an older screen that is still leaving.
 */
internal fun ScreenChange.openedFrom(entry: ScreenEntry?): String? =
  upper?.takeIf { it != entry && (entry == from || entry == to) }?.screen?.containerKey
