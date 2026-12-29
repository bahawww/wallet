package com.ivy.navigation

import android.annotation.SuppressLint
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf

/** The screen that the right pane shows, or null when there is no mark. Snapshots and tests set it. */
@SuppressLint("ComposeCompositionLocalUsage")
@Suppress("CompositionLocalAllowlist")
val LocalPaneSelection = compositionLocalOf<Screen?> { null }

/** True when the right pane shows a screen that [matches]. */
@Composable
fun isPaneSelected(matches: (Screen) -> Boolean): Boolean {
    val selected = LocalPaneSelection.current
    return selected != null && matches(selected)
}

/**
 * The default of a tab root for the right pane. Both null = still loading.
 * Call it from the Screen, not from its UI.
 */
@Composable
fun PaneDefault(screen: Screen?, @DrawableRes emptyIcon: Int?) {
    val navigation = navigation()
    DisposableEffect(screen, emptyIcon) {
        navigation.paneDefault = screen
        navigation.paneEmptyIcon = emptyIcon
        onDispose {
            if (navigation.paneDefault == screen) {
                navigation.paneDefault = null
                navigation.paneEmptyIcon = null
            }
        }
    }
}

/** Which side of a two pane window the next navigation comes from. */
enum class PaneSide { Left, Right }
