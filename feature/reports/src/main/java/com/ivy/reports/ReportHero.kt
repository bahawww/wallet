package com.ivy.reports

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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ivy.design.system.FitAmountText
import com.ivy.design.system.hero
import com.ivy.design.system.heroAccent
import com.ivy.design.system.onHero
import com.ivy.legacy.utils.format
import com.ivy.legacy.utils.shortenAmount
import com.ivy.legacy.utils.shouldShortAmount
import com.ivy.ui.R
import com.ivy.ui.component.CashflowBar
import com.ivy.ui.component.CashflowTile
import com.ivy.ui.component.SpentOfIncome
import com.ivy.ui.motion.animatedLevel
import com.ivy.ui.motion.startOrigin

/** The result of the report, and how its income and expenses compare. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ReportHero(
    currency: String,
    balance: Double,
    income: Double,
    expenses: Double,
    incomeCount: Int,
    expensesCount: Int,
    onIncomeClick: () -> Unit,
    onExpensesClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.hero,
        contentColor = MaterialTheme.colorScheme.onHero
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                modifier = Modifier.padding(horizontal = 8.dp),
                text = stringResource(R.string.balance_summary),
                style = MaterialTheme.typography.titleSmall
            )
            FitAmountText(
                modifier = Modifier.padding(horizontal = 8.dp),
                text = "${if (balance > 0) "+" else ""}${balance.format(currency)} $currency",
                style = MaterialTheme.typography.headlineLargeEmphasized
            )
            Spacer(Modifier.height(12.dp))
            SpentOfIncome(
                modifier = Modifier.padding(horizontal = 8.dp),
                income = income,
                expenses = expenses
            )
            Spacer(Modifier.height(8.dp))
            val grown = animatedLevel("report-cashflow", 1f)
            val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
            CashflowBar(
                income = income,
                expenses = expenses,
                modifier = Modifier.graphicsLayer {
                    scaleX = grown()
                    transformOrigin = startOrigin(rtl)
                }
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CashflowTile(
                    label = stringResource(R.string.income),
                    amount = { shortAmountText(income, currency) },
                    supporting = pluralStringResource(R.plurals.transactions_count, incomeCount, incomeCount),
                    modifier = Modifier.weight(1f),
                    barColor = MaterialTheme.colorScheme.onHero,
                    onClick = onIncomeClick
                )
                CashflowTile(
                    label = stringResource(R.string.expenses),
                    amount = { shortAmountText(expenses, currency) },
                    supporting = pluralStringResource(R.plurals.transactions_count, expensesCount, expensesCount),
                    modifier = Modifier.weight(1f),
                    barColor = MaterialTheme.colorScheme.heroAccent,
                    onClick = onExpensesClick
                )
            }
        }
    }
}

private fun shortAmountText(amount: Double, currency: String): String {
    val number = if (shouldShortAmount(amount)) shortenAmount(amount, currency) else amount.format(currency)
    return "$number $currency"
}
