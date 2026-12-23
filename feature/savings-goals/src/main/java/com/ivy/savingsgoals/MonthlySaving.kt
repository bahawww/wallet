package com.ivy.savingsgoals

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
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
    if (rest.signum() <= 0 || deadline < today) return null

    val whole = ChronoUnit.MONTHS.between(today, deadline)
    // A month that is not full counts, and on the last day there is still one
    val months = if (today.plusMonths(whole) < deadline) whole + 1 else whole.coerceAtLeast(1)
    return rest.divide(months.toBigDecimal(), decimals, RoundingMode.CEILING)
}
