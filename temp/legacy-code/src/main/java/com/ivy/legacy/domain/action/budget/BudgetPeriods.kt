package com.ivy.legacy.domain.action.budget

import com.ivy.data.model.IntervalType
import com.ivy.legacy.datamodel.Budget
import com.ivy.legacy.utils.withDayOfMonthSafe
import java.math.BigDecimal
import java.math.MathContext
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** The first days of the budget periods. A budget that is not weekly is monthly. */
class BudgetCalendar(
    private val startDayOfMonth: Int,
    private val firstDayOfWeek: DayOfWeek,
) {
    /** The first day of the period that [day] is in. */
    fun start(day: LocalDate, period: IntervalType): LocalDate {
        if (period == IntervalType.WEEK) {
            return day.with(TemporalAdjusters.previousOrSame(firstDayOfWeek))
        }
        val thisMonth = day.withDayOfMonthSafe(startDayOfMonth)
        return if (day < thisMonth) {
            day.minusMonths(1).withDayOfMonthSafe(startDayOfMonth)
        } else {
            thisMonth
        }
    }

    /** The first day of the period after the one that [day] is in. */
    fun next(day: LocalDate, period: IntervalType): LocalDate {
        val start = start(day, period)
        return if (period == IntervalType.WEEK) {
            start.plusWeeks(1)
        } else {
            start.plusMonths(1).withDayOfMonthSafe(startDayOfMonth)
        }
    }
}

/** The days from [start] until the day before [end]. The [limit] includes what is [carried] into them. */
data class BudgetPeriod(
    val start: LocalDate,
    val end: LocalDate,
    val limit: Double,
    val carried: Double,
)

/** The day from which the rest is carried over. Null when it is off, or not started yet. */
private fun Budget.carriedSince(today: LocalDate): LocalDate? =
    rolloverSince?.let(LocalDate::ofEpochDay)?.takeIf { it <= today }

/** The first day that matters for the [currentPeriod]. */
internal fun Budget.firstCountedDay(today: LocalDate, calendar: BudgetCalendar): LocalDate =
    carriedSince(today) ?: calendar.start(today, period)

/**
 * The period of [today] with what is carried into it: after each finished period the rest of it,
 * or nothing when it was overspent.
 *
 * [Budget.rolloverSince] can be in the middle of a period after the start of the month or of the
 * week was changed. That period then counts from that day, with the part of the amount for the days
 * that are left. What came before is already in [Budget.rolloverBase].
 */
internal fun Budget.currentPeriod(
    today: LocalDate,
    calendar: BudgetCalendar,
    spent: (from: LocalDate, until: LocalDate) -> BigDecimal,
): BudgetPeriod {
    var start = firstCountedDay(today, calendar)
    var end = calendar.next(start, period)
    if (carriedSince(today) == null) return BudgetPeriod(start, end, limit = amount, carried = 0.0)

    var carried = rolloverBase.toBigDecimal()
    while (end <= today) {
        val rest = carried + amountFor(start, end, calendar) - spent(start, end)
        carried = rest.max(BigDecimal.ZERO)
        start = end
        end = calendar.next(start, period)
    }
    return BudgetPeriod(
        start = start,
        end = end,
        limit = (carried + amountFor(start, end, calendar)).toDouble(),
        carried = carried.toDouble(),
    )
}

private fun Budget.amountFor(start: LocalDate, end: LocalDate, calendar: BudgetCalendar): BigDecimal {
    val whole = amount.toBigDecimal()
    val wholeStart = calendar.start(start, period)
    if (start == wholeStart) return whole

    val days = ChronoUnit.DAYS.between(start, end).toBigDecimal()
    val wholeDays = ChronoUnit.DAYS.between(wholeStart, end).toBigDecimal()
    return (whole * days).divide(wholeDays, MathContext.DECIMAL64)
}
