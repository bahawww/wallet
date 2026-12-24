package com.ivy.balance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ivy.base.legacy.Theme
import com.ivy.design.system.FitAmountText
import com.ivy.design.system.hero
import com.ivy.design.system.onHero
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.data.model.Month
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.utils.format
import com.ivy.navigation.BalanceScreen
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.ui.component.LoadingState
import com.ivy.ui.component.WalletScaffold
import com.ivy.wallet.ui.theme.modal.ChoosePeriodModal
import com.ivy.wallet.ui.theme.modal.ChoosePeriodModalData
import com.ivy.wallet.ui.theme.wallet.PeriodSelector
import kotlin.math.absoluteValue

private const val LineAlpha = 0.24f

@Composable
fun BoxWithConstraintsScope.BalanceScreen(screen: BalanceScreen) {
    val viewModel: BalanceViewModel = viewModel()
    val uiState = viewModel.uiState()

    UI(
        state = uiState,
        onEvent = viewModel::onEvent
    )
}

@Composable
private fun BoxWithConstraintsScope.UI(
    state: BalanceState,
    onEvent: (BalanceEvent) -> Unit = {}
) {
    val nav = navigation()
    var choosePeriodModal: ChoosePeriodModalData? by remember { mutableStateOf(null) }

    WalletScaffold(
        title = stringResource(R.string.balance_screen_title),
        onBack = { nav.back() }
    ) { innerPadding ->
        // The view model sets the currency last, when the amounts are ready
        if (state.baseCurrencyCode.isEmpty()) {
            LoadingState(Modifier.padding(innerPadding))
            return@WalletScaffold
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(innerPadding)
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BalanceEquation(state)
            PeriodSelector(
                modifier = Modifier.fillMaxWidth(),
                period = state.period,
                onPreviousMonth = { onEvent(BalanceEvent.OnPreviousMonth) },
                onNextMonth = { onEvent(BalanceEvent.OnNextMonth) },
                onShowChoosePeriodModal = {
                    choosePeriodModal = ChoosePeriodModalData(
                        period = state.period
                    )
                }
            )
        }
    }

    ChoosePeriodModal(
        modal = choosePeriodModal,
        dismiss = {
            choosePeriodModal = null
        }
    ) {
        onEvent(BalanceEvent.OnSetPeriod(it))
    }
}

/** Current balance plus or minus the planned payments, a line, and the result below it. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BalanceEquation(state: BalanceState) {
    val currency = state.baseCurrencyCode
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.hero,
        contentColor = MaterialTheme.colorScheme.onHero
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
            Term(
                sign = "",
                label = stringResource(R.string.current_balance_label),
                amount = amountText(state.currentBalance, currency)
            )
            Spacer(Modifier.height(12.dp))
            Term(
                sign = if (state.plannedPaymentsAmount < 0) "\u2212" else "+",
                label = stringResource(R.string.planned_payments_inline),
                amount = amountText(state.plannedPaymentsAmount.absoluteValue, currency)
            )
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 12.dp),
                thickness = 2.dp,
                color = LocalContentColor.current.copy(alpha = LineAlpha)
            )
            Text(
                text = stringResource(R.string.balance_after_planned_payments),
                style = MaterialTheme.typography.titleSmall
            )
            FitAmountText(
                modifier = Modifier.fillMaxWidth(),
                text = amountText(state.balanceAfterPlannedPayments, currency),
                style = MaterialTheme.typography.headlineLargeEmphasized,
                textAlign = TextAlign.End
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Term(sign: String, label: String, amount: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            modifier = Modifier.weight(1f),
            text = label,
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.width(12.dp))
        FitAmountText(
            modifier = Modifier.weight(AmountWeight),
            text = if (sign.isEmpty()) amount else "$sign $amount",
            style = MaterialTheme.typography.titleMediumEmphasized,
            textAlign = TextAlign.End
        )
    }
}

private const val AmountWeight = 1.6f

private fun amountText(amount: Double, currency: String): String =
    "${amount.format(currency)} $currency"

@Preview
@Composable
private fun Preview(theme: Theme = Theme.LIGHT) {
    IvyWalletPreview(theme) {
        UI(
            state = BalanceState(
                period = TimePeriod(month = Month.monthsList().first(), year = 2023),
                baseCurrencyCode = "IDR",
                currentBalance = 12_450_000.0,
                plannedPaymentsAmount = -1_250_000.0,
                balanceAfterPlannedPayments = 11_200_000.0,
            )
        )
    }
}

/** For screenshot testing */
@Composable
fun BalanceScreenUiTest(isDark: Boolean) {
    val theme = when (isDark) {
        true -> Theme.DARK
        false -> Theme.LIGHT
    }
    Preview(theme)
}
