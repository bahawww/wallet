package com.ivy.legacy.utils

import com.ivy.base.legacy.stringRes
import com.ivy.base.time.INSTANT_MAX_SAFE
import com.ivy.base.time.INSTANT_MIN_SAFE
import com.ivy.base.time.TimeConverter
import com.ivy.frp.Total
import com.ivy.ui.R
import com.ivy.ui.time.inLocalOrder
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

@Deprecated("Use the TimeProvider interface via DI")
fun timeNowLocal(): LocalDateTime = LocalDateTime.now()

@Deprecated("Use the TimeProvider interface via DI")
fun dateNowLocal(): LocalDate = LocalDate.now()

@Deprecated("Use the TimeProvider interface via DI")
@Total
fun timeNowUTC(): LocalDateTime = LocalDateTime.now(ZoneOffset.UTC)

fun LocalDateTime.toEpochSeconds() = this.toEpochSecond(ZoneOffset.UTC)

fun LocalDateTime.millis() = this.toInstant(ZoneOffset.UTC).toEpochMilli()

/** Formats a date-time that is already in the local time zone. */
fun LocalDateTime.formatNicely(): String {
    val date = this.toLocalDate()
    val today = dateNowLocal()
    val dayAndMonth = date.formatLocal("MMM d")

    return when {
        date == today -> stringRes(R.string.today_date, dayAndMonth)
        date == today.minusDays(1) -> stringRes(R.string.yesterday_date, dayAndMonth)
        date == today.plusDays(1) -> stringRes(R.string.tomorrow_date, dayAndMonth)
        date.year == today.year -> date.formatLocal("EEE, MMM d")
        else -> date.formatLocal("MMM d, yyyy")
    }
}

fun LocalDateTime.getISOFormattedDateTime(): String = this.formatLocal("yyyyMMdd-HHmm")

@Deprecated("Use the TimeConverter interface via DI")
fun LocalDate.formatDateOnly(): String = this.formatLocal("MMM d", ZoneOffset.systemDefault())

@Deprecated("Use the TimeConverter interface via DI")
fun LocalDate.formatDateOnlyWithYear(): String =
    this.formatLocal("MMM d, yyyy", ZoneOffset.systemDefault())

@Deprecated("Use the TimeConverter interface via DI")
fun LocalDate.formatDateWeekDayLong(): String =
    this.formatLocal("EEEE, MMM d", ZoneOffset.systemDefault())

@Deprecated("Use the TimeConverter interface via DI")
fun LocalDate.formatNicely(
    pattern: String = "EEE, MMM d",
    patternNoWeekDay: String = "MMM d",
    zone: ZoneId = ZoneOffset.systemDefault()
): String {
    val closeDay = closeDay()
    return if (closeDay != null) {
        "$closeDay, ${this.formatLocal(patternNoWeekDay, zone)}"
    } else {
        this.formatLocal(
            pattern,
            zone
        )
    }
}

fun LocalDate.closeDay(): String? {
    val today = dateNowLocal()
    return when (this) {
        today -> {
            stringRes(R.string.today)
        }

        today.minusDays(1) -> {
            stringRes(R.string.yesterday)
        }

        today.plusDays(1) -> {
            stringRes(R.string.tomorrow)
        }

        else -> {
            null
        }
    }
}

// Reading a pattern costs more than its use, and every day in a list needs two
private val localFormatters = ConcurrentHashMap<Pair<String, Locale>, DateTimeFormatter>()

private fun localFormatter(pattern: String): DateTimeFormatter {
    val locale = Locale.getDefault()
    return localFormatters.getOrPut(pattern to locale) {
        DateTimeFormatter.ofPattern(pattern.inLocalOrder(locale)).withLocale(locale)
    }
}

fun LocalDateTime.formatLocal(
    pattern: String = "dd MMM yyyy, HH:mm",
    zone: ZoneId = ZoneOffset.systemDefault()
): String {
    val localDateTime = this.convertUTCtoLocal(zone)
    return localDateTime.atZone(zone).format(
        localFormatter(pattern).withZone(zone) // this is if you want to display the Zone in the pattern
    )
}

fun LocalDateTime.format(
    pattern: String
): String {
    return this.format(
        DateTimeFormatter.ofPattern(pattern)
    )
}

@Deprecated("Use the TimeConverter interface via DI")
fun LocalDateTime.convertUTCtoLocal(zone: ZoneId = ZoneOffset.systemDefault()): LocalDateTime {
    return this.convertUTCto(zone)
}

@Deprecated("Use the TimeConverter interface via DI")
fun LocalDateTime.convertUTCto(zone: ZoneId): LocalDateTime {
    return plusSeconds(atZone(zone).offset.totalSeconds.toLong())
}

fun LocalDate.formatLocal(
    pattern: String = "dd MMM yyyy",
    zone: ZoneId = ZoneOffset.systemDefault()
): String {
    return this.format(
        localFormatter(pattern).withZone(zone) // this is if you want to display the Zone in the pattern
    )
}

fun startOfMonth(date: LocalDate, timeConverter: TimeConverter): Instant {
    val startOfMonthLocal = date.withDayOfMonth(1).atStartOfDay()
    return with(timeConverter) { startOfMonthLocal.toUTC() }
}

fun endOfMonth(date: LocalDate, timeConverter: TimeConverter): Instant {
    val endOfMonthLocal = date.withDayOfMonth(date.lengthOfMonth()).atTime(LocalTime.MAX)
    return with(timeConverter) { endOfMonthLocal.toUTC() }
}

fun LocalDate.atEndOfDay(): LocalDateTime =
    this.atTime(LocalTime.MAX)

fun ivyMinTime(): Instant = INSTANT_MIN_SAFE

fun ivyMaxTime(): Instant = INSTANT_MAX_SAFE

fun LocalDate.withDayOfMonthSafe(targetDayOfMonth: Int): LocalDate {
    val maxDayOfMonth = this.lengthOfMonth()
    return this.withDayOfMonth(
        if (targetDayOfMonth > maxDayOfMonth) maxDayOfMonth else targetDayOfMonth
    )
}
