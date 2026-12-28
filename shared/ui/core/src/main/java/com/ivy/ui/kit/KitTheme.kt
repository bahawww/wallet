@file:Suppress("CompositionLocalAllowlist")

package com.ivy.ui.kit

import android.annotation.SuppressLint
import androidx.compose.animation.core.Easing
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp

private val LocalKitColors = staticCompositionLocalOf { KitLight }
private val LocalKitShadows = staticCompositionLocalOf { KitShadows(dark = false) }
private val LocalKitType = staticCompositionLocalOf<KitType> { error("No KitTheme") }
private val LocalKitWindow = staticCompositionLocalOf<KitWindowSize> { error("No KitTheme") }
private val LocalKitCalm = staticCompositionLocalOf { false }

object Kit {
    val colors: KitColors
        @Composable @ReadOnlyComposable
        get() = LocalKitColors.current
    val type: KitType
        @Composable @ReadOnlyComposable
        get() = LocalKitType.current
    val shadow: KitShadows
        @Composable @ReadOnlyComposable
        get() = LocalKitShadows.current
    val window: KitWindowSize
        @Composable @ReadOnlyComposable
        get() = LocalKitWindow.current

    /** No motion: start everything in its final state. Also true in previews and snapshots. */
    val calm: Boolean
        @Composable @ReadOnlyComposable
        get() = LocalKitCalm.current
    val ease: Easing get() = KitCurve.Move
    val easeTap: Easing get() = KitCurve.Tap
}

/** Only gives values. Material stays the job of IvyMaterial3Theme, which calls this. */
@SuppressLint("ComposeCompositionLocalUsage")
@Composable
fun KitTheme(dark: Boolean, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val pixels = LocalWindowInfo.current.containerSize
    val configuration = LocalConfiguration.current
    val language = configuration.locales[0].language
    val window = remember(pixels, density, configuration) {
        // Some previews have no window
        val size = if (pixels.width > 0) {
            with(density) { DpSize(pixels.width.toDp(), pixels.height.toDp()) }
        } else {
            DpSize(configuration.screenWidthDp.dp, configuration.screenHeightDp.dp)
        }
        KitWindowSize(size, density.fontScale)
    }
    val type = remember(window, density, language) {
        KitType(density, window.size.width, isTightLanguage(language))
    }
    CompositionLocalProvider(
        LocalKitColors provides if (dark) KitDark else KitLight,
        LocalKitShadows provides remember(dark) { KitShadows(dark) },
        LocalKitType provides type,
        LocalKitWindow provides window,
        LocalKitCalm provides rememberIsCalm(),
        content = content,
    )
}

/** Inside a sheet. */
@Composable
fun KitSheetColors(content: @Composable () -> Unit) {
    val colors = Kit.colors
    CompositionLocalProvider(LocalKitColors provides remember(colors) { colors.inSheet() }, content = content)
}

/** Inside a dialog of a wide window. */
@Composable
fun KitDialogColors(content: @Composable () -> Unit) {
    val colors = Kit.colors
    CompositionLocalProvider(LocalKitColors provides remember(colors) { colors.inDialog() }, content = content)
}

/** For the parts of Material that remain, like the selection of a text field. Used once no 2.0 screen is left. */
fun kitColorScheme(dark: Boolean): ColorScheme {
    val c = if (dark) KitDark else KitLight
    return (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = c.pri, onPrimary = c.onpri, primaryContainer = c.sel, onPrimaryContainer = c.on,
        secondary = c.on2, onSecondary = c.bg, secondaryContainer = c.sf, onSecondaryContainer = c.on,
        tertiary = c.on2, onTertiary = c.bg, tertiaryContainer = c.sf, onTertiaryContainer = c.on,
        background = c.bg, onBackground = c.on, surface = c.bg, onSurface = c.on,
        surfaceVariant = c.sf, onSurfaceVariant = c.on2, surfaceTint = c.bg,
        inverseSurface = c.pri, inverseOnSurface = c.onpri, inversePrimary = c.onpri,
        error = c.on, onError = c.bg, errorContainer = c.sf, onErrorContainer = c.on,
        outline = c.on4, outlineVariant = c.sel, scrim = c.scrim,
        surfaceBright = c.bg, surfaceDim = c.sf, surfaceContainerLowest = c.bg, surfaceContainerLow = c.bg,
        surfaceContainer = c.dockS, surfaceContainerHigh = c.sf, surfaceContainerHighest = c.sel,
    )
}
