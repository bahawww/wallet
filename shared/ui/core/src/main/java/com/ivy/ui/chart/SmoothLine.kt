package com.ivy.ui.chart

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

/**
 * A line without corners through the [points], which go from left to right, up to the one at [until].
 * It never rises above or falls below the points that it connects, so the chart does not show an
 * amount that is not there.
 */
internal fun smoothLine(
    points: List<Offset>,
    slopes: List<Float> = smoothSlopes(points),
    until: Int = points.lastIndex,
): Path = Path().apply {
    if (points.isEmpty()) return@apply
    moveTo(points.first().x, points.first().y)
    for (i in 1..until) {
        val from = points[i - 1]
        val to = points[i]
        val third = (to.x - from.x) / 3
        cubicTo(
            x1 = from.x + third,
            y1 = from.y + slopes[i - 1] * third,
            x2 = to.x - third,
            y2 = to.y - slopes[i] * third,
            x3 = to.x,
            y3 = to.y
        )
    }
}

/** A place on [smoothLine], also between two points. */
internal fun placeOnLine(points: List<Offset>, slopes: List<Float>, index: Float): Offset {
    val i = index.toInt().coerceIn(points.indices)
    if (i == points.lastIndex) return points[i]
    val from = points[i]
    val to = points[i + 1]
    val third = (to.x - from.x) / 3
    val t = (index - i).coerceIn(0f, 1f)
    val u = 1 - t
    val y = u * u * u * from.y +
        3 * u * u * t * (from.y + slopes[i] * third) +
        3 * u * t * t * (to.y - slopes[i + 1] * third) +
        t * t * t * to.y
    return Offset(from.x + (to.x - from.x) * t, y)
}

/** The slope of the line in each point. It is flat where the line turns. */
internal fun smoothSlopes(points: List<Offset>): List<Float> {
    if (points.size < 2) return points.map { 0f }
    val steps = points.zipWithNext { from, to ->
        if (to.x > from.x) (to.y - from.y) / (to.x - from.x) else 0f
    }
    return points.indices.map { i ->
        when (i) {
            0 -> steps.first()
            points.lastIndex -> steps.last()
            else -> {
                val before = steps[i - 1]
                val after = steps[i]
                // The harmonic mean keeps the line between its points
                if (before * after > 0f) 2 * before * after / (before + after) else 0f
            }
        }
    }
}

/**
 * The shape for the line of a [total] that only grows. A day with a large expense becomes a rise over
 * some days instead of a step. The last point is exact. Only for drawing: what the chart says when it
 * is read comes from [total].
 */
fun softTotal(total: List<Double>): List<Double> {
    if (total.isEmpty()) return total
    val last = total.lastIndex
    val spent = total[last]
    val average = spent / total.size
    fun at(day: Int): Double = when {
        // Before the first day the line comes from the left at the average pace
        day < 0 -> max(0.0, total[0] + day * average)
        // After the last day it goes on as it came
        day > last -> 2 * spent - total[max(0, 2 * last - day)]
        else -> total[day]
    }
    return total.indices.map { day ->
        if (day == last) {
            spent
        } else {
            min(spent, weightedAround(day, TotalReach, TotalSpread) { at(it) })
        }
    }
}

/** The shape for the line of amounts per day. Only for drawing, like [softTotal]. */
fun softDays(days: List<Double>): List<Double> = days.indices.map { day ->
    weightedAround(day, DaysReach, DaysSpread) { days.getOrNull(it) }
}

/** The mean of the values around [day]. The closer one is, the more it counts. */
private inline fun weightedAround(day: Int, reach: Int, spread: Double, value: (Int) -> Double?): Double {
    var sum = 0.0
    var weights = 0.0
    for (offset in -reach..reach) {
        val near = value(day + offset) ?: continue
        val weight = exp(-offset * offset / spread)
        sum += near * weight
        weights += weight
    }
    return sum / weights
}

private const val TotalReach = 6
private const val TotalSpread = 6.0
private const val DaysReach = 4
private const val DaysSpread = 5.0
