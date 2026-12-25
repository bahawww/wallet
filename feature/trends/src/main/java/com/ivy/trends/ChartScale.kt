package com.ivy.trends

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/**
 * The vertical axis of a chart. The [ticks] are a few round amounts, and zero is always one of them.
 * The axis goes a little past the highest and the lowest amount.
 */
@Immutable
data class ChartScale(
    val ticks: ImmutableList<Double>,
    private val bottom: Double,
    private val top: Double,
) {
    /** 0 at the bottom and 1 at the top. */
    fun part(value: Double): Float = ((value - bottom) / (top - bottom)).toFloat()
}

private val NiceSteps = listOf(1.0, 2.0, 2.5, 5.0)
private const val Room = 0.06

internal fun chartScale(values: List<Double>): ChartScale {
    val low = minOf(0.0, values.minOrNull() ?: 0.0)
    val high = maxOf(0.0, values.maxOrNull() ?: 0.0)
    val range = high - low
    if (range == 0.0) return ChartScale(ticks = persistentListOf(0.0), bottom = 0.0, top = 1.0)
    // At least two steps fit, and never four, so the amounts next to the lines do not touch
    val largest = range / 2
    val magnitude = 10.0.pow(floor(log10(largest)))
    val step = (NiceSteps.lastOrNull { it * magnitude <= largest } ?: NiceSteps.first()) * magnitude
    val from = ceil(low / step).toInt()
    val to = floor(high / step).toInt()
    return ChartScale(
        ticks = (from..to).map { it * step }.toImmutableList(),
        bottom = if (low < 0) low - range * Room else 0.0,
        top = if (high > 0) high + range * Room else 0.0
    )
}
