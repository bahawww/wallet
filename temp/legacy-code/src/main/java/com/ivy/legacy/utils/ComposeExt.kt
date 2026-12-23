package com.ivy.legacy.utils

import android.annotation.SuppressLint
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.core.graphics.Insets
import androidx.core.view.WindowInsetsCompat
import com.ivy.ui.motion.isScreenCurrent

@Deprecated("Old design system. Use `:ivy-design` and Material3")
@Composable
fun windowInsets(): WindowInsetsCompat {
    val rootView = LocalView.current
    return WindowInsetsCompat.toWindowInsetsCompat(rootView.rootWindowInsets, rootView)
}

@Deprecated("Old design system. Use `:ivy-design` and Material3")
@Composable
fun statusBarInset(): Int {
    val windowInsets = windowInsets()
    return windowInsets.getInsets(WindowInsetsCompat.Type.statusBars()).top
}

@Deprecated("Old design system. Use `:ivy-design` and Material3")
@Composable
fun navigationBarInset(): Int {
    return navigationBarInsets().bottom
}

@Deprecated("Old design system. Use `:ivy-design` and Material3")
@Composable
fun navigationBarInsets(): Insets {
    val windowInsets = windowInsets()
    return windowInsets.getInsets(WindowInsetsCompat.Type.navigationBars())
}

@Deprecated("Old design system. Use `:ivy-design` and Material3")
@Composable
fun keyboardOnlyWindowInsets(): Insets {
    val windowInsets = windowInsets()
    return windowInsets.getInsets(
        WindowInsetsCompat.Type.ime()
    )
}

@Deprecated("Old design system. Use `:ivy-design` and Material3")
@Composable
fun <T> densityScope(densityScope: @Composable Density.() -> T): T {
    return with(LocalDensity.current) { densityScope() }
}

@Deprecated("Old design system. Use `:ivy-design` and Material3")
@SuppressLint("ComposableNaming")
@Composable
fun onScreenStart(
    cleanUp: () -> Unit = {},
    start: () -> Unit
) {
    val latestStart by rememberUpdatedState(start)
    val latestCleanup by rememberUpdatedState(cleanUp)
    // The screen can come back before it is gone, when another one used the same view model
    val current = isScreenCurrent()
    DisposableEffect(current) {
        if (current) latestStart()
        onDispose { if (current) latestCleanup() }
    }
}

/** Focuses a field one frame after it appears, so that it is ready to show its focused state. */
@Composable
fun FocusOnStart(focusRequester: FocusRequester, enabled: Boolean = true) {
    LaunchedEffect(Unit) {
        if (enabled) {
            withFrameNanos { }
            focusRequester.requestFocus()
        }
    }
}

@Composable
fun rememberInteractionSource(): MutableInteractionSource = remember { MutableInteractionSource() }

@Deprecated("Old design system. Use `:ivy-design` and Material3")
fun Modifier.consumeClicks(interactionSource: MutableInteractionSource) =
    clickableNoIndication(interactionSource) {
        // consume click
    }

@Deprecated("Old design system. Use `:ivy-design` and Material3")
fun Modifier.clickableNoIndication(
    interactionSource: MutableInteractionSource,
    onClick: () -> Unit
): Modifier {
    return this.clickable(
        interactionSource = interactionSource,
        onClick = onClick,
        role = null,
        indication = null
    )
}

@Deprecated("Old design system. Use `:ivy-design` and Material3")
fun selectEndTextFieldValue(text: String?) = TextFieldValue(
    text = text ?: "",
    selection = TextRange(text?.length ?: 0)
)

@Deprecated("Old design system. Use `:ivy-design` and Material3")
@Composable
fun Dp.toDensityPx() = densityScope { toPx() }

@Deprecated("Old design system. Use `:ivy-design` and Material3")
@Composable
fun Int.toDensityDp() = densityScope { toDp() }

@Deprecated("Old design system. Use `:ivy-design` and Material3")
@Composable
fun Float.toDensityDp() = densityScope { toDp() }
