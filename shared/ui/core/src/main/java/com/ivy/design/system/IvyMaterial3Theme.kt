package com.ivy.design.system

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import com.ivy.ui.kit.KitTheme
import com.ivy.ui.motion.WalletMotion

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun IvyMaterial3Theme(
    isTrueBlack: Boolean,
    dark: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialExpressiveTheme(
        colorScheme = ivyColorScheme(dark = dark, isTrueBlack = isTrueBlack),
        motionScheme = WalletMotion,
        typography = WalletTypography,
        content = { KitTheme(dark, content) },
    )
}

fun ivyColorScheme(dark: Boolean, isTrueBlack: Boolean): ColorScheme = when {
    !dark -> LightColors
    isTrueBlack -> TrueBlackColors
    else -> DarkColors
}

/** The blue of the brand: the top of Home, the lock, the start of the onboarding and the widget. */
val ColorScheme.hero: Color
    get() = if (isLightPage()) Color(0xFF0B4FD0) else Color(0xFF0B45B8)
val ColorScheme.onHero: Color
    get() = Color.White

/** Less important text on [hero]. */
val ColorScheme.onHeroVariant: Color
    get() = Color(0xFFDCE5FF)

/** The line of a chart that is drawn on [hero]. */
val ColorScheme.heroAccent: Color
    get() = Color(0xFFDAE2FF)

/** Dots of the usual spending on [hero]. */
val ColorScheme.heroDots: Color
    get() = if (isLightPage()) Color(0xFFA9C0F7) else Color(0xFF9DB4F2)

/** Colors for the content on [hero]. The tones of the app are translucent white there. */
fun ColorScheme.onHeroScheme(): ColorScheme = copy(
    surface = hero,
    onSurface = onHero,
    onSurfaceVariant = onHeroVariant,
    primary = onHero,
    onPrimary = hero,
)

internal val ColorScheme.isOnHero: Boolean
    get() = surface == hero

// The surface of a scheme from onHeroScheme() is the hero itself
private fun ColorScheme.isLightPage(): Boolean = background.luminance() > 0.5f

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

// WCAG: black and white text have equal contrast on a background with this luminance.
private const val ReadableWithBlackLuminance = 0.179f

// WCAG 1.4.11: an icon needs a contrast of 3:1, and white has it up to a luminance of 0.3.
private const val MaxUserColorLuminance = 0.295f

// Only the brand blue has a hue. The page, the cards and the text are near-neutral.
// Cards (surfaceContainerLow) are brighter than the page (surface) in light and dark, and what
// covers the page (surfaceContainer) is brighter than a card in the dark.
private val LightColors = lightColorScheme(
    primary = Color(0xFF0B4FD0),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDAE2FF),
    onPrimaryContainer = Color(0xFF0A3A9E),
    inversePrimary = Color(0xFFB4C5FF),
    secondary = Color(0xFF565E74),
    onSecondary = Color(0xFFFFFFFF),
    // Tonal buttons are neutral. A chosen option is a primaryContainer
    secondaryContainer = Color(0xFFEDEEF2),
    onSecondaryContainer = Color(0xFF1A1B1F),
    tertiary = Color(0xFF9E4C00),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDBC7),
    tertiaryFixedDim = Color(0xFFFFB688),
    onTertiaryContainer = Color(0xFF733600),
    background = Color(0xFFFCFCFD),
    onBackground = Color(0xFF1A1B1F),
    surface = Color(0xFFFCFCFD),
    onSurface = Color(0xFF1A1B1F),
    surfaceVariant = Color(0xFFE6E7EC),
    onSurfaceVariant = Color(0xFF4A4D56),
    inverseSurface = Color(0xFF1A1B1F),
    inverseOnSurface = Color(0xFFFCFCFD),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF93000A),
    outline = Color(0xFF74777F),
    outlineVariant = Color(0xFFE2E3E8),
    scrim = Color(0xFF0A0B10),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFE2E3E8),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFAFAFD),
    surfaceContainerHigh = Color(0xFFEDEEF2),
    surfaceContainerHighest = Color(0xFFE2E3E8),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFB4C5FF),
    onPrimary = Color(0xFF0A2A78),
    primaryContainer = Color(0xFF0B45B8),
    onPrimaryContainer = Color(0xFFFFFFFF),
    inversePrimary = Color(0xFF0B4FD0),
    secondary = Color(0xFFBEC6E0),
    onSecondary = Color(0xFF283044),
    secondaryContainer = Color(0xFF33353D),
    onSecondaryContainer = Color(0xFFECEBEE),
    tertiary = Color(0xFFFFB688),
    onTertiary = Color(0xFF512400),
    tertiaryContainer = Color(0xFF733600),
    tertiaryFixedDim = Color(0xFFFFB688),
    onTertiaryContainer = Color(0xFFFFDBC7),
    background = Color(0xFF0E0F12),
    onBackground = Color(0xFFECEBEE),
    surface = Color(0xFF0E0F12),
    onSurface = Color(0xFFECEBEE),
    surfaceVariant = Color(0xFF33353D),
    onSurfaceVariant = Color(0xFFC6C8D0),
    inverseSurface = Color(0xFFECEBEE),
    inverseOnSurface = Color(0xFF0E0F12),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF8E9099),
    outlineVariant = Color(0xFF3A3C45),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF3D3F47),
    surfaceDim = Color(0xFF0E0F12),
    surfaceContainerLowest = Color(0xFF0A0B0D),
    surfaceContainerLow = Color(0xFF1D1E21),
    surfaceContainer = Color(0xFF282A31),
    surfaceContainerHigh = Color(0xFF33353D),
    surfaceContainerHighest = Color(0xFF3D3F47),
)

private val TrueBlackColors = DarkColors.copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceDim = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF141517),
)
