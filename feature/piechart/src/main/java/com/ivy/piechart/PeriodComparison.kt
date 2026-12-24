package com.ivy.piechart

import androidx.compose.runtime.Immutable
import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.model.CategoryId
import com.ivy.legacy.data.model.FromToTimeRange
import com.ivy.legacy.data.model.Month
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.utils.atEndOfDay
import com.ivy.piechart.action.PieChartAct
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.toImmutableMap

private const val SameBelowPercent = 0.5
private const val MaxPercent = 999
private const val Hundred = 100

/** What the shown period is compared with. */
@Immutable
data class ComparisonRange(
    val monthValue: Int,
    /** The shown month is still running, so only the same days of the month before count. */
    val sameDays: Boolean,
    val range: FromToTimeRange,
)

sealed interface AmountChange {
    data object New : AmountChange
    data object Same : AmountChange
    data class Up(val percent: Int) : AmountChange {
        val moreThanTenfold: Boolean get() = percent > MaxPercent
    }

    data class Down(val percent: Int) : AmountChange
}

@Immutable
data class Comparison(
    val total: AmountChange,
    val difference: Double,
    val categories: ImmutableMap<CategoryId?, AmountChange>,
)

/** [result] is null while the month before is loading. */
@Immutable
data class ComparisonState(
    val range: ComparisonRange,
    val monthName: String,
    val result: Comparison?,
)

/** Null when there is nothing to compare: not a month, or a month that has not started. */
internal fun comparisonRange(
    period: TimePeriod,
    startDayOfMonth: Int,
    today: LocalDate,
    timeConverter: TimeConverter,
    timeProvider: TimeProvider,
): ComparisonRange? = with(timeConverter) {
    val month = period.month ?: return null
    val shown = YearMonth.of(period.year ?: today.year, month.monthValue)
    val previous = shown.minusMonths(1)
    fun rangeOf(yearMonth: YearMonth) = TimePeriod(
        month = Month(yearMonth.monthValue, ""),
        year = yearMonth.year
    ).toRange(startDayOfMonth, timeConverter, timeProvider)

    val current = rangeOf(shown)
    if (today < current.from().toLocalDate()) return null
    val running = today <= current.to().toLocalDate()
    val full = rangeOf(previous)
    val to = if (running) {
        today.minusMonths(1)
            .coerceIn(full.from().toLocalDate(), full.to().toLocalDate())
            .atEndOfDay()
            .toUTC()
    } else {
        full.to()
    }
    ComparisonRange(
        monthValue = previous.monthValue,
        sameDays = running,
        range = FromToTimeRange(from = full.from(), to = to)
    )
}

internal fun amountChange(current: Double, previous: Double): AmountChange {
    if (previous == 0.0) return if (current == 0.0) AmountChange.Same else AmountChange.New
    val percent = (current - previous) / abs(previous) * Hundred
    return when {
        abs(percent) < SameBelowPercent -> AmountChange.Same
        percent > 0 -> AmountChange.Up(percent.roundToInt())
        else -> AmountChange.Down(abs(percent).roundToInt())
    }
}

internal fun compare(current: PieChartAct.Output, previous: PieChartAct.Output): Comparison {
    val before = previous.categoryAmounts.associate { it.category?.id to it.amount }
    return Comparison(
        total = amountChange(current.totalAmount, previous.totalAmount),
        difference = abs(current.totalAmount - previous.totalAmount),
        categories = current.categoryAmounts.associate {
            it.category?.id to amountChange(it.amount, before[it.category?.id] ?: 0.0)
        }.toImmutableMap()
    )
}
