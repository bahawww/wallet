package com.ivy.wallet.ui.theme.modal.edit

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.design.system.FitAmountText
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.utils.amountToDoubleOrNull
import com.ivy.legacy.utils.formatForInput
import com.ivy.legacy.utils.formatInputAmount
import com.ivy.legacy.utils.localDecimalSeparator
import com.ivy.legacy.utils.normalizeExpression
import com.ivy.ui.R
import com.ivy.wallet.ui.theme.modal.IvyModal
import com.ivy.wallet.ui.theme.modal.ModalSet
import com.ivy.wallet.ui.theme.modal.ModalTitle
import com.notkamui.keval.Keval

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@SuppressLint("ComposeModifierMissing")
@Deprecated("Old design system. Use `:ivy-design` and Material3")
@Composable
fun BoxWithConstraintsScope.CalculatorModal(
      initialAmount: Double?,
      visible: Boolean,
      currency: String,
      dismiss: () -> Unit,
      onCalculation: (Double) -> Unit
) {
    var expression by remember(visible, initialAmount) {
        mutableStateOf(initialAmount?.formatForInput(currency) ?: "")
    }

    IvyModal(
        visible = visible,
        dismiss = dismiss,
        PrimaryAction = {
            ModalSet(
                modifier = Modifier.testTag("calc_set"),
                enabled = calculate(expression) != null,
                onClick = {
                    val result = calculate(expression)
                    if (result != null) {
                        onCalculation(result)
                        dismiss()
                    }
                }
            )
        }
    ) {
        ModalTitle(text = stringResource(R.string.calculator))

        Spacer(Modifier.height(24.dp))

        val isEmpty = expression.isBlank()
        if (isEmpty) {
            Text(
                modifier = Modifier.padding(horizontal = 24.dp),
                text = stringResource(R.string.calculator_empty_expression),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            FitAmountText(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                text = expression,
                style = MaterialTheme.typography.displaySmallEmphasized,
                textAlign = TextAlign.End
            )
        }

        Spacer(Modifier.height(16.dp))

        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            KeypadRow {
                KeypadKey(
                    text = "C",
                    testTag = "key_C",
                    contentColor = MaterialTheme.colorScheme.error
                ) {
                    expression = ""
                }
                KeypadKey(text = "(", testTag = "key_(") {
                    expression += "("
                }
                KeypadKey(text = ")", testTag = "key_)") {
                    expression += ")"
                }
                OperatorKey(text = "÷", testTag = "key_/") {
                    expression = handleOperator(expression, "÷")
                }
            }

            keypadNumberRows().forEachIndexed { rowIndex, rowNumbers ->
                KeypadRow {
                    rowNumbers.forEach { num ->
                        KeypadKey(text = num, testTag = "calc_key_$num") {
                            expression = formatExpression(
                                expression = expression + num,
                                currency = currency
                            )
                        }
                    }
                    val (operator, operatorTag) = CalculatorOperators[rowIndex]
                    OperatorKey(text = operator, testTag = operatorTag) {
                        expression = handleOperator(expression, operator)
                    }
                }
            }

            KeypadRow {
                KeypadKey(text = localDecimalSeparator(), testTag = "calc_key_decimal_separator") {
                    expression = formatExpression(
                        expression = expression + localDecimalSeparator(),
                        currency = currency
                    )
                }
                KeypadKey(text = "0", testTag = "calc_key_0") {
                    expression = formatExpression(
                        expression = expression + "0",
                        currency = currency
                    )
                }
                KeypadIconKey(
                    icon = R.drawable.ic_backspace,
                    contentDescription = stringResource(R.string.backspace),
                    testTag = "key_del"
                ) {
                    if (expression.isNotEmpty()) {
                        expression = expression.dropLast(1)
                    }
                }
                OperatorKey(text = "=", testTag = "key_=") {
                    val result = calculate(expression)
                    if (result != null) {
                        expression = result.formatForInput(currency)
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun RowScope.OperatorKey(
    text: String,
    testTag: String,
    onClick: () -> Unit,
) {
    KeypadKey(
        text = text,
        testTag = testTag,
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        onClick = onClick
    )
}

/** Operator in the right-hand column of each digit row, with its test tag. */
private val CalculatorOperators = listOf(
    "×" to "key_*",
    "−" to "key_-",
    "+" to "key_+",
)

private fun handleOperator(expression: String, operator: String): String {
    return if (expression.isNotEmpty() && expression.last().isOperator()) {
        expression.dropLast(1) + operator
    } else {
        expression + operator
    }
}

fun Char.isOperator(): Boolean = when (this) {
    '+', '−', '×', '÷' -> true
    else -> false
}

private fun formatExpression(expression: String, currency: String): String {
    var formattedExpression = expression

    expression
        .split("(", ")", "÷", "×", "−", "+")
        .ifEmpty {
            // handle only number expression formatting
            listOf(expression)
        }
        .forEach { part ->
            val numberPart = part.amountToDoubleOrNull()
            if (numberPart != null) {
                val formattedPart = formatInputAmount(
                    currency = currency,
                    amount = part,
                    newSymbol = ""
                )

                if (formattedPart != null) {
                    formattedExpression = formattedExpression.replace(part, formattedPart)
                }
            }
        }

    return formattedExpression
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
                    else -> this.append(char)
                }
            }
        }
        val modifiedExpression = if (expression.startsWith("-")) "0$expression" else expression
        Keval.eval(modifiedExpression.normalizeExpression()).takeIf { it.isFinite() }
    } catch (e: Exception) {
        null
    }
}

@Preview
@Composable
private fun Preview() {
    IvyWalletPreview {
        CalculatorModal(
            visible = true,
            initialAmount = 50.23,
            currency = "BGN",
            dismiss = { },
            onCalculation = {}
        )
    }
}
