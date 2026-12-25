package com.ivy.home

import androidx.compose.runtime.Immutable
import com.ivy.data.model.Expense
import com.ivy.data.model.Transaction
import com.ivy.ui.chart.ChartPoint
import com.ivy.ui.chart.softTotal
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** What is spent until the end of [date], and what is usual until then. In the base currency. */
@Immutable
data class SpendingPoint(
    val date: LocalDate,
    val total: Double,
    /** Null when there is nothing to compare with */
    val usual: Double?,
)

/** The spending of the period that Home shows, ready for its chart. */
@Immutable
data class Spending(
    val from: LocalDate,
    /** The last day of the period, so it can be after [today]. */
    val to: LocalDate,
    val today: LocalDate,
    /** What can be read. Empty while all of the period is still to come. */
    val points: ImmutableList<SpendingPoint>,
    /** The place of each of the [points]. The line is smoother than the amounts. */
    val line: ImmutableList<ChartPoint>,
    /** The usual pace of the whole period. Empty when there is nothing to compare with. */
    val usualLine: ImmutableList<ChartPoint>,
    /** What is shown while nobody reads the chart */
    val latest: SpendingPoint,
) {
    /** The point that is the closest to [x], from the start (0) to the end (1) of the period. */
    fun indexAt(x: Float): Int? = line.indices.minByOrNull { abs(line[it].x - x) }
}

/** The expenses per day in the base currency. Without a rate in [rates] an amount counts as zero. */
internal fun List<Transaction>.spentPerDay(
    currencyOfAccount: Map<UUID, String>,
    rates: Map<String, Double>,
    dateOf: (Instant) -> LocalDate,
): Map<LocalDate, Double> {
    val days = HashMap<LocalDate, Double>()
    for (transaction in this) {
        if (transaction !is Expense || !transaction.settled) continue
        val currency = currencyOfAccount[transaction.account.value] ?: continue
        val amount = transaction.value.amount.value * (rates[currency] ?: 0.0)
        days.merge(dateOf(transaction.time), amount, Double::plus)
    }
    return days
}

/**
 * The average of the totals of earlier months, from old to new. The months before the first expense
 * were not recorded, so they would make the usual spending too low. Null without any expense.
 */
internal fun averageOfMonths(totals: List<Double>): Double? =
    totals.dropWhile { it <= 0.0 }.takeIf { it.isNotEmpty() }?.average()

/**
 * The spending from [from] to [to]. [average] is what such a period costs usually, and [planned] is
 * known to come until its end: the line gets room for both, so it never leaves the chart.
 */
@Suppress("LongParameterList")
internal fun spendingOf(
    from: LocalDate,
    to: LocalDate,
    today: LocalDate,
    spentPerDay: Map<LocalDate, Double>,
    average: Double?,
    planned: Double,
    currency: String,
): Spending {
    val length = daysBetween(from, to) + 1
    val inPeriod = spentPerDay.filterKeys { it in from..to }
    val shownDays = when {
        today in from..to -> daysBetween(from, today) + 1
        // Also a later period can have expenses, but there is nothing to see in one without any
        today < from && inPeriod.isEmpty() -> 0
        else -> length
    }
    val step = (length + MaxPoints - 1) / MaxPoints
    val lastDays = (step..shownDays step step).toList()
        .let { if (shownDays % step == 0) it else it + shownDays }

    fun usualUntil(day: Int, average: Double) = average * (day / length.toDouble()).pow(UsualCurve)
    fun roundedUsual(day: Int): Double? = average?.let { roundUsual(usualUntil(day, it), it, currency) }
    fun placeOf(day: Int): Float = if (length == 1) 1f else (day - 1) / (length - 1f)

    val totals = runningTotals(from, shownDays, inPeriod)
    val points = lastDays.map { day ->
        SpendingPoint(
            date = from.plusDays(day - 1L),
            total = totals[day - 1],
            usual = roundedUsual(day)
        )
    }
    val highest = maxOf(average ?: 0.0, (points.lastOrNull()?.total ?: 0.0) + planned)
    fun heightOf(amount: Double): Float = if (highest > 0.0) (amount / highest).toFloat() else 0f

    return Spending(
        from = from,
        to = to,
        today = today,
        points = points.toImmutableList(),
        line = softTotal(points.map { it.total })
            .mapIndexed { index, amount -> ChartPoint(placeOf(lastDays[index]), heightOf(amount)) }
            .toImmutableList(),
        usualLine = if (average == null) {
            persistentListOf()
        } else {
            (1..length).map { ChartPoint(placeOf(it), heightOf(usualUntil(it, average))) }.toImmutableList()
        },
        latest = points.lastOrNull() ?: SpendingPoint(
            date = to,
            total = 0.0,
            usual = roundedUsual(length)
        )
    )
}

private fun runningTotals(from: LocalDate, days: Int, spentPerDay: Map<LocalDate, Double>): List<Double> {
    var total = 0.0
    return List(days) { day ->
        total += spentPerDay[from.plusDays(day.toLong())] ?: 0.0
        total
    }
}

/** What is usual is no exact amount, so it does not look like one: only its first digits are kept. */
internal fun roundUsual(amount: Double, average: Double, currency: String): Double {
    if (average <= 0.0) return 0.0
    val size = floor(log10(average)).toInt()
    // People do not count less than ten thousand rupiah
    val zeros = if (currency == Rupiah) minOf(size - 1, RupiahZeros) else size - 2
    return BigDecimal(amount).setScale(-zeros, RoundingMode.HALF_UP).toDouble()
}

private fun daysBetween(from: LocalDate, to: LocalDate): Int = ChronoUnit.DAYS.between(from, to).toInt()

/** A longer period has more than one day in a point of its line. */
internal const val MaxPoints = 92

// Much of a month is spent in its first days, on what has to be paid
private const val UsualCurve = 0.42

private const val Rupiah = "IDR"
private const val RupiahZeros = 4
