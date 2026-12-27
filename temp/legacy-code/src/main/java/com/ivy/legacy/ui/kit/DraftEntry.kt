package com.ivy.legacy.ui.kit

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import com.ivy.legacy.ui.component.edit.AmountEntry
import com.ivy.legacy.ui.component.edit.AmountKey
import com.ivy.legacy.ui.component.edit.typed
import com.ivy.legacy.ui.component.edit.usesDecimals
import com.ivy.legacy.utils.formatInt
import com.ivy.legacy.utils.localDecimalSeparator
import com.ivy.legacy.utils.normalizeExpression
import com.ivy.ui.kit.model.KitEntry
import com.ivy.ui.kit.model.KitKey
import com.ivy.wallet.domain.data.IvyCurrency
import com.ivy.wallet.ui.theme.modal.edit.calculate
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.util.Currency
import kotlin.math.abs

private const val MaxDigits = 15
private const val TooLarge = 1e15
private const val OwnDecimals = 8
private const val FiatDecimals = 2
private const val Minus = '\u2212'
private const val Operators = "÷×−+"

/**
 * [KitEntry] over [AmountEntry] of 2.0: it holds the digits, this adds the sign and the calculator.
 * The number is [setTo] or [initial] until a key changes it, so an untouched amount keeps its decimals.
 */
