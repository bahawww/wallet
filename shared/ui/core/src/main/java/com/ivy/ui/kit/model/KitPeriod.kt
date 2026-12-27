package com.ivy.ui.kit.model

import androidx.compose.runtime.Immutable
import com.ivy.domain.money.DayRange
import com.ivy.domain.money.PeriodRules
import java.time.LocalDate
import java.time.YearMonth

/** `TimePeriod` of 2.0 for the kit (it can't see that one): `toKit(startDay)`, `toTimePeriod(startDay)` in legacy.ui.kit. */
@Immutable
sealed interface KitPeriod {
    /** [name] is the month that is SHOWN: with start day 25 December is 25 Nov to 24 Dec. */
    data class Month(val name: YearMonth) : KitPeriod
    data class Last(val n: Int, val unit: KitUnit) : KitPeriod

    /** One side can be null, not both. */
    data class Range(val from: LocalDate?, val to: LocalDate?) : KitPeriod
    data object All : KitPeriod
}

/** The table of 04b. [first] = the day of the first transaction. */
fun KitPeriod.days(startDay: Int, today: LocalDate, first: LocalDate?): DayRange {
    val rules = PeriodRules(startDay)
    val start = first ?: today
    return when (this) {
        is KitPeriod.Month -> rules.range(name)
        is KitPeriod.Last -> when (unit) {
            KitUnit.Day -> rules.lastDays(n, today)
            KitUnit.Week -> rules.lastWeeks(n, today)
            KitUnit.Month -> rules.lastMonths(n, today)
            KitUnit.Year -> rules.lastMonths(n * MonthsInYear, today)
        }
        is KitPeriod.Range -> DayRange(from ?: start, to ?: today)
        KitPeriod.All -> DayRange(start, today)
    }
}

private const val MonthsInYear = 12
