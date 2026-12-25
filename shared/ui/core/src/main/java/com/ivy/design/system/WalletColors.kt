package com.ivy.design.system

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

internal fun ColorScheme.isLight(): Boolean = surface.luminance() > 0.5f

private fun ColorScheme.pick(light: Long, dark: Long): Color = Color(if (isLight()) light else dark)

/** The line of what is spent, and what is below it down to the edge of the card. */
val ColorScheme.spending: Color get() = pick(0xFF34558B, 0xFFA3BAE2)
val ColorScheme.belowSpending: Color get() = pick(0xFFCBDBFA, 0xFF172C54)

/** Dots of the usual or average spending. */
val ColorScheme.usualSpending: Color get() = pick(0xFF6E83AE, 0xFF6F86B5)

/** The line of what comes in. Brighter than the text color [income]. */
val ColorScheme.incomeLine: Color get() = pick(0xFF178A43, 0xFF6CCB7F)

/** Buttons and choices at rest. It is translucent, so it works on the page, on sheets and on [hero]. */
val ColorScheme.chip: Color get() = if (isOnHero) Color(0x2BFFFFFF) else pick(0x132E4270, 0x1CFFFFFF)

/** A chosen option and the open tab. */
val ColorScheme.active: Color get() = primaryContainer
val ColorScheme.onActive: Color get() = onPrimaryContainer

/** The circle behind an icon and the icon on it. */
val ColorScheme.iconCircle: Color get() = pick(0x132E4270, 0x17FFFFFF)
val ColorScheme.onIconCircle: Color get() = pick(0xFF343A46, 0xFFDDDFE6)

/** Hairlines between the rows of a card. */
val ColorScheme.divider: Color get() = pick(0x171A1B1F, 0x13FFFFFF)

/** The empty part of a progress bar. */
val ColorScheme.track: Color get() = pick(0x1F1A1B1F, 0x29FFFFFF)

/** The dock is glass, and [sheet] where the glass can't be blurred. */
val ColorScheme.dock: Color get() = pick(0xC7FAFAFD, 0xB8282A31)
val ColorScheme.dockEdge: Color get() = pick(0x141A1B1F, 0x17FFFFFF)

/** Sheets, menus and everything else that covers the page. */
val ColorScheme.sheet: Color get() = surfaceContainer

/** The edge and the shadow of a card on the light page. A dark card is only brighter. */
internal val ColorScheme.cardEdge: Color get() = pick(0x13203460, 0x00000000)
internal val ColorScheme.cardShadow: Color get() = pick(0x13203460, 0x00000000)

/** What floats over the page: the dock, the add button and its menu. */
val ColorScheme.floatingShadow: Color get() = pick(0x24141828, 0x73000000)

/**
 * Tones for the parts of the total balance, from the largest part to the smallest: the color of the
 * text, paler for each part. They say only which part is which, so they do not depend on the colors
 * that the user picked.
 */
fun ColorScheme.partOfTotal(index: Int): Color {
    val alphas = when {
        isOnHero -> HeroParts
        isLight() -> LightParts
        else -> DarkParts
    }
    return onSurface.copy(alpha = alphas[index.coerceIn(alphas.indices)])
}

/** How many parts of the total have a tone of their own. */
const val PartsOfTotal = 4

private val LightParts = listOf(1f, 0.56f, 0.34f, 0.18f)
private val DarkParts = listOf(1f, 0.62f, 0.38f, 0.2f)
private val HeroParts = listOf(1f, 0.66f, 0.42f, 0.26f)
