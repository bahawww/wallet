package com.ivy.exchangerates

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/** A result from here on isn't typed any more. */
internal const val MaxResult = 1e15

private const val MaxDecimals = 12
private const val MoneyDecimals = 2
private const val SmallSwapDecimals = 8
private const val SmallResultDigits = 3
private const val OwnDigits = 12
private const val LargeDigits = 6
private const val Digits = 4
private const val LargePrice = 1000.0

/** [amount] of a currency in the one of the app ([toBase]), or back. No rate = 0. */
internal fun converted(amount: Double, price: Double?, toBase: Boolean): Double = when {
    price == null -> 0.0
    toBase -> amount * price
    else -> amount / price
}

private fun rounded(value: Double, digits: Int): BigDecimal =
    BigDecimal.valueOf(value).round(MathContext(digits, RoundingMode.HALF_UP))

private fun BigDecimal.atMost(decimals: Int): BigDecimal =
    if (scale() > decimals) setScale(decimals, RoundingMode.HALF_UP) else this

internal fun resultNumber(value: Double): BigDecimal = if (value == 0.0 || value >= 1) {
    BigDecimal.valueOf(value).atMost(MoneyDecimals)
} else {
    rounded(value, SmallResultDigits).atMost(MaxDecimals)
}

internal fun priceNumber(price: Double, isOwn: Boolean): BigDecimal {
    val digits = when {
        isOwn -> OwnDigits
        price >= LargePrice -> LargeDigits
        else -> Digits
    }
    return rounded(price, digits).atMost(MaxDecimals)
}

/** What the sheet of a rate starts with. */
internal fun editedPrice(price: Double): Double = rounded(price, OwnDigits).atMost(MaxDecimals).toDouble()

/** The old result, as the input after the swap. */
internal fun swappedAmount(result: Double): Double =
    BigDecimal.valueOf(result).atMost(if (result < 1) SmallSwapDecimals else MoneyDecimals).toDouble()

/** Grouped, without zeros at the end, never as E. */
internal fun numberText(number: BigDecimal, locale: Locale): String =
    DecimalFormat("#,##0.############", DecimalFormatSymbols(locale)).format(number)
