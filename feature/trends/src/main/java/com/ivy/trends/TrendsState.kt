package com.ivy.trends

import androidx.compose.runtime.Immutable
import com.ivy.ui.kit.model.KitPeriod
import java.math.RoundingMode
import java.time.YearMonth
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap

internal const val ShortestRange = 6
internal const val Year = 12

/** [months] is null for the whole history. */
enum class TrendsRange(val months: Int?) {
    SixMonths(ShortestRange),
    TwelveMonths(Year),
    All(null),
}

/** The sheets of the paper from the top one on. The order is the one of the rows and of `IvyWalletCtx.trendSheet`. */
enum class TrendsSheet { PerDay, Spending, Balance, Difference }

@Immutable
data class TrendsState(
    /** The one of the two sheets by days, and of the balance and the difference. */
    val period: KitPeriod,
    val startDay: Int,
    val sheet: TrendsSheet,
    val range: TrendsRange,
    val content: TrendsContent,
    /** The lines were drawn once since the app runs. */
    val isDrawn: Boolean,
    /** Of the period sheet. */
    val firstYear: Int,
    val monthlySpending: ImmutableMap<YearMonth, Double>,
)

@Immutable
sealed interface TrendsContent {
    data object Loading : TrendsContent
    data class Failed(val isOutOfMemory: Boolean) : TrendsContent
    data class Shown(val trends: Trends, val currency: String) : TrendsContent
}

sealed interface TrendsEvent {
    data class SelectPeriod(val period: KitPeriod) : TrendsEvent
    data class SelectSheet(val sheet: TrendsSheet) : TrendsEvent
    data object NextRange : TrendsEvent
    data class LoadSpending(val year: Int) : TrendsEvent
    data object Retry : TrendsEvent
    data object Drawn : TrendsEvent
}

/** The months that the two sheets by months show for one range. */
@Immutable
data class MonthWindow(
    val months: ImmutableList<MonthTrend>,
    /** The first one with history, the months before it have no line. */
    val first: Int,
    /** The month of the balance and of the difference. */
    val rest: Int,
    /** What was spent in a month that is over, null when the window has none. */
    val averageExpense: Double?,
    val averagedMonths: Int,
)

/**
 * The window ends at the current month, or at the chosen one when that is older than the window.
 * The average is of the months until the chosen one, without the current one.
 */
internal fun Trends.window(range: TrendsRange): MonthWindow {
    val current = months.lastIndex
    val size = range.months ?: (current - firstMonth + 1).coerceIn(ShortestRange, MaxMonths)
    val end = if (chosen > current - size) current else chosen
    val start = (end - size + 1).coerceAtLeast(0)
    val from = maxOf(start, firstMonth)
    val until = if (chosen == current) current else chosen + 1
    val averaged = if (from < until) months.subList(from, until) else emptyList()
    return MonthWindow(
        months = months.subList(start, start + size),
        first = (firstMonth - start).coerceIn(0, size - 1),
        rest = chosen - start,
        averageExpense = averaged.takeIf { it.isNotEmpty() }?.let { list ->
            list.sumOf { it.expense.toBigDecimal() }
                .divide(list.size.toBigDecimal(), decimals, RoundingMode.HALF_UP)
                .toDouble()
        },
        averagedMonths = averaged.size,
    )
}
