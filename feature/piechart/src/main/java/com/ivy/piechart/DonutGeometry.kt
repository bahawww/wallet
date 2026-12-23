package com.ivy.piechart

private const val FullCircle = 360.0

/**
 * Degrees of each slice of a ring. A slice never gets less than [minSweep], so the smallest
 * category stays visible; the larger slices give up the space for it.
 */
internal fun sliceSweeps(amounts: List<Double>, minSweep: Double): List<Double> {
    if (amounts.isEmpty()) return emptyList()
    val min = minSweep.coerceAtMost(FullCircle / amounts.size)
    var small = emptySet<Int>()
    while (true) {
        val freeSweep = FullCircle - small.size * min
        val freeAmount = amounts.filterIndexed { index, _ -> index !in small }.sum()
        val sweeps = amounts.mapIndexed { index, amount ->
            if (index in small) min else amount / freeAmount * freeSweep
        }
        val tooSmall = sweeps.indices.filterTo(mutableSetOf()) { it in small || sweeps[it] < min }
        if (tooSmall.size == small.size) return sweeps
        small = tooSmall
    }
}

/** Index of the slice at [angle], in degrees clockwise from the start of the first slice. */
internal fun sliceAt(angle: Double, sweeps: List<Double>): Int? {
    var end = 0.0
    sweeps.forEachIndexed { index, sweep ->
        end += sweep
        if (angle < end) return index
    }
    return sweeps.lastIndex.takeIf { it >= 0 }
}
