package com.ivy.ui.kit

import com.ivy.ui.time.inLocalOrder
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Currency
import java.util.Locale

enum class KitSign { None, Minus, Both }

/**
 * 28.000, −28.000 or +28.000. [KitSign.None] drops the sign, [KitSign.Minus] shows only a minus. Zero
 * has no sign. The minus is U+2212, as wide as the plus.
 */
fun kitNumber(
    value: Double,
    locale: Locale,
    minDecimals: Int = 0,
    maxDecimals: Int = minDecimals,
    sign: KitSign = KitSign.Minus,
): String {
    val rounded = BigDecimal.valueOf(value).setScale(maxDecimals, RoundingMode.HALF_UP)
    val digits = DecimalFormat("#,##0", DecimalFormatSymbols(locale)).apply {
        minimumFractionDigits = minDecimals
        maximumFractionDigits = maxDecimals
    }.format(rounded.abs())
    val mark = when {
        sign == KitSign.None || rounded.signum() == 0 -> ""
        rounded.signum() < 0 -> "\u2212"
        sign == KitSign.Both -> "+"
        else -> ""
    }
    return mark + digits
}

/**
 * An amount with the decimals of its currency. Rupiah has none unless the amount is not whole, yen and the like
 * never have any, others have two. A code that is no real currency (crypto, own code) has up to eight.
 */
fun kitAmount(value: Double, currency: String, locale: Locale, sign: KitSign = KitSign.Minus): String {
    val known = runCatching { Currency.getInstance(currency).defaultFractionDigits }.getOrNull()
    val cents = BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP)
    val isWhole = cents.stripTrailingZeros().scale() <= 0
    return when {
        currency == "IDR" -> if (isWhole) {
            kitNumber(
                value,
                locale,
                sign = sign
            )
        } else {
            kitNumber(value, locale, 2, sign = sign)
        }
        known == null -> kitNumber(value, locale, 0, 8, sign)
        else -> kitNumber(value, locale, known.coerceIn(0, 2), sign = sign)
    }
}

/** 1,5 jt, 28 rb, 950. For charts and other narrow places. Thousands are whole, from a million two decimals. */
fun kitShort(value: Double, currency: String, locale: Locale): String {
    val indonesian = currency == "IDR" || locale.language in setOf("id", "in")
    val units = if (indonesian) listOf(" T", " M", " jt", " rb") else listOf("t", "b", "m", "k")
    val size = kotlin.math.abs(value)
    val unit = Units.indexOfFirst { size >= it.first * it.second }
    if (unit < 0) return kitNumber(value, locale, 0, if (currency == "IDR") 0 else 2)
    val decimals = if (unit == Units.lastIndex) 0 else 2
    return kitNumber(value / Units[unit].first, locale, 0, decimals) + units[unit]
}

// What rounds up to a unit gets it: 999.600 is 1 jt and not 1.000 rb
private val Units = listOf(1e12 to .999995, 1e9 to .999995, 1e6 to .9995, 1e3 to 1.0)

/** The title of a day: Hari ini, Kemarin, Selasa, 22 Des or Selasa, 22 Des 2025. */
fun kitDay(date: LocalDate, now: LocalDate, locale: Locale, today: String, yesterday: String): String = when (date) {
    now -> today
    now.minusDays(1) -> yesterday
    else -> date.formatted("EEEE, MMM d", now, locale)
}

/** A due date, also today: Sabtu, 26 Des. The year only from the 12th month on: Selasa, 28 Des 2027. [weekday] false: 28 Des. */
fun kitBillDay(date: LocalDate, now: LocalDate, locale: Locale, weekday: Boolean = true): String {
    val months = (date.year - now.year) * 12 + date.monthValue - now.monthValue
    return date.formatted(if (weekday) "EEEE, MMM d" else "MMM d", months > 11 || months < -11, locale)
}

/** 22 Des or 22 Des 2025. */
fun kitDate(date: LocalDate, now: LocalDate, locale: Locale): String = date.formatted("MMM d", now, locale)

private fun LocalDate.formatted(pattern: String, now: LocalDate, locale: Locale): String =
    formatted(pattern, year < now.year || year > now.year && ChronoUnit.DAYS.between(now, this) > NearDays, locale)

private fun LocalDate.formatted(pattern: String, withYear: Boolean, locale: Locale): String {
    val local = (if (withYear) "$pattern, yyyy" else pattern).inLocalOrder(locale)
    return format(DateTimeFormatter.ofPattern(local, locale))
}

// The start of next year needs no year in December
private const val NearDays = 97L

/** Rp, $, S$. The code itself when the currency has no short symbol. */
fun kitSymbol(currency: String): String = Symbols[currency] ?: currency

private val Symbols = mapOf(
    "IDR" to "Rp", "AUD" to "A$", "BND" to "B$", "BRL" to "R$", "CAD" to "C$", "CHF" to "Fr", "CNY" to "¥",
    "CZK" to "Kč",
    "DKK" to "kr", "EGP" to "E£", "EUR" to "€", "GBP" to "£", "HKD" to "H$", "HUF" to "Ft", "ILS" to "₪", "INR" to "₹",
    "JPY" to "¥", "KHR" to "៛", "KRW" to "₩", "KWD" to "KD", "LAK" to "₭", "MMK" to "K", "MYR" to "RM", "NOK" to "kr",
    "NZD" to "NZ$", "PHP" to "₱", "PLN" to "zł", "QAR" to "QR", "RUB" to "₽", "SAR" to "SR", "SEK" to "kr",
    "SGD" to "S$",
    "THB" to "฿", "TRY" to "₺", "TWD" to "NT$", "UAH" to "₴", "USD" to "$", "VND" to "₫", "ZAR" to "R",
)
