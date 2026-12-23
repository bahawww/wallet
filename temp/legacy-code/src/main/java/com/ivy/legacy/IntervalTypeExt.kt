package com.ivy.legacy

import com.ivy.base.legacy.stringRes
import com.ivy.data.model.IntervalType
import com.ivy.ui.R
import java.time.Instant
import java.time.ZoneId

fun IntervalType.forDisplay(intervalN: Int): String {
    val plural = intervalN > 1 || intervalN == 0
    return when (this) {
        IntervalType.DAY -> if (plural) stringRes(R.string.days) else stringRes(R.string.day)
        IntervalType.WEEK -> if (plural) stringRes(R.string.weeks) else stringRes(R.string.week)
        IntervalType.MONTH -> if (plural) stringRes(R.string.months) else stringRes(R.string.month)
        IntervalType.YEAR -> if (plural) stringRes(R.string.years) else stringRes(R.string.year)
    }
}

@Suppress("MagicNumber")
fun IntervalType.incrementDate(date: Instant, intervalN: Long, zone: ZoneId): Instant {
    val local = date.atZone(zone)
    return when (this) {
        IntervalType.DAY -> local.plusDays(intervalN)
        IntervalType.WEEK -> local.plusWeeks(intervalN)
        IntervalType.MONTH -> local.plusMonths(intervalN)
        IntervalType.YEAR -> local.plusYears(intervalN)
    }.toInstant()
}
