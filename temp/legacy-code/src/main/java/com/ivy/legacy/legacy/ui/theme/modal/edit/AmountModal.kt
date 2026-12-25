package com.ivy.wallet.ui.theme.modal.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.design.system.FitAmountText
import com.ivy.design.system.action
import com.ivy.design.system.cardNumber
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.ui.component.edit.AmountEntry
import com.ivy.legacy.ui.component.edit.EnteredAmount
import com.ivy.legacy.ui.component.edit.rememberAmountEntry
import com.ivy.legacy.ui.component.edit.typed
import com.ivy.legacy.utils.amountToDoubleOrNull
import com.ivy.legacy.utils.format
import com.ivy.legacy.utils.formatInt
import com.ivy.legacy.utils.hideKeyboard
import com.ivy.legacy.utils.localDecimalSeparator
import com.ivy.legacy.utils.onScreenStart
import com.ivy.ui.R
import com.ivy.ui.component.NeutralIconButton
import com.ivy.ui.component.NumberHeader
import com.ivy.ui.component.PrimaryButton
import com.ivy.wallet.ui.theme.modal.IvyModal
import java.util.UUID
import kotlin.math.truncate

/**
 * @param isEmptyZero the user can confirm an empty field, and [onAmountChanged] gets 0.
 * @param Shortcuts choices next to the number, such as the usual fees.
 */
@Suppress("ParameterNaming", "LongMethod")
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
    amountSpacerTop: Dp = 8.dp,
    isEmptyZero: Boolean = false,
    mustBePositive: Boolean = false,
    label: String = stringResource(
        if (currency.isEmpty()) R.string.exchange_rate else R.string.budget_amount
    ),
    confirmLabel: String = stringResource(R.string.enter),
    Shortcuts: (@Composable () -> Unit)? = null,
    onAmountChanged: (Double) -> Unit,
) {
    val amount = initialAmount ?: 0.0
    val entry = rememberAmountEntry(id, replacesAmount = true)
    LaunchedEffect(visible) {
        // Not the number that was typed and cancelled before
        if (visible) entry.reset()
    }
    var calculatorModalVisible by remember(id) { mutableStateOf(false) }

    IvyModal(
        visible = visible,
        dismiss = dismiss,
        PrimaryAction = {
            val canConfirm by remember(entry, amount, currency, isEmptyZero, mustBePositive) {
                derivedStateOf {
                    val confirmed = confirmedAmount(entry.text(amount, currency), isEmptyZero)
                    confirmed != null && (confirmed > 0 || !mustBePositive)
                }
            }
            PrimaryButton(
                enabled = canConfirm,
                text = confirmLabel,
                onClick = {
                    // An amount that was not touched keeps the decimals that are not shown
                    val confirmed = if (entry.draft == null && initialAmount != null) {
                        initialAmount
                    } else {
                        confirmedAmount(entry.text(amount, currency), isEmptyZero)
                    }
                    if (confirmed != null) {
                        onAmountChanged(confirmed)
                        dismiss()
                    }
                }
            )
        },
        SecondaryActions = {
            NeutralIconButton(
                modifier = Modifier.testTag("btn_calculator"),
                onClick = { calculatorModalVisible = true }
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_custom_calculator),
                    contentDescription = stringResource(R.string.calculator)
                )
            }
            if (showPlusMinus) {
                NeutralIconButton(
                    modifier = Modifier.testTag("plus_minus"),
                    onClick = {
                        val text = entry.text(amount, currency)
                        when {
                            text.startsWith('-') -> entry.replace(text.drop(1))
                            text.isNotEmpty() -> entry.replace("-$text")
                        }
                    }
                ) {
                    Text(text = "+/\u2212", style = MaterialTheme.typography.action)
                }
            }
        }
    ) {
        val rootView = LocalView.current
        onScreenStart {
            hideKeyboard(rootView)
        }
        AmountForm(
            entry = entry,
            amount = amount,
            currency = currency,
            label = label,
            decimalCountMax = decimalCountMax,
            header = Header,
            shortcuts = Shortcuts,
            spaceAboveAmount = amountSpacerTop
        )
    }

    // Only the opened calculator follows the number
    CalculatorModal(
        visible = calculatorModalVisible,
        initialAmount = if (calculatorModalVisible) entry.value(amount).takeIf { it != 0.0 } else null,
        currency = currency,
        dismiss = {
            calculatorModalVisible = false
        },
        onCalculation = { entry.replace(it.typed(currency)) }
    )
}

/** The content of the [AmountModal]. */
@Suppress("LongParameterList")
@Composable
internal fun AmountForm(
    entry: AmountEntry,
    amount: Double,
    currency: String,
    label: String,
    modifier: Modifier = Modifier,
    decimalCountMax: Int = 2,
    header: (@Composable () -> Unit)? = null,
    shortcuts: (@Composable () -> Unit)? = null,
    spaceAboveAmount: Dp = 8.dp,
) {
    Column(modifier = modifier.padding(horizontal = 16.dp)) {
        header?.invoke()
        Spacer(Modifier.height(spaceAboveAmount))
        NumberHeader(label = label, currency = currency.ifEmpty { null }) { style, place ->
            EnteredAmount(
                modifier = place,
                entry = entry,
                amount = amount,
                currency = currency,
                style = style
            )
        }
        shortcuts?.let {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, top = 8.dp, end = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                it()
            }
        }
        Spacer(Modifier.height(16.dp))
        AmountKeypad(
            entry = entry,
            amount = amount,
            currency = currency,
            decimalCountMax = decimalCountMax
        )
    }
}

/** An amount in a form. A tap opens the amount sheet. */
@Composable
internal fun AmountSection(
    label: String,
    currency: String,
    amount: Double,
    onClick: () -> Unit,
) {
    NumberHeader(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .testTag("amount_balance"),
        label = label,
        currency = currency,
        style = MaterialTheme.typography.cardNumber,
        onClick = onClick
    ) { style, place ->
        FitAmountText(modifier = place, text = amount.format(currency), style = style)
    }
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
