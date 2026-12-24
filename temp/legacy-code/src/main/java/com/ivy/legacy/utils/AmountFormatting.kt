package com.ivy.legacy.utils

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ivy.wallet.domain.data.IvyCurrency
import java.math.BigDecimal
import java.math.MathContext
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.roundToLong
import kotlin.math.truncate

const val MILLION = 1000000
const val BILLION = 1000000000
const val TRILLION = 1_000_000_000_000
const val N_100K = 100000
const val THOUSAND = 1000

/** The preference of the user, for every amount on the screen. The app keeps it up to date. */
var hideZeroDecimalsOfIdr by mutableStateOf(false)

fun String.amountToDoubleOrNull(): Double? {
    return this.normalizeAmount().toDoubleOrNull()
}

fun String.amountToDouble(): Double {
    return this.normalizeAmount().toDouble()
}

fun String.normalizeAmount(): String {
    return this.removeGroupingSeparator()
        .normalizeDecimalSeparator()
        .normalizeMinus()
        .normalizeDigits()
}

fun String.normalizeExpression(): String {
    return this.removeGroupingSeparator()
        .normalizeDecimalSeparator()
        .normalizeDigits()
}

fun String.removeGroupingSeparator(): String {
    return replace(localGroupingSeparator(), "")
}

fun String.normalizeDecimalSeparator(): String {
    return replace(localDecimalSeparator(), ".")
}

/** Locales like sv-SE format negative numbers with a minus that can't be parsed. */
private fun String.normalizeMinus(): String = replace(DecimalFormat("0").negativePrefix, "-")

/** Locales like ar-EG format numbers with their own digits, which can't be parsed. */
private fun String.normalizeDigits(): String =
    map { if (it.isDigit()) '0' + it.digitToInt() else it }.joinToString("")

fun localDecimalSeparator(): String {
    return DecimalFormatSymbols.getInstance().decimalSeparator.toString()
}

fun localGroupingSeparator(): String {
    return DecimalFormatSymbols.getInstance().groupingSeparator.toString()
}

// Display Formatting
fun Double.format(digits: Int) = "%.${digits}f".format(this)

/** An exchange rate can be tiny (1 IDR = 0.00006 USD), so this keeps significant digits. */
fun Double.formatRate(): String =
    DecimalFormat("#,##0.00##########").format(BigDecimal(this).round(MathContext(8)))

/** Text for an amount field. A field without a currency holds an exchange rate. */
fun Double.formatForInput(currencyCode: String): String =
    if (currencyCode.isEmpty()) formatRate() else format(currencyCode)

fun Double.format(currencyCode: String): String {
    return if (IvyCurrency.isCrypto(currencyCode)) {
        val result = this.formatCrypto()
        return when {
            result.lastOrNull() == localDecimalSeparator().firstOrNull() -> {
                val newResult = result.dropLast(1)
                if (newResult.isEmpty()) "0" else newResult
            }

            result.isEmpty() -> {
                "0"
            }

            else -> result
        }
    } else {
        val result = formatFIAT()
        if (hideZeroDecimalsOfIdr && currencyCode == "IDR") result.withoutZeroDecimals() else result
    }
}

fun Double.formatCrypto(): String {
    val pattern = "###,###,##0.${"0".repeat(9)}"
    val format = DecimalFormat(pattern)
    val numberStringWithZeros = format.format(this)

    var lastTrailingZeroIndex: Int? = null
    for (i in numberStringWithZeros.lastIndex.downTo(0)) {
        if (numberStringWithZeros[i] == '0') {
            lastTrailingZeroIndex = i
        } else {
            break
        }
    }

    return if (lastTrailingZeroIndex != null) {
        numberStringWithZeros.substring(0, lastTrailingZeroIndex)
    } else {
        numberStringWithZeros
    }
}

private fun Double.formatFIAT(): String = fiatFormat().format(this)

// A new format costs much more than its use, and lists and running amounts need one all the time.
// It is not thread safe.
private val fiatFormats = ThreadLocal<Pair<Locale, DecimalFormat>>()

private fun fiatFormat(): DecimalFormat {
    val locale = Locale.getDefault(Locale.Category.FORMAT)
    fiatFormats.get()?.let { (formatLocale, format) -> if (formatLocale == locale) return format }
    return DecimalFormat("#,##0.00").also { fiatFormats.set(locale to it) }
}

private fun String.withoutZeroDecimals(): String {
    val symbols = DecimalFormatSymbols.getInstance()
    return removeSuffix("${symbols.decimalSeparator}${symbols.zeroDigit}${symbols.zeroDigit}")
}

private data class ShortUnits(
    val trillion: String,
    val billion: String,
    val million: String,
    val thousand: String,
)

