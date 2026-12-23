package com.ivy.design.system

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun IvyMaterial3Theme(
    isTrueBlack: Boolean,
    dark: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialExpressiveTheme(
        colorScheme = ivyColorScheme(dark = dark, isTrueBlack = isTrueBlack),
        motionScheme = MotionScheme.expressive(),
        typography = WalletTypography,
        content = content,
    )
}

fun ivyColorScheme(dark: Boolean, isTrueBlack: Boolean): ColorScheme = when {
    !dark -> LightColors
    isTrueBlack -> TrueBlackColors
    else -> DarkColors
}

/** The one block of brand color on a screen. It holds the number that the screen is about. */
val ColorScheme.hero: Color
    get() = if (isLight()) primary else primaryContainer
val ColorScheme.onHero: Color
    get() = if (isLight()) onPrimary else onPrimaryContainer

/** Second color of a chart that is drawn on [hero]. */
val ColorScheme.heroAccent: Color
    get() = tertiaryFixedDim

/** Money coming in. Expenses stay neutral (`onSurface`), so red is left for problems. */
val ColorScheme.income: Color
    get() = if (isLight()) Color(0xFF076830) else Color(0xFF84D994)

val ColorScheme.incomeContainer: Color
    get() = if (isLight()) Color(0xFFA0F6AE) else Color(0xFF005323)

val ColorScheme.onIncomeContainer: Color
    get() = if (isLight()) Color(0xFF005323) else Color(0xFFA0F6AE)

/** Attention without alarm: upcoming payments and budgets near their limit. */
val ColorScheme.warning: Color
    get() = if (isLight()) Color(0xFF855B00) else Color(0xFFFFBA3E)

val ColorScheme.warningContainer: Color
    get() = if (isLight()) Color(0xFFFFDEAE) else Color(0xFF604100)

val ColorScheme.onWarningContainer: Color
    get() = if (isLight()) Color(0xFF604100) else Color(0xFFFFDEAE)

/** Black or white, whichever is readable on a color picked by the user. */
fun contentColorOn(background: Color): Color =
    if (background.luminance() > ReadableWithBlackLuminance) Color.Black else Color.White

/** Every icon on a [userColor] has this color, so icons look the same next to each other. */
val OnUserColor: Color = Color.White

/**
 * The tone in which a color picked by the user is shown. It keeps the hue and gets only as dark
 * as [OnUserColor] needs to stand out.
 */
fun userColor(picked: Color): Color {
    val luminance = picked.luminance()
    if (luminance <= MaxUserColorLuminance) return picked
    val linear = picked.convert(ColorSpaces.LinearSrgb)
    // Half of the change removes white, so pastels do not turn gray. The rest dims the color.
    val white = ((luminance - MaxUserColorLuminance) / 2)
        .coerceAtMost(minOf(linear.red, linear.green, linear.blue))
    val dim = MaxUserColorLuminance / (luminance - white)
    return linear.copy(
        red = (linear.red - white) * dim,
        green = (linear.green - white) * dim,
        blue = (linear.blue - white) * dim
    ).convert(ColorSpaces.Srgb)
}

/** Digits of equal width, so amounts line up and do not jump when they change. */
fun TextStyle.tabularNumbers(): TextStyle = copy(fontFeatureSettings = "tnum")

private fun ColorScheme.isLight(): Boolean = surface.luminance() > 0.5f

// WCAG: black and white text have equal contrast on a background with this luminance.
private const val ReadableWithBlackLuminance = 0.179f

// WCAG 1.4.11: an icon needs a contrast of 3:1, and white has it up to a luminance of 0.3.
private const val MaxUserColorLuminance = 0.295f

// HCT tonal palettes: lapis primary, terracotta tertiary, near-neutral surfaces.
// Cards (surfaceContainerLow) are brighter than the page (surface) in light and dark.
private val LightColors = lightColorScheme(
    primary = Color(0xFF004FCF),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDBE1FF),
    onPrimaryContainer = Color(0xFF003A9D),
    inversePrimary = Color(0xFFB4C5FF),
    secondary = Color(0xFF565E74),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDAE2FC),
    onSecondaryContainer = Color(0xFF3A4257),
    tertiary = Color(0xFF9E4C00),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDBC7),
    tertiaryFixedDim = Color(0xFFFFB688),
    onTertiaryContainer = Color(0xFF733600),
    background = Color(0xFFF2F0F3),
    onBackground = Color(0xFF1B1B1E),
    surface = Color(0xFFF2F0F3),
    onSurface = Color(0xFF1B1B1E),
    surfaceVariant = Color(0xFFE0E2EC),
    onSurfaceVariant = Color(0xFF4D5058),
    inverseSurface = Color(0xFF303032),
    inverseOnSurface = Color(0xFFF2F0F3),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF93000A),
    outline = Color(0xFF74777F),
    outlineVariant = Color(0xFFC4C6CF),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFEFBFE),
    surfaceDim = Color(0xFFDBD9DC),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFEFBFE),
    surfaceContainer = Color(0xFFECEAED),
    surfaceContainerHigh = Color(0xFFE7E5E7),
    surfaceContainerHighest = Color(0xFFDEDCDF),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFB4C5FF),
    onPrimary = Color(0xFF002A77),
    primaryContainer = Color(0xFF0042B1),
    onPrimaryContainer = Color(0xFFE3E7FF),
    inversePrimary = Color(0xFF004FCF),
    secondary = Color(0xFFBEC6E0),
    onSecondary = Color(0xFF283044),
    secondaryContainer = Color(0xFF3E465C),
    onSecondaryContainer = Color(0xFFDAE2FC),
    tertiary = Color(0xFFFFB688),
    onTertiary = Color(0xFF512400),
    tertiaryContainer = Color(0xFF733600),
    tertiaryFixedDim = Color(0xFFFFB688),
    onTertiaryContainer = Color(0xFFFFDBC7),
    background = Color(0xFF131315),
    onBackground = Color(0xFFE4E2E4),
    surface = Color(0xFF131315),
    onSurface = Color(0xFFE4E2E4),
    surfaceVariant = Color(0xFF43474E),
    onSurfaceVariant = Color(0xFFC4C6CF),
    inverseSurface = Color(0xFFE4E2E4),
    inverseOnSurface = Color(0xFF303032),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF8E9099),
    outlineVariant = Color(0xFF43474E),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF39393B),
    surfaceDim = Color(0xFF131315),
    surfaceContainerLowest = Color(0xFF0D0E10),
    surfaceContainerLow = Color(0xFF1F1F22),
    surfaceContainer = Color(0xFF232426),
    surfaceContainerHigh = Color(0xFF2B2C2E),
    surfaceContainerHighest = Color(0xFF39393B),
)

private val TrueBlackColors = DarkColors.copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceDim = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF17181A),
    surfaceContainer = Color(0xFF1B1B1E),
    surfaceContainerHigh = Color(0xFF232426),
    surfaceContainerHighest = Color(0xFF2B2C2E),
)
