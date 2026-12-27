package com.ivy.legacy.data.model

import androidx.compose.runtime.Immutable
import com.ivy.data.model.IntervalType
import com.ivy.domain.money.DayRange
import com.ivy.domain.money.PeriodRules
import com.ivy.legacy.forDisplay
import java.time.LocalDate

private const val MonthsInYear = 12

@Suppress("DataClassFunctions")
@Immutable
data class LastNTimeRange(
    val periodN: Int,
    val periodType: IntervalType,
) {
    /** The days until [today], today included. Weeks have seven days, a year is 12 months. */
    fun days(startDayOfMonth: Int, today: LocalDate): DayRange =
        with(PeriodRules(startDayOfMonth)) {
            when (periodType) {
                IntervalType.DAY -> lastDays(periodN, today)
                IntervalType.WEEK -> lastWeeks(periodN, today)
                IntervalType.MONTH -> lastMonths(periodN, today)
                IntervalType.YEAR -> lastMonths(periodN * MonthsInYear, today)
            }
        }

    fun forDisplay(): String =
        "$periodN ${periodType.forDisplay(periodN)}"
}
