package com.ivy.wallet.ui.theme.modal.edit

import com.ivy.legacy.utils.formatInputAmount
import com.ivy.legacy.utils.normalizeExpression
import com.notkamui.keval.Keval

fun Char.isOperator(): Boolean = when (this) {
    '+', '−', '×', '÷' -> true
    else -> false
}

private val ExpressionNumber = Regex("[^()÷×−+]+")

internal fun formatExpression(expression: String, currency: String): String =
    ExpressionNumber.replace(expression) { number ->
        formatInputAmount(currency = currency, amount = number.value, newSymbol = "")
            ?: number.value
    }

internal fun calculate(expression: String): Double? {
    return try {
        // Keval doesn't support negative numbers, so we add a zero in front of the expression
        val expression = buildString {
            for (char in expression) {
                when (char) {
                    '÷' -> this.append('/')
                    '×' -> this.append('*')
                    '−' -> this.append('-')
                    // Locales like he-IL put a hidden direction mark before the minus
                    else -> if (char.category != CharCategory.FORMAT) this.append(char)
                }
            }
        }
        val modifiedExpression = if (expression.startsWith("-")) "0$expression" else expression
        Keval.eval(modifiedExpression.normalizeExpression()).takeIf { it.isFinite() }
    } catch (e: Exception) {
        null
    }
}
