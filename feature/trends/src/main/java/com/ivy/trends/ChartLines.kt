package com.ivy.trends

import com.ivy.ui.chart.ChartPoint
import com.ivy.ui.chart.softDays
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * Turns amounts into places of a chart, from 0 at its bottom to 1 at its top. The bottom is zero, or
 * the lowest amount when that is below zero.
 */
internal class HeightScale(amounts: List<Double>) {
    private val low = minOf(0.0, amounts.minOrNull() ?: 0.0)
    private val range = maxOf(0.0, amounts.maxOrNull() ?: 0.0) - low

    fun heightOf(amount: Double): Float = if (range == 0.0) 0f else ((amount - low) / range).toFloat()
}

/** The points of [amounts] in a chart that has room for [count] of them. */
internal fun HeightScale.lineOf(amounts: List<Double>, count: Int = amounts.size): ImmutableList<ChartPoint> =
    amounts.mapIndexed { index, amount -> ChartPoint(placeOf(index, count), heightOf(amount)) }.toImmutableList()

/** Where the point at [index] is, from 0 at the start to 1 at the end. */
internal fun placeOf(index: Int, count: Int): Float = if (count < 2) 0f else index / (count - 1f)

/** The point of [count] that is the closest to a finger at [x]. The [sides] are a part of the width without points. */
internal fun indexAt(x: Float, count: Int, sides: Float = 0f): Int {
    val inside = if (sides < MaxSides) (x - sides) / (1 - 2 * sides) else x
    return (inside * (count - 1)).roundToInt().coerceIn(0, (count - 1).coerceAtLeast(0))
}

/** The days are drawn softly, so that one large expense is a hill and not a needle. */
internal fun Spending.toChart(): SpendingChart {
    val soft = softDays(days.map { it.amount })
    val scale = HeightScale(soft + average)
    return SpendingChart(
        spending = this,
        line = scale.lineOf(soft, count),
        averageHeight = scale.heightOf(average).takeIf { average != 0.0 }
    )
}

/** The last months of [range]. The months before the first transaction are only there to fill it. */
internal fun History.toChart(range: TrendsRange, hideIncome: Boolean): MonthsChart {
    val first = firstWithData ?: months.lastIndex
    val shown = months.takeLast(range.months ?: (months.size - first).coerceAtLeast(ShortestRange))
    val balances = HeightScale(shown.map { it.balance })
    // Both lines have one scale, and hidden income must not be told by the height of the other line
    val flows = HeightScale(shown.map { it.expense } + if (hideIncome) emptyList() else shown.map { it.income })
    // The current month is not over, so it would lower the average
    val over = months.drop(maxOf(first, months.size - shown.size)).dropLast(1)
    return MonthsChart(
        months = shown.toImmutableList(),
        balance = balances.lineOf(shown.map { it.balance }),
        expenses = flows.lineOf(shown.map { it.expense }),
        income = if (hideIncome) null else flows.lineOf(shown.map { it.income }),
        averageExpense = over.takeIf { it.isNotEmpty() }?.map { it.expense }?.average()
    )
}

/**
 * Names stand at every how many months, counted from the last one. A year or less has a fixed look, and
 * more months get as many names of the width [name] as fit when the months are [distance] apart.
 */
internal fun nameStep(count: Int, distance: Float, name: Float): Int {
    val least = if (count < FewMonths) 1 else 2
    return NameSteps.firstOrNull { it >= least && it * distance >= name } ?: NameSteps.last()
}

/** With so few months every one has its name. */
private const val FewMonths = 8

/** Parts of a year, and then whole years. */
private val NameSteps = listOf(1, 2, 3, 4, 6, 12, 24, 36, 60)
private const val MaxSides = 0.5f
