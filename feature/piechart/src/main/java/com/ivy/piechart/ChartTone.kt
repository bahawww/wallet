package com.ivy.piechart

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.luminance
import com.ivy.data.model.Category
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * The colors of the chart. The colors that people pick for their categories can be too pale, too dark
 * or all the same, so a category gets the tone that is closest to its own color.
 */
@Suppress("MagicNumber")
enum class ChartTone(private val light: Color, private val dark: Color) {
    Orange(Color(0xFFD9622B), Color(0xFFFF9A73)),
    Green(Color(0xFF12946B), Color(0xFF6FCBA9)),
    Purple(Color(0xFF7352D6), Color(0xFFB49CFF)),
    Blue(Color(0xFF2E6BE0), Color(0xFF86B0FF)),
    Pink(Color(0xFFD63F7F), Color(0xFFFF8FBB)),
    Gold(Color(0xFF9A7400), Color(0xFFF2CE6B)),
    Cyan(Color(0xFF0891B2), Color(0xFF62CFE6)),

    /** Of the small categories, for which there is no tone left. */
    Neutral(Color(0xFF7B7F8A), Color(0xFF9DA1AD));

    internal val hue: Float? = hueOf(light)

    /** Over a selected row. The pale color of the dark theme would make a dark card grey. */
    val tint: Color get() = light

    fun on(colors: ColorScheme): Color = if (colors.surface.luminance() > HalfLight) light else dark

    companion object {
        /** All that have a hue, in the order in which categories without a color get them. */
        val Colored: List<ChartTone> = entries - Neutral
    }
}

/**
 * A different tone for each of the [categories], of which there are at most as many as tones. When two
 * have the same color, the one that is first in the user's own order keeps it. The amounts have no say,
 * because a category must not change its color from month to month.
 */
internal fun tonesOf(categories: List<CategoryAmount>): Map<String, ChartTone> {
    val free = ChartTone.Colored.toMutableList()
    val tones = mutableMapOf<String, ChartTone>()
    val ordered = categories.sortedBy { it.category?.orderNum ?: Double.MAX_VALUE }
    val hues = ordered.associate { it.key to it.category?.let(::hueOf) }
    ordered.forEach {
        val own = ChartTone.Colored.closestTo(hues[it.key])
        if (own != null && free.remove(own)) tones[it.key] = own
    }
    ordered.filter { it.key !in tones }.forEach {
        val other = free.closestTo(hues[it.key]) ?: free.first()
        free.remove(other)
        tones[it.key] = other
    }
    return tones
}

private fun List<ChartTone>.closestTo(hue: Float?): ChartTone? =
    hue?.let { minByOrNull { tone -> tone.hue?.let { distance(it, hue) } ?: FullCircle } }

private fun distance(hue: Float, other: Float): Float =
    abs(hue - other).let { minOf(it, FullCircle - it) }

private fun hueOf(category: Category): Float? = hueOf(Color(category.color.value))

/** In degrees, as the eye sees it. A gray has none. */
private fun hueOf(color: Color): Float? {
    val (_, a, b) = color.convert(ColorSpaces.Oklab)
    if (hypot(a, b) < LeastChroma) return null
    val degrees = Math.toDegrees(atan2(b, a).toDouble()).toFloat()
    return (degrees + FullCircle) % FullCircle
}

private const val HalfLight = 0.5f
private const val FullCircle = 360f
private const val LeastChroma = 0.03f
