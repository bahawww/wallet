package com.ivy.savingsgoals

import androidx.compose.ui.graphics.toArgb
import com.ivy.design.IVY_COLOR_PICKER_COLORS_FREE

/** Neighbors in the color picker look alike, so the goals take every third color. */
private const val PaletteStep = 3

/** The main colors of the color picker. Its light and dark variants are too close to these. */
internal val GoalPalette: List<Int> = IVY_COLOR_PICKER_COLORS_FREE.let { colors ->
    List(colors.size) { colors[it * PaletteStep % colors.size].toArgb() }
}

/**
 * The colors of the goals, in their order. A goal without a [stored] color, saved before goals
 * had one, takes the first of the [palette] that no other goal uses.
 */
internal fun goalColors(stored: List<Int?>, palette: List<Int> = GoalPalette): List<Int> {
    val used = stored.filterNotNull().toMutableList()
    return stored.map { color -> color ?: unusedColor(used, palette).also { used += it } }
}

/** The first color that is not [used] yet. When all of them are, the palette starts over. */
internal fun unusedColor(used: List<Int>, palette: List<Int> = GoalPalette): Int =
    palette.minBy { color -> used.count { it == color } }
