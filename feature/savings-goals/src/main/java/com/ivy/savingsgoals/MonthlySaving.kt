package com.ivy.savingsgoals

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** What to put aside each month. Null when the goal is reached or its deadline has passed. */
internal fun monthlySaving(
    target: BigDecimal,
    saved: BigDecimal,
    deadline: LocalDate,
    today: LocalDate,
    decimals: Int = 0,
): BigDecimal? {
    val rest = target - saved
    // Months of the calendar, the day does not count
    val months = ChronoUnit.MONTHS.between(YearMonth.from(today), YearMonth.from(deadline))
    if (rest.signum() <= 0 || months < 0) return null

    return rest.divide(months.coerceAtLeast(1).toBigDecimal(), decimals, RoundingMode.CEILING)
}
