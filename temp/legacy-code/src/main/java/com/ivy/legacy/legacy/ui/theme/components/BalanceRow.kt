package com.ivy.wallet.ui.theme.components

import com.ivy.design.system.FitAmountText
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.ivy.design.l0_system.style
import com.ivy.design.system.tabularNumbers
import com.ivy.legacy.IvyWalletComponentPreview
import com.ivy.legacy.utils.format
import com.ivy.legacy.utils.shortenAmount
import com.ivy.legacy.utils.shouldShortAmount

@Composable
fun BalanceRowMedium(
    currency: String,
    balance: Double,
    modifier: Modifier = Modifier,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    balanceAmountPrefix: String? = null,
    currencyUpfront: Boolean = false,
    shortenBigNumbers: Boolean = false,
    hiddenMode: Boolean = false,
) {
    BalanceRow(
        modifier = modifier,

        textColor = textColor,
        currency = currency,
        balance = balance,
        hiddenMode = hiddenMode,
        balanceFontSize = 26.sp,

        balanceAmountPrefix = balanceAmountPrefix,
        currencyUpfront = currencyUpfront,
        shortenBigNumbers = shortenBigNumbers
    )
}

@Composable
fun BalanceRowMini(
    currency: String,
    balance: Double,
    modifier: Modifier = Modifier,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    balanceAmountPrefix: String? = null,
    currencyUpfront: Boolean = false,
    shortenBigNumbers: Boolean = false,
    hiddenMode: Boolean = false,
) {
    BalanceRow(
        modifier = modifier,

        textColor = textColor,
        currency = currency,
        balance = balance,
        hiddenMode = hiddenMode,
        balanceFontSize = 22.sp,

        balanceAmountPrefix = balanceAmountPrefix,
        currencyUpfront = currencyUpfront,
        shortenBigNumbers = shortenBigNumbers
    )
}

@Composable
fun BalanceRow(
    currency: String,
    balance: Double,
    modifier: Modifier = Modifier,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    hiddenMode: Boolean = false,
    balanceFontSize: TextUnit? = null,
    currencyUpfront: Boolean = false,
    balanceAmountPrefix: String? = null,
    shortenBigNumbers: Boolean = false,
) {
    val balanceText = when {
        hiddenMode -> "****"
        shortenBigNumbers && shouldShortAmount(balance) ->
            balanceAmountPrefix.orEmpty() + shortenAmount(balance, currency)

        else -> balanceAmountPrefix.orEmpty() + balance.format(currency)
    }
    val balanceStyle = MaterialTheme.typography.displaySmall.tabularNumbers().let { style ->
        if (balanceFontSize != null) style.copy(fontSize = balanceFontSize) else style
    }

    FitAmountText(
        modifier = modifier,
        text = if (currencyUpfront) "$currency $balanceText" else "$balanceText $currency",
        style = balanceStyle,
        color = textColor
    )
}

@Preview
@Composable
private fun Preview_Default() {
    IvyWalletComponentPreview {
        BalanceRow(
            textColor = MaterialTheme.colorScheme.onSurface,
            currency = "BGN",
            balance = 3520000.60,
            balanceAmountPrefix = null,
            shortenBigNumbers = true
        )
    }
}

@Preview
@Composable
private fun Preview_Medium() {
    IvyWalletComponentPreview {
        BalanceRowMedium(
            textColor = MaterialTheme.colorScheme.onSurface,
            currency = "BGN",
            balance = 3520.60,
            balanceAmountPrefix = null
        )
    }
}

@Preview
@Composable
private fun Preview_Mini() {
    IvyWalletComponentPreview {
        BalanceRowMini(
            textColor = MaterialTheme.colorScheme.onSurface,
            currency = "BGN",
            balance = 3520.60,
            balanceAmountPrefix = null,
            shortenBigNumbers = true
        )
    }
}