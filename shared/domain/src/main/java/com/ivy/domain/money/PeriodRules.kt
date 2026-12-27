package com.ivy.domain.money

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** First and last day, both included. */
@Suppress("DataClassFunctions")
data class DayRange(val from: LocalDate, val to: LocalDate) {
    val days: Int get() = ChronoUnit.DAYS.between(from, to).toInt() + 1
    operator fun contains(day: LocalDate): Boolean = day in from..to
}

/**
 * The months of a user who starts them on [startDay]. A [YearMonth] here is always the name that is
 * shown: the month with the most days. `TimePeriod` stores the month in which the period starts.
 */
class PeriodRules(private val startDay: Int) {
    private val startsBefore = startDay > LastDayOfOwnName

    fun range(month: YearMonth): DayRange =
        DayRange(startIn(stored(month)), startIn(stored(month).plusMonths(1)).minusDays(1))

    fun monthOf(day: LocalDate): YearMonth {
        val calendar = YearMonth.from(day)
        return shown(if (day >= startIn(calendar)) calendar else calendar.minusMonths(1))
    }

    /** From `TimePeriod` to the name that is shown. */
    fun shown(stored: YearMonth): YearMonth = if (startsBefore) stored.plusMonths(1) else stored

    /** From the name that is shown to `TimePeriod`. */
    fun stored(shown: YearMonth): YearMonth = if (startsBefore) shown.minusMonths(1) else shown

    fun lastDays(n: Int, today: LocalDate): DayRange = DayRange(today.minusDays(n - 1L), today)

    fun lastWeeks(n: Int, today: LocalDate): DayRange = lastDays(n * DaysInWeek, today)

    /** The current month and the n - 1 before it. A year is 12 months. */
    fun lastMonths(n: Int, today: LocalDate): DayRange =
        DayRange(range(monthOf(today).minusMonths(n - 1L)).from, today)

    /** What [month] is compared with: the month before it, until the same day while it still runs. */
    fun comparison(month: YearMonth, today: LocalDate): DayRange? {
        val current = range(month)
        val before = range(month.minusMonths(1))
        return when {
            today < current.from -> null
            today > current.to -> before
            else -> {
                val passed = ChronoUnit.DAYS.between(current.from, today)
                DayRange(before.from, minOf(before.to, before.from.plusDays(passed)))
            }
        }
    }

    private fun startIn(month: YearMonth): LocalDate = month.atDay(minOf(startDay, month.lengthOfMonth()))

    private companion object {
        const val LastDayOfOwnName = 15
        const val DaysInWeek = 7
    }
}
