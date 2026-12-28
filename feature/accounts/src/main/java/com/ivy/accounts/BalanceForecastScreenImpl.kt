package com.ivy.accounts

import androidx.compose.runtime.Composable
import com.ivy.base.model.TransactionType
import com.ivy.navigation.BalanceForecastScreen
import com.ivy.navigation.EditPlannedScreen
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel

@Composable
fun BalanceForecastScreenImpl(screen: BalanceForecastScreen) {
    val viewModel: BalanceForecastViewModel = screenScopedViewModel()
    val state = viewModel.uiState()
    val nav = navigation()
    BalanceForecastUi(
        state = state,
        start = screen.month,
        onEvent = viewModel::onEvent,
        onBack = { nav.back() },
        onBill = { bill ->
            val type = if (bill.isIncome) TransactionType.INCOME else TransactionType.EXPENSE
            val ruleId = bill.ruleId
            nav.navigateTo(
                if (ruleId != null) {
                    EditPlannedScreen(plannedPaymentRuleId = ruleId, type = type)
                } else {
                    EditTransactionScreen(initialTransactionId = bill.id, type = type)
                }
            )
        },
        onAdd = {
            nav.navigateTo(
                EditPlannedScreen(plannedPaymentRuleId = null, type = TransactionType.EXPENSE)
            )
        },
    )
}
