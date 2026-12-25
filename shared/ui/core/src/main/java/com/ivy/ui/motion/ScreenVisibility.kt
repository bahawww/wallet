@file:Suppress("CompositionLocalAllowlist")

package com.ivy.ui.motion

import android.annotation.SuppressLint
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * The enter and exit transition of the screen that the content is on. Null in screenshot tests and
 * previews that do not go through the navigation.
 */
@SuppressLint("ComposeCompositionLocalUsage")
val LocalScreenVisibilityScope = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

/** False from the moment that the screen starts to leave, while it is still on the display. */
@Composable
fun isScreenCurrent(): Boolean =
    LocalScreenVisibilityScope.current?.transition?.targetState != EnterExitState.PostExit