@Stable
@Suppress("LongParameterList", "TooManyFunctions")
internal class DraftEntry(
    private val digits: AmountEntry,
    private val initial: Double,
    override val currency: String,
    private val decimals: Int?,
    private val replaces: Boolean,
    private val allowsMinus: Boolean,
    private val setTo: MutableState<Double?>,
    private val minus: MutableState<Boolean?>,
    /** Without grouping and with "." for decimals, null = not calculating. */
    private val expression: MutableState<String?>,
) : KitEntry {
    private val base get() = setTo.value ?: initial
    private val isMinus get() = minus.value ?: (base < 0)
    private val isOwnCode = currency.isNotEmpty() &&
        (IvyCurrency.isCrypto(currency) || runCatching { Currency.getInstance(currency) }.isFailure)

    /** What can be typed. Rupiah too: a hold on 000 is the comma. */
    private val typedDecimals = decimals ?: if (isOwnCode) OwnDecimals else FiatDecimals

    /** What a result of the calculator is rounded to. */
    private val resultDecimals = decimals ?: when {
        isOwnCode -> OwnDecimals
        usesDecimals(currency) -> FiatDecimals
        else -> 0
    }

    override val hasDecimals: Boolean = decimals?.let { it > 0 } ?: usesDecimals(currency)

    override val text: String
        get() = expression.value?.let(::shown) ?: ((if (isMinus) "$Minus" else "") + unsigned())

    override val value: Double?
        get() {
            expression.value?.let { return result(it) }
            val number = digits.value(abs(base))
            return if (isMinus && number != 0.0) -number else number
        }

    override val isCalculating: Boolean get() = expression.value != null
    override val isNegative: Boolean get() = !isCalculating && isMinus
    override val isTouched: Boolean get() = digits.draft != null || minus.value != null

    override fun press(key: KitKey) {
        val calculation = expression.value
        if (calculation != null) {
            expression.value = calculation.after(key)
        } else {
            type(key)
        }
    }

    private fun type(key: KitKey) {
        val amountKey = when (key) {
            is KitKey.Digits -> AmountKey.Digits(key.text)
            KitKey.Decimal -> AmountKey.Decimal
            KitKey.Backspace -> AmountKey.Backspace
            KitKey.Clear -> AmountKey.Clear
            is KitKey.Operator, KitKey.Equals -> return
        }
        val startsNew = replaces && (key is KitKey.Digits || key == KitKey.Decimal)
        val before = digits.draft ?: if (startsNew) "" else unsigned()
        digits.replace(before)
        digits.press(amountKey, 0.0, currency, typedDecimals)
        // AmountEntry does not limit the decimals of crypto
        val after = digits.draft.orEmpty()
        if (after.substringAfter(localDecimalSeparator(), "").length > typedDecimals) digits.replace(before)
    }

    override fun flipSign() {
        if (allowsMinus && !isCalculating) minus.value = !isMinus
    }

    override fun set(value: Double) {
        setTo.value = value
        digits.reset()
        minus.value = null
        expression.value = null
    }

    override fun calculate(on: Boolean): Boolean {
        val calculation = expression.value
        return when {
            on -> {
                if (calculation == null) expression.value = start()
                true
            }
            // Empty or unchanged: the number that was there stays
            calculation.isNullOrEmpty() || calculation == start() -> {
                expression.value = null
                true
            }

            else -> use(calculation)
        }
    }

    /** False: [calculation] has no result, the calculator stays open. */
    private fun use(calculation: String): Boolean {
        val result = result(calculation)
        if (result != null) {
            digits.replace(typedText(abs(result)))
            minus.value = result < 0
            expression.value = null
        }
        return result != null
    }

    private fun unsigned(): String = digits.draft ?: typedText(abs(base))

    private fun typedText(number: Double): String = when {
        number == 0.0 -> ""
        decimals == null -> number.typed(currency)
        else -> DecimalFormat(if (decimals > 0) "#,##0." + "#".repeat(decimals) else "#,##0")
            .format(BigDecimal.valueOf(number))
    }

    private fun start(): String {
        val number = unsigned().normalizeExpression()
        return if (isMinus && number.isNotEmpty()) "$Minus$number" else number
    }

    /** Null = no number: a division by zero, too large, or a minus where none is allowed. */
    private fun result(calculation: String): Double? {
        var closed = calculation.trimEnd { it in Operators || it == '(' || it == '.' }
        if (closed.isEmpty()) return 0.0
        closed += ")".repeat((closed.count { it == '(' } - closed.count { it == ')' }).coerceAtLeast(0))
        val result = calculate(
            closed.replace(".", localDecimalSeparator()).replace("($Minus", "(0$Minus")
        )
        return result
            ?.takeIf { abs(it) < TooLarge && (allowsMinus || it >= 0) }
            ?.let { BigDecimal.valueOf(it).setScale(resultDecimals, RoundingMode.HALF_UP).toDouble() }
            // No "-0"
            ?.let { if (it == 0.0) 0.0 else it }
    }

    private fun String.after(key: KitKey): String = when (key) {
        is KitKey.Digits -> withDigits(key.text)
        KitKey.Decimal -> withPoint()
        KitKey.Backspace -> dropLast(1)
        KitKey.Clear -> ""
        is KitKey.Operator -> withOperator(key.sign)
        KitKey.Equals -> result(this)?.takeIf { isNotEmpty() }?.let(::raw) ?: this
    }

    private fun raw(number: Double): String {
        if (number == 0.0) return "0"
        val text = BigDecimal.valueOf(abs(number)).stripTrailingZeros().toPlainString()
        return if (number < 0) "$Minus$text" else text
    }

    private fun String.lastNumber(): String = takeLastWhile { it.isDigit() || it == '.' }

    private fun String.withDigits(added: String): String {
        if (lastOrNull() == ')') return "$this×".withDigits(added)
        val number = lastNumber()
        val changed = when {
            number.isEmpty() || number == "0" -> added.trimStart('0').ifEmpty { "0" }
            else -> number + added
        }
        val isTooLong = changed.count(Char::isDigit) > MaxDigits ||
            changed.substringAfter('.', "").length > typedDecimals
        return if (isTooLong) this else dropLast(number.length) + changed
    }

    private fun String.withPoint(): String {
        if (lastOrNull() == ')') return "$this×0."
        val number = lastNumber()
        return when {
            '.' in number -> this
            number.isEmpty() -> "${this}0."
            else -> "$this."
        }
    }

    private fun String.withOperator(sign: Char): String {
        val number = trimEnd('.')
        val last = number.lastOrNull()
        val afterValue = last != null && (last.isDigit() || last == ')')
        return when (sign) {
            '(' -> if (afterValue) "$number×(" else "$number("
            ')' -> if (afterValue && number.count { it == '(' } > number.count { it == ')' }) "$number)" else this
            else -> {
                val left = number.trimEnd { it in Operators }
                val startsValue = left.isEmpty() || left.last() == '('
                // At the start and after "(" only a minus
                if (startsValue && sign != Minus) this else left + sign
            }
        }
    }

    /** "28.000 × (3 + 2". */
    private fun shown(calculation: String): String = buildString {
        var number = ""
        fun flush() {
            if (number.isEmpty()) return
            val whole = number.substringBefore('.')
            append(whole.toLongOrNull()?.let(::formatInt) ?: whole)
            if ('.' in number) append(localDecimalSeparator()).append(number.substringAfter('.'))
            number = ""
        }
        calculation.forEachIndexed { index, char ->
            if (char.isDigit() || char == '.') {
                number += char
            } else {
                flush()
                val isBinary = char in Operators && index > 0 && calculation[index - 1] != '('
                if (isBinary) append(' ').append(char).append(' ') else append(char)
            }
        }
        flush()
    }.trimEnd()
}
