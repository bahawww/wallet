package com.ivy.wallet.ui.theme.modal.edit

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.design.system.FitAmountText
import com.ivy.domain.di.FeaturesEntryPoint
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.utils.amountToDoubleOrNull
import com.ivy.legacy.utils.format
import com.ivy.legacy.utils.formatForInput
import com.ivy.legacy.utils.formatInputAmount
import com.ivy.legacy.utils.formatInt
import com.ivy.legacy.utils.hideKeyboard
import com.ivy.legacy.utils.localDecimalSeparator
import com.ivy.legacy.utils.onScreenStart
import com.ivy.ui.R
import com.ivy.wallet.ui.theme.modal.IvyModal
import dagger.hilt.android.EntryPointAccessors
import java.util.UUID
import kotlin.math.truncate

private val DefaultKeyHeight = 56.dp

/** @param isEmptyZero the user can confirm an empty field, and [onAmountChanged] gets 0. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@SuppressLint("ComposeModifierMissing")
@Suppress("ParameterNaming")
@Deprecated("Old design system. Use `:ivy-design` and Material3")
@Composable
fun BoxWithConstraintsScope.AmountModal(
    id: UUID,
    visible: Boolean,
    currency: String,
    initialAmount: Double?,
    dismiss: () -> Unit,
    showPlusMinus: Boolean = false,
    decimalCountMax: Int = 2,
    Header: (@Composable () -> Unit)? = null,
    amountSpacerTop: Dp = 24.dp,
    isEmptyZero: Boolean = false,
    onAmountChanged: (Double) -> Unit,
) {
    val initialInput = initialAmount?.takeIf { it != 0.0 }?.formatForInput(currency).orEmpty()
    var amount by remember(id) { mutableStateOf(initialInput) }
    LaunchedEffect(visible) {
        // Not the number that was typed and cancelled before
        if (visible) amount = initialInput
    }

    var calculatorModalVisible by remember(id) {
        mutableStateOf(false)
    }

    IvyModal(
        visible = visible,
        dismiss = dismiss,
        PrimaryAction = {
            FilledTonalIconButton(
                modifier = Modifier.testTag("btn_calculator"),
                shapes = IconButtonDefaults.shapes(),
                onClick = {
                    calculatorModalVisible = true
                }
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_custom_calculator_s),
                    contentDescription = stringResource(R.string.calculator)
                )
            }

            Spacer(Modifier.width(8.dp))

            val value = confirmedAmount(amount, isEmptyZero)
            Button(
                enabled = value != null,
                shapes = ButtonDefaults.shapes(),
                onClick = {
                    try {
                        onAmountChanged(checkNotNull(value))
                        dismiss()
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(text = stringResource(R.string.enter))
            }
        },
        SecondaryActions = {
            if (showPlusMinus) {
                Spacer(Modifier.width(8.dp))
                FilledTonalButton(
                    modifier = Modifier.testTag("plus_minus"),
                    shapes = ButtonDefaults.shapes(),
                    onClick = {
                        when {
                            amount.firstOrNull() == '-' -> {
                                amount = amount.drop(1)
                            }

                            amount.isNotEmpty() -> {
                                amount = "-$amount"
                            }
                        }
                    }
                ) {
                    Text(text = "+/-")
                }
            }
        }
    ) {
        Header?.invoke()

        Spacer(Modifier.height(amountSpacerTop))

        val rootView = LocalView.current
        onScreenStart {
            hideKeyboard(rootView)
        }

        AmountCurrency(
            amount = amount,
            currency = currency
        )

        Spacer(Modifier.height(24.dp))

        var isFirstInput by rememberSaveable { mutableStateOf(true) }
        AmountInput(
            currency = currency,
            decimalCountMax = decimalCountMax,
            amount = amount,
            isFirstInput = isFirstInput
        ) {
            isFirstInput = false
            amount = it
        }

        Spacer(Modifier.height(24.dp))
    }

    CalculatorModal(
        visible = calculatorModalVisible,
        initialAmount = amount.amountToDoubleOrNull(),
        currency = currency,
        dismiss = {
            calculatorModalVisible = false
        },
        onCalculation = {
            amount = it.formatForInput(currency)
        }
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AmountCurrency(
    amount: String,
    currency: String,
) {
    FitAmountText(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        text = "${amount.ifBlank { "0" }} $currency".trim(),
        style = MaterialTheme.typography.displayMediumEmphasized,
        color = if (amount.isBlank()) {
            MaterialTheme.colorScheme.onSurfaceVariant
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        textAlign = TextAlign.Center
    )
}

/** Read-only amount card that opens the amount sheet. */
@Composable
internal fun AmountSection(
    label: String,
    currency: String,
    amount: Double,
    onClick: () -> Unit,
) {
    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .testTag("amount_balance"),
        colors = CardDefaults.outlinedCardColors(containerColor = Color.Transparent),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            FitAmountText(
                text = "${amount.format(currency)} $currency",
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center
            )
        }
    }
}

