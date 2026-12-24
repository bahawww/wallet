package com.ivy.trends

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/** The vertical axis of a chart: a few round amounts, and zero is always one of them. */
internal data class ChartScale(val ticks: List<Double>) {
    val bottom = ticks.first()
    val top = ticks.last().takeIf { it > bottom } ?: (bottom + 1)

    /** 0 at [bottom] and 1 at [top]. */
    fun part(value: Double): Float = ((value - bottom) / (top - bottom)).toFloat()
}

private val NiceSteps = listOf(1.0, 2.0, 2.5, 5.0, 10.0)

internal fun chartScale(values: List<Double>): ChartScale {
    val low = minOf(0.0, values.minOrNull() ?: 0.0)
    val high = maxOf(0.0, values.maxOrNull() ?: 0.0)
    if (high == low) return ChartScale(listOf(0.0))
    // At most two steps cover the range on one side of zero
    val rough = (high - low) / 2
    val magnitude = 10.0.pow(floor(log10(rough)))
    val step = NiceSteps.first { it * magnitude >= rough } * magnitude
    val from = floor(low / step).toInt()
    val to = ceil(high / step).toInt()
    return ChartScale((from..to).map { it * step })
}