/** A unit is 1000 of the next smaller one, which is shown in hundredths. */
private const val SmallerHundredths = 100_000

private val DefaultUnits = ShortUnits("t", "b", "m", "k")
private val IndonesianUnits = ShortUnits(" T", " M", " jt", " rb")

/** Rupiah has its own units in every language: 10 jt and 460 rb. */
fun shortenAmount(amount: Double, currencyCode: String): String {
    // "M" is a billion in Indonesian, so the English letters would be read wrong
    val isIndonesian = currencyCode == "IDR" ||
            Locale.getDefault().toLanguageTag().startsWith("id")
    val units = if (isIndonesian) IndonesianUnits else DefaultUnits
    return when {
        (amount / TRILLION).reachesUnit() -> {
            formatShortenedNumber(amount / TRILLION, units.trillion)
        }

        (amount / BILLION).reachesUnit() -> {
            formatShortenedNumber(amount / BILLION, units.billion)
        }

        (amount / MILLION).reachesUnit() -> {
            formatShortenedNumber(amount / MILLION, units.million)
        }

        (amount / THOUSAND).reachesUnit() -> {
            formatShortenedNumber(amount / THOUSAND, units.thousand)
        }

        else -> formatShortenedNumber(amount, "")
    }
}

/** Also when only the rounding to two decimals gets it there: 999,999 is 1m and not 1000k. */
private fun Double.reachesUnit(): Boolean =
    (abs(this) * SmallerHundredths).roundToLong() >= SmallerHundredths

private fun formatShortenedNumber(
    number: Double,
    extension: String,
): String {
    val rounded = (number * 100).roundToLong() / 100.0
    return if (hasSignificantDecimalPart(rounded)) {
        "${rounded.format(2)}$extension"
    } else {
        "${rounded.toLong()}$extension"
    }
}

fun hasSignificantDecimalPart(number: Double): Boolean {
    // TODO: Review, might cause trouble when integrating crypto
    val intPart = number.toLong()
    return abs(number - intPart) >= 0.009
}

fun shouldShortAmount(amount: Double): Boolean {
    return abs(amount) >= N_100K
}

fun formatInt(number: Long): String {
    return DecimalFormat("#,###,###,###").format(number)
}

fun decimalPartFormatted(currency: String, value: Double): String {
    return if (IvyCurrency.fromCode(currency)?.isCrypto == true) {
        val decimalPartFormatted = value.formatCrypto()
            .split(localDecimalSeparator())
            .getOrNull(1) ?: "null"
        if (decimalPartFormatted.isNotBlank()) {
            "${localDecimalSeparator()}$decimalPartFormatted"
        } else {
            ""
        }
    } else {
        "${localDecimalSeparator()}${decimalPartFormattedFIAT(value)}"
    }
}

private fun decimalPartFormattedFIAT(value: Double): String {
    return DecimalFormat(".00").format(value)
        .split(localDecimalSeparator())
        .getOrNull(1)
        ?: value.toString()
            .split(localDecimalSeparator())
            .getOrNull(1)
        ?: "null"
}

fun Long.length() = when (this) {
    0L -> 1
    else -> log10(abs(toDouble())).toInt() + 1
}

fun formatInputAmount(
    currency: String,
    amount: String,
    newSymbol: String,
    decimalCountMax: Int = 2,
): String? {
    val newlyEnteredNumberString = amount + newSymbol

    val decimalPartString = newlyEnteredNumberString
        .split(localDecimalSeparator())
        .getOrNull(1)
    val decimalCount = decimalPartString?.length ?: 0

    val amountDouble = newlyEnteredNumberString.amountToDoubleOrNull()

    val decimalCountOkay = IvyCurrency.fromCode(currency)?.isCrypto == true ||
            decimalCount <= decimalCountMax
    if (amountDouble != null && decimalCountOkay) {
        val intPart = truncate(amountDouble).toLong()
        val decimalPartFormatted = if (decimalPartString != null) {
            "${localDecimalSeparator()}$decimalPartString"
        } else {
            ""
        }

        val sign = if (intPart == 0L && newlyEnteredNumberString.normalizeAmount().startsWith("-")) "-" else ""
        return sign + formatInt(intPart) + decimalPartFormatted
    }

    return null
}

/**
toInt on numbers in the range (-1.0, 0.0) (exclusive of boundaries) will produce a positive int 0
So, this function append negative sign in that case
 */
fun integerPartFormatted(value: Double): String {
    val preciseValue = value.toBigDecimal()
    val formattedValue = DecimalFormat("###,###").format(preciseValue.toLong())
    return if (value > -1.0 && value < 0.0) {
        "-$formattedValue"
    } else {
        formattedValue
    }
}
