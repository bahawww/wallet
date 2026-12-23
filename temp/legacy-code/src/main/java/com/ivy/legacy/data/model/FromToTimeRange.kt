package com.ivy.legacy.data.model

import androidx.compose.runtime.Immutable
import com.ivy.base.legacy.Transaction
import com.ivy.base.legacy.stringRes
import com.ivy.base.time.TimeProvider
import com.ivy.legacy.utils.dateNowLocal
import com.ivy.legacy.utils.ivyMaxTime
import com.ivy.legacy.utils.ivyMinTime
import com.ivy.ui.R
import com.ivy.ui.time.TimeFormatter
import com.ivy.wallet.domain.pure.data.ClosedTimeRange
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

@Suppress("DataClassFunctions")
@Immutable
data class FromToTimeRange(
    val from: Instant?,
    val to: Instant?,
) {
    fun from(): Instant =
        from ?: ivyMinTime()

    fun to(): Instant =
        to ?: ivyMaxTime()

    fun upcomingFrom(
        timeProvider: TimeProvider
    ): Instant {
        val startOfDayNowUTC = startOfToday(timeProvider)
        return if (includes(startOfDayNowUTC)) startOfDayNowUTC else from()
    }

    fun overdueTo(
        timeProvider: TimeProvider
    ): Instant {
        val startOfDayNowUTC = startOfToday(timeProvider)
        return if (includes(startOfDayNowUTC)) startOfDayNowUTC else to()
    }

    fun includes(dateTime: Instant): Boolean =
        !dateTime.isBefore(from()) && !dateTime.isAfter(to())

    fun toDisplay(
        timeFormatter: TimeFormatter
    ): String = with(timeFormatter) {
        val style = TimeFormatter.Style.DateOnly(includeWeekDay = false)
        when {
            from != null && to != null -> {
                "${from.formatLocal(style)} - ${to.formatLocal(style)}"
            }

            from != null && to == null -> {
                stringRes(R.string.from_date, from.formatLocal(style))
            }

            from == null && to != null -> {
                stringRes(R.string.to_date, to.formatLocal(style))
            }

            else -> stringRes(R.string.all_time)
        }
    }

    fun toDisplay(
        timeFormatter: TimeFormatter,
        timeProvider: TimeProvider
    ): String = if (isAllTime(timeProvider)) {
        stringRes(R.string.all_time)
    } else {
        toDisplay(timeFormatter)
    }

    /** No start, and an end that is not later than the one that [allTime] sets. */
    fun isAllTime(timeProvider: TimeProvider): Boolean {
        val now = timeProvider.utcNow()
        return from == null && to != null && to.isAfter(now) && !to.isAfter(now.plus(AllTimeMargin))
    }

    companion object {
        private val AllTimeMargin = Duration.ofDays(1)

        fun allTime(timeProvider: TimeProvider) = FromToTimeRange(
            from = null,
            to = timeProvider.utcNow().plus(AllTimeMargin)
        )
    }
}

@Deprecated("Uses legacy Transaction")
fun Iterable<Transaction>.filterUpcomingLegacy(
    timeProvider: TimeProvider,
): List<Transaction> {
    val todayStartOfDayUtc = startOfToday(timeProvider)
    return filter {
        // make sure that it's in the future
        it.dueDate != null && !it.dueDate!!.isBefore(todayStartOfDayUtc)
    }
}

fun Iterable<com.ivy.data.model.Transaction>.filterUpcoming(): List<com.ivy.data.model.Transaction> {
    val todayStartOfDayUTC = dateNowLocal().atStartOfDay(ZoneId.systemDefault()).toInstant()

    return filter {
        // make sure that it's in the future
        !it.settled && !it.time.isBefore(todayStartOfDayUTC)
    }
}

@Deprecated("Uses legacy Transaction")
fun Iterable<Transaction>.filterOverdueLegacy(
    timeProvider: TimeProvider,
): List<Transaction> {
    val todayStartOfDayUTC = startOfToday(timeProvider)
    return filter {
        // make sure that it's in the past
        it.dueDate != null && it.dueDate!!.isBefore(todayStartOfDayUTC)
    }
}

private fun startOfToday(timeProvider: TimeProvider): Instant =
    timeProvider.localDateNow().atStartOfDay(timeProvider.getZoneId()).toInstant()

fun Iterable<com.ivy.data.model.Transaction>.filterOverdue(): List<com.ivy.data.model.Transaction> {
    val todayStartOfDayUTC = dateNowLocal().atStartOfDay(ZoneId.systemDefault()).toInstant()

    return filter {
        // make sure that it's in the past
        !it.settled && it.time.isBefore(todayStartOfDayUTC)
    }
}

fun FromToTimeRange.toCloseTimeRangeUnsafe(): ClosedTimeRange {
    return ClosedTimeRange(
        from = from(),
        to = to()
    )
}

fun FromToTimeRange.toCloseTimeRange(): ClosedTimeRange {
    return ClosedTimeRange(
        from = from ?: ivyMinTime(),
        to = to ?: ivyMaxTime()
    )
}

fun FromToTimeRange.toUTCCloseTimeRange(): ClosedTimeRange {
    return ClosedTimeRange(
        from = from ?: ivyMinTime(),
        to = to ?: ivyMaxTime()
    )
}
