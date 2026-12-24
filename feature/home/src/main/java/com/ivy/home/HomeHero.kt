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
import com.ivy.design.system.AnimatedAmountText
import com.ivy.design.system.hero
import com.ivy.design.system.heroAccent
import com.ivy.design.system.onHero
import com.ivy.legacy.utils.format
import com.ivy.legacy.utils.shortenAmount
import com.ivy.legacy.utils.shouldShortAmount
import com.ivy.navigation.PieChartStatisticScreen
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.ui.component.CashflowBar
import com.ivy.ui.component.CashflowTile
import com.ivy.ui.component.SpentOfIncome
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
            AnimatedAmountText(
                modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .testTag("home_balance"),
                amount = balance,
                format = { "${it.format(currency)} $currency" },
                hidden = "$HiddenAmount $currency".takeIf { hideBalance },
                style = MaterialTheme.typography.displayMediumEmphasized
            )
            // The cash flow would give the hidden numbers away
            if (!hideBalance && !hideIncome) {
                val template = stringResource(R.string.cashflow)
                AnimatedAmountText(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    amount = monthlyIncome - expenses,
                    format = {
                        template.format(if (it > 0) "+" else "", it.format(currency), currency)
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Spacer(Modifier.height(16.dp))
            val shownIncome = if (hideIncome) 0.0 else monthlyIncome
            val shownExpenses = if (hideIncome) 0.0 else expenses
            SpentOfIncome(
                modifier = Modifier.padding(horizontal = 8.dp),
                income = shownIncome,
                expenses = shownExpenses
            )
            Spacer(Modifier.height(8.dp))
            CashflowBar(income = shownIncome, expenses = shownExpenses)
            Spacer(Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CashflowTile(
                    label = stringResource(R.string.income),
                    amount = monthlyIncome,
                    format = { amountText(it, currency) },
                    hidden = HiddenAmount.takeIf { hideIncome },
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
                    amount = expenses,
                    format = { amountText(it, currency) },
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

internal fun amountText(amount: Double, currency: String): String {
    val number = if (shouldShortAmount(amount)) shortenAmount(amount, currency) else amount.format(currency)
    return "$number $currency"
}
