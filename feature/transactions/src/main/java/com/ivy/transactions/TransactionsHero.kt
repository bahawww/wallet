package com.ivy.transactions

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ivy.base.legacy.Transaction
import com.ivy.base.model.TransactionType
import com.ivy.design.l0_system.toComposeColor
import com.ivy.design.system.FitAmountText
import com.ivy.design.system.hero
import com.ivy.design.system.heroAccent
import com.ivy.design.system.onHero
import com.ivy.design.system.tabularNumbers
import com.ivy.legacy.ui.component.AccountIcon
import com.ivy.legacy.ui.component.CategoryIcon
import com.ivy.legacy.utils.format
import com.ivy.legacy.utils.shortenAmount
import com.ivy.legacy.utils.shouldShortAmount
import com.ivy.ui.R
import com.ivy.ui.component.CashflowBar
import com.ivy.ui.component.CashflowTile
import com.ivy.ui.component.IconShapes
import kotlin.math.absoluteValue

/** The balance of the account, or what the category cost or brought in during the period. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TransactionsHero(
    state: TransactionsState,
    onBalanceClick: () -> Unit,
    onTypeClick: (TransactionType) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isAccount = state.account != null
    val expenses = state.expenses.absoluteValue
    // One number says it all when money only goes one way
    val showParts = isAccount || (state.income != 0.0 && expenses != 0.0)
    val onlyIncome = !showParts && state.income != 0.0
    val adjustBalance = stringResource(R.string.adjust_balance)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .semantics {
                if (isAccount) onClick(label = adjustBalance, action = null)
            },
        shape = MaterialTheme.shapes.extraLargeIncreased,
        color = MaterialTheme.colorScheme.hero,
        contentColor = MaterialTheme.colorScheme.onHero,
        enabled = isAccount,
        onClick = onBalanceClick
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.padding(start = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    modifier = Modifier.weight(1f),
                    text = stringResource(
                        when {
                            showParts -> R.string.balance_summary
                            onlyIncome -> R.string.income
                            else -> R.string.expenses
                        }
                    ),
                    style = MaterialTheme.typography.titleSmall
                )
                HeroIcon(state)
            }
            FitAmountText(
                modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .testTag("balance"),
                text = when {
                    showParts -> amountText(state.balance, state.currency)
                    onlyIncome -> "+${amountText(state.income, state.currency)}"
                    else -> amountText(expenses, state.currency)
                },
                style = MaterialTheme.typography.displayMediumEmphasized
            )
            if (isAccount && state.currency != state.baseCurrency) {
                state.balanceBaseCurrency?.let { inBaseCurrency ->
                    Text(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        text = amountText(inBaseCurrency, state.baseCurrency),
                        style = MaterialTheme.typography.bodyMedium.tabularNumbers()
                    )
                }
            }
            if (showParts) {
                Spacer(Modifier.height(24.dp))
                CashflowBar(income = state.income, expenses = expenses)
                Spacer(Modifier.height(12.dp))
                CashflowTiles(state, expenses, onTypeClick.takeIf { isAccount })
            } else {
                Text(
                    modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
                    text = transactionsCount(
                        state,
                        if (onlyIncome) TransactionType.INCOME else TransactionType.EXPENSE
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

/** The rim keeps the icon visible when the user picked a color close to the one of the block. */
@Composable
private fun HeroIcon(state: TransactionsState) {
    val account = state.account
    val category = state.category
    if (account == null && category == null) return
    Box(
        modifier = Modifier
            .size(48.dp)
            .background(
                color = MaterialTheme.colorScheme.onHero,
                shape = if (account != null) IconShapes.account else IconShapes.category
            ),
        contentAlignment = Alignment.Center
    ) {
        if (account != null) {
            AccountIcon(iconName = account.icon, color = account.color.toComposeColor())
        } else if (category != null) {
            CategoryIcon(
                iconName = category.icon?.id,
                color = category.color.value.toComposeColor()
            )
        }
    }
}

@Composable
private fun CashflowTiles(
    state: TransactionsState,
    expenses: Double,
    onTypeClick: ((TransactionType) -> Unit)?,
) {
    Row(
        modifier = Modifier.height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CashflowTile(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            label = stringResource(R.string.income),
            amount = tileAmountText(state.income, state.currency),
            barColor = MaterialTheme.colorScheme.onHero,
            supporting = transactionsCount(state, TransactionType.INCOME),
            onClick = onTypeClick?.let { { it(TransactionType.INCOME) } }
        )
        CashflowTile(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            label = stringResource(R.string.expenses),
            amount = tileAmountText(expenses, state.currency),
            barColor = MaterialTheme.colorScheme.heroAccent,
            supporting = transactionsCount(state, TransactionType.EXPENSE),
            onClick = onTypeClick?.let { { it(TransactionType.EXPENSE) } }
        )
    }
}

@Composable
private fun transactionsCount(state: TransactionsState, type: TransactionType): String {
    val count = state.history.count { it is Transaction && it.type == type }
    return pluralStringResource(R.plurals.transactions_count, count, count)
}

private fun amountText(amount: Double, currency: String): String =
    "${amount.format(currency)} $currency"

private fun tileAmountText(amount: Double, currency: String): String =
    if (shouldShortAmount(amount)) {
        "${shortenAmount(amount)} $currency"
    } else {
        amountText(amount, currency)
    }

/** Adds a transaction to the account or the category of the screen. */
@Composable
internal fun QuickActions(
    showTransfer: Boolean,
    onAdd: (TransactionType) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        QuickAction(R.drawable.ic_income, stringResource(R.string.add_income)) {
            onAdd(TransactionType.INCOME)
        }
        QuickAction(R.drawable.ic_expense, stringResource(R.string.add_expense)) {
            onAdd(TransactionType.EXPENSE)
        }
        if (showTransfer) {
            QuickAction(R.drawable.ic_transfer, stringResource(R.string.transfer)) {
                onAdd(TransactionType.TRANSFER)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RowScope.QuickAction(
    icon: Int,
    text: String,
    onClick: () -> Unit,
) {
    FilledTonalButton(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight(),
        shapes = ButtonDefaults.shapes(
            shape = MaterialTheme.shapes.largeIncreased,
            pressedShape = MaterialTheme.shapes.small
        ),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(painter = painterResource(icon), contentDescription = null)
            Text(
                text = text,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