/** @param isFirstInput the first key replaces the [amount] that was there. */
@Composable
fun AmountInput(
    currency: String,
    amount: String,
    isFirstInput: Boolean,
    modifier: Modifier = Modifier,
    decimalCountMax: Int = 2,
    keyHeight: Dp = DefaultKeyHeight,
    setAmount: (String) -> Unit,
) {
    AmountKeyboard(
        modifier = modifier,
        keyHeight = keyHeight,
        onNumberPressed = {
            if (isFirstInput) {
                setAmount(it)
            } else {
                val formattedAmount = formatInputAmount(
                    currency = currency,
                    amount = amount,
                    newSymbol = it,
                    decimalCountMax = decimalCountMax
                )
                if (formattedAmount != null) {
                    setAmount(formattedAmount)
                }
            }
        },
        onDecimalPoint = {
            if (isFirstInput) {
                setAmount("0${localDecimalSeparator()}")
            } else {
                val newlyEnteredString = if (amount.isEmpty()) {
                    "0${localDecimalSeparator()}"
                } else {
                    "$amount${localDecimalSeparator()}"
                }
                if (newlyEnteredString.amountToDoubleOrNull() != null) {
                    setAmount(newlyEnteredString)
                }
            }
        },
        onBackspace = {
            if (isFirstInput) {
                setAmount("")
            } else {
                if (amount.isNotEmpty()) {
                    val formattedNumber = formatNumber(amount.dropLast(1))
                    setAmount(formattedNumber ?: "")
                }
            }
        }
    )
}

/** Null for an [input] that can't be confirmed. */
internal fun confirmedAmount(input: String, isEmptyZero: Boolean): Double? =
    if (isEmptyZero && input.isEmpty()) 0.0 else input.amountToDoubleOrNull()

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

@Composable
private fun AmountKeyboard(
    keyHeight: Dp,
    onNumberPressed: (String) -> Unit,
    onDecimalPoint: () -> Unit,
    onBackspace: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        keypadNumberRows().forEach { rowNumbers ->
            KeypadRow {
                rowNumbers.forEach { num ->
                    KeypadKey(
                        text = num,
                        testTag = "key_$num",
                        height = keyHeight,
                        onClick = { onNumberPressed(num) }
                    )
                }
            }
        }

        KeypadRow {
            KeypadKey(
                text = localDecimalSeparator(),
                testTag = "key_decimal_separator",
                height = keyHeight,
                onClick = onDecimalPoint
            )
            KeypadKey(
                text = "0",
                testTag = "key_0",
                height = keyHeight,
                onClick = { onNumberPressed("0") }
            )
            KeypadIconKey(
                icon = R.drawable.ic_backspace,
                contentDescription = stringResource(R.string.backspace),
                testTag = "key_del",
                height = keyHeight,
                onClick = onBackspace
            )
        }
    }
}

/** Keypad digit rows, top to bottom. Follows the user's keypad layout setting. */
@Composable
internal fun keypadNumberRows(): List<List<String>> = numberRows(isStandardKeypad())

/** Standard is 1-2-3 on top; the calculator-like layout is 7-8-9 on top. */
private fun numberRows(isStandardLayout: Boolean): List<List<String>> {
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
    )
    return if (isStandardLayout) rows else rows.reversed()
}

@Composable
private fun isStandardKeypad(): Boolean {
    // Previews have no Hilt application
    if (LocalInspectionMode.current) return true
    val context = LocalContext.current
    val features = remember {
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            FeaturesEntryPoint::class.java
        ).getFeatures()
    }
    return features.standardKeypadLayout.asEnabledState()
}

@Composable
internal fun KeypadRow(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
internal fun RowScope.KeypadKey(
    text: String,
    testTag: String,
    height: Dp = DefaultKeyHeight,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    Key(testTag, height, containerColor, contentColor, onClick) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1
        )
    }
}

@Composable
internal fun RowScope.KeypadIconKey(
    icon: Int,
    contentDescription: String,
    testTag: String,
    height: Dp = DefaultKeyHeight,
    onClick: () -> Unit,
) {
    Key(
        testTag = testTag,
        height = height,
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        onClick = onClick
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = contentDescription,
            modifier = Modifier.size(24.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RowScope.Key(
    testTag: String,
    height: Dp,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    content: @Composable RowScope.() -> Unit,
) {
    FilledTonalButton(
        modifier = Modifier
            .weight(1f)
            .height(height)
            .testTag(testTag),
        shapes = ButtonDefaults.shapes(),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        contentPadding = PaddingValues(0.dp),
        onClick = onClick,
        content = content
    )
}

@Preview
@Composable
private fun Preview() {
    IvyWalletPreview {
        BoxWithConstraints(
            modifier = Modifier.padding(bottom = 16.dp)
        ) {
            AmountModal(
                id = UUID.randomUUID(),
                visible = true,
                currency = "BGN",
                initialAmount = null,
                dismiss = { }
            ) {
            }
        }
    }
}
