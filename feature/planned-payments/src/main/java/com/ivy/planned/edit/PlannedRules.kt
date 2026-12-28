package com.ivy.planned.edit

import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.data.model.IntervalType
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.PositiveDouble
import com.ivy.domain.money.MoneyContext
import com.ivy.domain.money.currencyDecimals
import com.ivy.legacy.datamodel.PlannedPaymentRule
import com.ivy.legacy.ui.kit.type
import com.ivy.ui.kit.kitIconOf
import com.ivy.ui.kit.model.KitInterval
import com.ivy.ui.kit.model.KitUnit
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.util.UUID

/** The account of a new subscription while there is none. */
internal val NoAccount = UUID(0, 0)

private const val DefaultDay = 28
private const val MonthsAhead = 24L
private const val DaysInYear = 365.0
private const val WeeksInYear = 52.0
private const val MonthsInYear = 12.0
private val StartTime: LocalTime = LocalTime.NOON
private const val DefaultIcon = "kit_cat_hiburan"

/** The 28th of this month, after it of the next one. */
internal fun defaultStart(today: LocalDate): LocalDate =
    if (today.dayOfMonth > DefaultDay) {
        today.plusMonths(1).withDayOfMonth(DefaultDay)
    } else {
        today.withDayOfMonth(DefaultDay)
    }

/** The day [date] at the time of day of [old], a new one at noon. */
internal fun startAt(date: LocalDate, old: Instant?, zone: ZoneId): Instant {
    val time = old?.atZone(zone)?.toLocalTime() ?: StartTime
    return LocalDateTime.of(date, time).atZone(zone).toInstant()
}

/** A monthly or yearly bill that is paid for this month cannot come again in it. */
internal fun minDate(today: LocalDate, every: KitInterval?, isPaidThisMonth: Boolean): LocalDate {
    val month = YearMonth.from(today)
    val isLong = every?.unit == KitUnit.Month || every?.unit == KitUnit.Year
    return if (isLong && isPaidThisMonth) month.plusMonths(1).atDay(1) else month.atDay(1)
}

internal fun maxDate(today: LocalDate): LocalDate = YearMonth.from(today).plusMonths(MonthsAhead).atEndOfMonth()

/** What a year of [amount] every [every] costs. */
internal fun yearly(amount: Double, every: KitInterval): Double {
    val perYear = when (every.type()) {
        IntervalType.DAY -> DaysInYear
        IntervalType.WEEK -> WeeksInYear
        IntervalType.MONTH -> MonthsInYear
        IntervalType.YEAR -> 1.0
    }
    return amount * perYear / every.n
}

/** As many decimals as [currency] has, the others are dropped. */
internal fun cut(amount: Double, currency: String): Double =
    BigDecimal.valueOf(amount).setScale(currencyDecimals(currency), RoundingMode.DOWN).toDouble()

/** In the currency of the app, with its decimals. Null without a rate. */
internal fun MoneyContext.inBase(amount: Double, from: AssetCode): Double? {
    val value = valueOf(amount, from) ?: return null
    return toBase(value)?.setScale(decimals, RoundingMode.HALF_UP)?.toDouble()
}

/** At the rate of today, with the decimals of [to]. The same currency keeps the number. Null without a rate. */
internal fun MoneyContext.convert(amount: Double, from: AssetCode, to: AssetCode): Double? {
    if (from == to) return amount
    val inBase = valueOf(amount, from)?.let(toBase)
    val one = valueOf(1.0, to)?.let(toBase)
    return if (inBase == null || one == null) {
        null
    } else {
        inBase.divide(one, MathContext.DECIMAL64)
            .setScale(currencyDecimals(to.code), RoundingMode.HALF_UP)
            .toDouble()
    }
}

private fun valueOf(amount: Double, asset: AssetCode): PositiveValue? =
    PositiveDouble.from(amount).getOrNull()?.let { PositiveValue(it, asset) }

/** Of a new payment: for expenses the first with the film icon, else the first one. */
internal fun defaultCategory(categories: List<Category>, type: TransactionType): UUID? {
    val film = categories.firstOrNull { kitIconOf(it.icon?.id)?.id == DefaultIcon }
        .takeIf { type == TransactionType.EXPENSE }
    return (film ?: categories.firstOrNull())?.id?.value
}

/** The same rule with another interval, [every] null = once. */
internal fun PlannedPaymentRule.repeating(every: KitInterval?): PlannedPaymentRule = copy(
    oneTime = every == null,
    intervalN = every?.n,
    intervalType = every?.type(),
)
