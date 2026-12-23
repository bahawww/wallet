package com.ivy.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.design.system.FitAmountText
import com.ivy.design.system.hero
import com.ivy.design.system.heroAccent
import com.ivy.design.system.onHero
import com.ivy.design.system.tabularNumbers
import com.ivy.legacy.utils.format
import com.ivy.legacy.utils.shortenAmount
import com.ivy.legacy.utils.shouldShortAmount
import com.ivy.navigation.PieChartStatisticScreen
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.ui.component.CashflowBar
import com.ivy.ui.component.CashflowTile
import kotlin.math.absoluteValue

private const val HiddenAmount = "****"

/** The balance, and how the income and the expenses of the period compare. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun HomeHero(
    currency: String,
    balance: Double,
    monthlyIncome: Double,
    monthlyExpenses: Double,
    hideBalance: Boolean,
    hideIncome: Boolean,
    onBalanceClick: () -> Unit,
    onHiddenBalanceClick: () -> Unit,
    onHiddenIncomeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val nav = navigation()
    val expenses = monthlyExpenses.absoluteValue
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = MaterialTheme.shapes.extraLargeIncreased,
        color = MaterialTheme.colorScheme.hero,
        contentColor = MaterialTheme.colorScheme.onHero,
        onClick = if (hideBalance) onHiddenBalanceClick else onBalanceClick
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                modifier = Modifier.padding(start = 8.dp, top = 8.dp, end = 8.dp),
                text = stringResource(R.string.total_balance),
                style = MaterialTheme.typography.titleSmall
            )
            FitAmountText(
                modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .testTag("home_balance"),
                text = "${if (hideBalance) HiddenAmount else balance.format(currency)} $currency",
                style = MaterialTheme.typography.displayMediumEmphasized
            )
            // The cash flow would give the hidden numbers away
            if (!hideBalance && !hideIncome) {
                val cashflow = monthlyIncome - expenses
                Text(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    text = stringResource(
                        R.string.cashflow,
                        if (cashflow > 0) "+" else "",
                        cashflow.format(currency),
                        currency,
                    ),
                    style = MaterialTheme.typography.bodyMedium.tabularNumbers()
                )
            }

            Spacer(Modifier.height(24.dp))
            CashflowBar(
                income = if (hideIncome) 0.0 else monthlyIncome,
                expenses = if (hideIncome) 0.0 else expenses
            )
            Spacer(Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CashflowTile(
                    label = stringResource(R.string.income),
                    amount = if (hideIncome) HiddenAmount else amountText(monthlyIncome, currency),
                    barColor = MaterialTheme.colorScheme.onHero,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_card_income")
                ) {
                    if (hideIncome) {
                        onHiddenIncomeClick()
                    } else {
                        nav.navigateTo(PieChartStatisticScreen(type = TransactionType.INCOME))
                    }
                }
                CashflowTile(
                    label = stringResource(R.string.expenses),
                    amount = amountText(expenses, currency),
                    barColor = MaterialTheme.colorScheme.heroAccent,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_card_expense")
                ) {
                    nav.navigateTo(PieChartStatisticScreen(type = TransactionType.EXPENSE))
                }
            }
        }
    }
}

private fun amountText(amount: Double, currency: String): String {
    val number = if (shouldShortAmount(amount)) shortenAmount(amount) else amount.format(currency)
    return "$number $currency"
}
