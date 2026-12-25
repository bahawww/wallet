package com.ivy.transactions

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.design.system.FitAmountText
import com.ivy.design.system.income
import com.ivy.design.system.numberLabel
import com.ivy.design.system.pairNumber
import com.ivy.legacy.ui.component.transaction.Minus
import com.ivy.legacy.utils.format
import com.ivy.ui.R
import com.ivy.ui.component.NeutralButton
import com.ivy.ui.component.NumberHeader
import com.ivy.ui.component.WalletCard
import kotlin.math.abs

/** The number that the screen is about. */
@Immutable
internal data class HeaderTotal(
    @param:StringRes val label: Int,
    /** Null until it is known. */
    val amount: Double?,
)

internal val TransactionsState.isOfAccount: Boolean get() = screen.accountId != null

/** With one direction only, the total says it all. */
internal val TransactionsState.hasBothDirections: Boolean
    get() = isOfAccount || (income != 0.0 && expenses != 0.0)

/** The balance of the account, or what the category cost or brought in during the period. */
internal val TransactionsState.total: HeaderTotal
    get() = when {
        hasBothDirections -> HeaderTotal(R.string.balance_summary, balance)
        income != 0.0 -> HeaderTotal(R.string.income, income)
        else -> HeaderTotal(R.string.expenses, abs(expenses).takeUnless { isLoading })
    }

/** A tap on the balance of an account corrects it. */
@Composable
internal fun TransactionsHeader(
    state: TransactionsState,
    onBalanceClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val total = state.total
    val isKnown = state.isOfAccount || !state.isLoading
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (state.isOfAccount) {
                    Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(
                            onClickLabel = stringResource(R.string.adjust_balance),
                            role = Role.Button,
                            onClick = onBalanceClick
                        )
                } else {
                    Modifier
                }
            )
    ) {
        NumberHeader(
            // Which total of a category it is depends on its transactions
            label = if (isKnown) stringResource(total.label) else "",
            currency = state.currency.takeIf { state.isOfAccount }
        ) { style, place ->
            FitAmountText(
                modifier = place.testTag("balance"),
                text = total.amount?.let { amountText(it, state.currency) }.orEmpty(),
                style = style
            )
        }
        if (state.isOfAccount && state.currency != state.baseCurrency) {
            state.balanceBaseCurrency?.let {
                BalanceNote("${amountText(it, state.baseCurrency)} ${state.baseCurrency}")
            }
        }
        if (state.account?.includeInBalance == false) {
            BalanceNote(stringResource(R.string.not_in_total_balance))
        }
    }
}

@Composable
private fun BalanceNote(text: String) {
    Text(
        modifier = Modifier.padding(horizontal = 8.dp),
        text = text,
        style = MaterialTheme.typography.numberLabel,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** Next to each other, or below when the text of one does not fit in the half of the width. */
@Composable
internal fun AccountActions(
    onTransfer: () -> Unit,
    onAdjustBalance: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Layout(
        modifier = modifier,
        content = {
            NeutralButton(
                text = stringResource(R.string.transfer),
                icon = R.drawable.ic_custom_transfer,
                onClick = onTransfer
            )
            NeutralButton(
                text = stringResource(R.string.account_adjust),
                icon = com.ivy.transactions.R.drawable.ic_adjust,
                onClick = onAdjustBalance
            )
        }
    ) { buttons, constraints ->
        val gap = 8.dp.roundToPx()
        val half = (constraints.maxWidth - gap) / 2
        val fits = buttons.all { it.maxIntrinsicWidth(constraints.maxHeight) <= half }
        val width = if (fits) half else constraints.maxWidth
        val (first, second) = buttons.map {
            it.measure(constraints.copy(minWidth = width, maxWidth = width))
        }
        if (fits) {
            layout(constraints.maxWidth, maxOf(first.height, second.height)) {
                first.placeRelative(0, 0)
                second.placeRelative(constraints.maxWidth - width, 0)
            }
        } else {
            layout(constraints.maxWidth, first.height + gap + second.height) {
                first.placeRelative(0, 0)
                second.placeRelative(0, first.height + gap)
            }
        }
    }
}

/** What came in and went out during the period. */
@Composable
internal fun MoneyInAndOut(
    state: TransactionsState,
    onTypeClick: ((TransactionType) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val expenses = abs(state.expenses)
    WalletCard(modifier) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            Direction(
                label = if (state.isThisMonth) R.string.money_in_this_month else R.string.money_in,
                amount = (if (state.income > 0) "+" else "") + state.income.format(state.currency),
                color = if (state.income > 0) colors.income else colors.onSurface,
                isLoading = state.isLoading,
                padding = PaddingValues(start = 16.dp, top = 16.dp, end = 8.dp, bottom = 14.dp),
                onClick = onTypeClick?.let { { it(TransactionType.INCOME) } }
            )
            Direction(
                label = if (state.isThisMonth) R.string.money_out_this_month else R.string.money_out,
                amount = (if (expenses > 0) Minus else "") + expenses.format(state.currency),
                color = colors.onSurface,
                isLoading = state.isLoading,
                padding = PaddingValues(start = 8.dp, top = 16.dp, end = 16.dp, bottom = 14.dp),
                onClick = onTypeClick?.let { { it(TransactionType.EXPENSE) } }
            )
        }
    }
}

@Composable
private fun RowScope.Direction(
    @StringRes label: Int,
    amount: String,
    color: Color,
    isLoading: Boolean,
    padding: PaddingValues,
    onClick: (() -> Unit)?,
) {
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(padding),
        // The amounts stay on one line when only one of the labels wraps
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = stringResource(label),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FitAmountText(
            modifier = Modifier.padding(top = 1.dp),
            text = if (isLoading) "" else amount,
            style = MaterialTheme.typography.pairNumber,
            color = color
        )
    }
}

internal fun amountText(amount: Double, currency: String): String =
    (if (amount < 0) Minus else "") + abs(amount).format(currency)
