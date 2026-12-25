@file:Suppress("CompositionLocalAllowlist")

package com.ivy.ui.component

import android.annotation.SuppressLint
import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.ivy.ui.motion.isScreenCurrent

/**
 * What is below the status bar. One place knows it for the whole app, because two screens are on the
 * display while one of them opens.
 */
@Stable
class StatusBarGround {
    internal val darkParts = mutableStateListOf<() -> Boolean>()

    /** Something in the color of the page is above the screen, like the open add menu. */
    var isCovered by mutableStateOf(false)

    internal val isDark: Boolean
        get() = !isCovered && darkParts.any { it() }
}

/** Null in previews and screenshot tests, which have no status bar. */
@SuppressLint("ComposeCompositionLocalUsage")
val LocalStatusBarGround = staticCompositionLocalOf<StatusBarGround?> { null }

/** Gives the status bar white icons while the screen is open and [isDark] is true, also in the light theme. */
@Composable
fun DarkBelowStatusBar(isDark: () -> Boolean = { true }) {
    val ground = LocalStatusBarGround.current ?: return
    val latestIsDark by rememberUpdatedState(isDark)
    val current = isScreenCurrent()
    DisposableEffect(ground, current) {
        val part = { latestIsDark() }
        if (current) ground.darkParts.add(part)
        onDispose { ground.darkParts.remove(part) }
    }
}

/** Keeps the icons of the system bars readable. Once for the whole app. */
@Composable
fun SystemBarIcons(ground: StatusBarGround) {
    val lightTheme = MaterialTheme.colorScheme.surface.luminance() > LightLuminance
    val onDark by remember(ground) { derivedStateOf { ground.isDark } }
    val view = LocalView.current
    val window = (view.context as? Activity)?.window ?: return
    // Read here: a value that only the effect reads does not run it again
    val darkStatusIcons = lightTheme && !onDark
    SideEffect {
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = darkStatusIcons
            isAppearanceLightNavigationBars = lightTheme
        }
    }
}

private const val LightLuminance = 0.5f
