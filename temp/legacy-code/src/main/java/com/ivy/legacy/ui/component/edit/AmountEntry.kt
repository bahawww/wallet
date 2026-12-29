package com.ivy.legacy.ui.component.edit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import com.ivy.legacy.utils.amountToDoubleOrNull
import com.ivy.legacy.utils.formatForInput
import com.ivy.legacy.utils.formatInt
import com.ivy.legacy.utils.formatInputAmount
import com.ivy.legacy.utils.localDecimalSeparator
import com.ivy.wallet.domain.data.IvyCurrency
import java.util.Currency
import kotlin.math.truncate

/** Longer numbers lose their last digits in a [Double]. */
private const val MaxDigits = 15

/** What a keypad can do with the number above it. */
internal sealed interface AmountKey {
    data class Digits(val digits: String) : AmountKey
    data object Decimal : AmountKey
    data object Backspace : AmountKey
    data object Clear : AmountKey
}

/**
 * The amount while it is typed. A key changes nothing but [draft], so only the number follows the
 * keypad. The screen takes the [value] when it saves.
 *
 * @param replacesAmount the first digit starts a new number. Otherwise it goes on with the old one.
 */
@Stable
class AmountEntry internal constructor(
    private val draftState: MutableState<String?>,
    private val replacesAmount: Boolean,
) {
    /** Null as long as nothing was typed. */
    val draft: String? get() = draftState.value

    fun value(amount: Double): Double = draft?.let { it.amountToDoubleOrNull() ?: 0.0 } ?: amount

    /** The number on the screen. It is empty when there is none. */
    internal fun text(amount: Double, currency: String): String = draft ?: amount.typed(currency)

    internal fun press(key: AmountKey, amount: Double, currency: String, decimalCountMax: Int = 2) {
        val startsNew = replacesAmount && draft == null &&
            (key is AmountKey.Digits || key == AmountKey.Decimal)
        val text = if (startsNew) "" else text(amount, currency)
        draftState.value = text.after(key, currency, decimalCountMax)
    }

    /** A number that does not come from the keypad. */
    internal fun replace(text: String) {
        draftState.value = text
    }

    /** Back to the amount that was there before. */
    fun reset() {
        draftState.value = null
    }
}

/** @param inputs with other ones the entry starts again. */
@Composable
fun rememberAmountEntry(vararg inputs: Any?, replacesAmount: Boolean = false): AmountEntry {
    val draft = rememberSaveable(*inputs) { mutableStateOf<String?>(null) }
    return remember(draft, replacesAmount) { AmountEntry(draft, replacesAmount) }
}

/** The text of an amount as if it was typed: "28.000" and not "28.000,00". */
internal fun Double.typed(currency: String): String {
    if (this == 0.0) return ""
    val text = formatForInput(currency)
    val decimals = text.substringAfter(localDecimalSeparator(), missingDelimiterValue = "")
    val isWhole = decimals.all { it.isDigit() && it.digitToInt() == 0 }
    return if (isWhole) text.substringBefore(localDecimalSeparator()) else text
}

private fun String.after(key: AmountKey, currency: String, decimalCountMax: Int): String {
    val separator = localDecimalSeparator()
    val changed = when (key) {
        is AmountKey.Digits -> formatInputAmount(
            currency = currency,
            amount = this,
            newSymbol = key.digits,
            decimalCountMax = decimalCountMax
        )?.takeIf { text -> text.count(Char::isDigit) <= MaxDigits } ?: this

        AmountKey.Decimal -> when {
            separator in this -> this
            else -> ifEmpty { "0" } + separator
        }

        AmountKey.Backspace -> formatNumber(dropLast(1)).orEmpty()
        AmountKey.Clear -> ""
    }
    // A zero that starts a number is not shown twice
    return if (changed.singleOrNull()?.let { it.isDigit() && it.digitToInt() == 0 } == true) "" else changed
}

/**
 * Whether the keypad needs a decimal separator. Rupiah has no coins, and thousands are typed more
 * often there. A field without a currency holds an exchange rate.
 */
internal fun usesDecimals(currency: String): Boolean = when {
    currency.isEmpty() || IvyCurrency.isCrypto(currency) -> true
    currency == "IDR" -> false
    else -> try {
        Currency.getInstance(currency).defaultFractionDigits > 0
    } catch (_: IllegalArgumentException) {
        // A currency of the user
        true
    }
}

internal fun formatNumber(number: String): String? {
    val decimalPartString = number
        .split(localDecimalSeparator())
        .getOrNull(1)

    val amountDouble = number.amountToDoubleOrNull()

    if (amountDouble != null) {
        val intPart = truncate(amountDouble).toLong()
        val decimalFormatted = if (decimalPartString != null) {
            "${localDecimalSeparator()}$decimalPartString"
        } else {
            ""
        }

        val sign = if (intPart == 0L && number.startsWith("-")) "-" else ""
        return sign + formatInt(intPart) + decimalFormatted
    }

    return null
}
