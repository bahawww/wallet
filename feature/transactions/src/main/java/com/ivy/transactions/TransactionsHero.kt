package com.ivy.transactions

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
import com.ivy.design.system.animateAmountAsState
import com.ivy.design.system.hero
import com.ivy.design.system.heroAccent
import com.ivy.design.system.onHero
import com.ivy.design.system.tabularNumbers
import com.ivy.legacy.ui.component.AccountIcon
import com.ivy.legacy.ui.component.CategoryIcon
import com.ivy.legacy.ui.component.pressScale
import com.ivy.legacy.utils.format
import com.ivy.legacy.utils.shortenAmount
import com.ivy.legacy.utils.shouldShortAmount
import com.ivy.ui.R
import com.ivy.ui.component.CashflowBar
import com.ivy.ui.component.CashflowTile
import com.ivy.ui.component.IconShapes
import com.ivy.ui.component.SpentOfIncome
import kotlin.math.absoluteValue
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

private const val HeroPressedScale = 0.98f
private const val ActionPressedScale = 0.94f

/** The balance of the account, or what the category cost or brought in during the period. */
@Suppress("CyclomaticComplexMethod")
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TransactionsHero(
    state: TransactionsState,
    onBalanceClick: () -> Unit,
    onTypeClick: (TransactionType) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isAccount = state.screen.accountId != null
    val expenses = state.expenses.absoluteValue
    // One number says it all when money only goes one way
    val showParts = isAccount || (state.income != 0.0 && expenses != 0.0)
    val onlyIncome = !showParts && state.income != 0.0
    val adjustBalance = stringResource(R.string.adjust_balance)
    val interactionSource = remember { MutableInteractionSource() }
    val loaded = animateFloatAsState(
        targetValue = if (state.isLoading) 0f else 1f,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "loaded"
    )
    val knownAtFirst = remember { state.balance != null }
    val fadeIn = Modifier.graphicsLayer { alpha = loaded.value }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .pressScale(interactionSource, HeroPressedScale)
            .semantics {
                if (isAccount) onClick(label = adjustBalance, action = null)
            },
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.hero,
        contentColor = MaterialTheme.colorScheme.onHero,
        enabled = isAccount,
        interactionSource = interactionSource,
        onClick = onBalanceClick
    ) {
        Column(
            modifier = Modifier
                .animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec())
                .padding(16.dp)
        ) {
            // The icon stands beside both lines, so that it does not make one of them higher
            Row(
                modifier = Modifier.padding(start = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Text(
                        modifier = if (isAccount) Modifier else fadeIn,
                        text = stringResource(
                            when {
                                showParts -> R.string.balance_summary
                                onlyIncome -> R.string.income
                                else -> R.string.expenses
                            }
                        ),
                        style = MaterialTheme.typography.titleSmall
                    )
                    HeroAmount(
                        modifier = Modifier
                            .testTag("balance")
                            .then(if (knownAtFirst) Modifier else fadeIn),
                        amount = when {
                            showParts -> state.balance
                            onlyIncome -> state.income
                            else -> expenses.takeUnless { state.isLoading }
                        },
                        currency = state.currency,
                        prefix = if (onlyIncome) "+" else ""
                    )
                    if (isAccount && state.currency != state.baseCurrency && state.baseCurrency.isNotEmpty()) {
                        state.balanceBaseCurrency?.let { BaseCurrencyAmount(it, state.baseCurrency) }
                    }
                }
                HeroIcon(state)
            }
            if (showParts) {
                Spacer(Modifier.height(12.dp))
                SpentOfIncome(
                    modifier = fadeIn.padding(horizontal = 8.dp),
                    income = state.income,
                    expenses = expenses
                )
                Spacer(Modifier.height(8.dp))
                CashflowBar(income = state.income, expenses = expenses)
                Spacer(Modifier.height(12.dp))
                CashflowTiles(
                    modifier = fadeIn,
                    state = state,
                    expenses = expenses,
                    onTypeClick = onTypeClick.takeIf { isAccount && !state.isLoading }
                )
            } else {
                Text(
                    modifier = fadeIn.padding(horizontal = 8.dp),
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

/** Keeps its place in the block while the [amount] is not known. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HeroAmount(
    amount: Double?,
    currency: String,
    prefix: String,
    modifier: Modifier = Modifier,
) {
    val text = if (amount == null) {
        ""
    } else {
        val shown by animateAmountAsState(amount, unit = prefix + currency)
        prefix + amountText(shown, currency)
    }
    FitAmountText(
        modifier = modifier,
        text = text,
        style = MaterialTheme.typography.headlineLargeEmphasized
    )
}

@Composable
private fun BaseCurrencyAmount(amount: Double, currency: String) {
    val shown by animateAmountAsState(amount, unit = currency)
    Text(
        text = amountText(shown, currency),
        style = MaterialTheme.typography.bodyMedium.tabularNumbers()
    )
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
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AmountTile(
            label = stringResource(R.string.income),
            amount = state.income,
            barColor = MaterialTheme.colorScheme.onHero,
            type = TransactionType.INCOME,
            state = state,
            onTypeClick = onTypeClick
        )
        AmountTile(
            label = stringResource(R.string.expenses),
            amount = expenses,
            barColor = MaterialTheme.colorScheme.heroAccent,
            type = TransactionType.EXPENSE,
            state = state,
            onTypeClick = onTypeClick
        )
    }
}

@Composable
private fun RowScope.AmountTile(
    label: String,
    amount: Double,
    barColor: Color,
    type: TransactionType,
    state: TransactionsState,
    onTypeClick: ((TransactionType) -> Unit)?,
) {
    // The amounts of an opening screen are not a start to count from
    val shown = animateAmountAsState(amount, unit = state.currency to state.isLoading)
    CashflowTile(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight(),
        label = label,
        amount = { tileAmountText(shown.value, state.currency) },
        barColor = barColor,
        supporting = transactionsCount(state, type),
        onClick = onTypeClick?.let { { it(type) } }
    )
}

@Composable
private fun transactionsCount(state: TransactionsState, type: TransactionType): String {
    // A list of transfers shows them as the income or the expense that they are for its accounts
    val countTransfers = state.screen.accountId == null &&
        state.screen.categoryId != null && state.screen.unspecifiedCategory == true
    val count = state.history.count {
        it is Transaction && (it.type == type || countTransfers && it.type == TransactionType.TRANSFER)
    }
    return pluralStringResource(R.plurals.transactions_count, count, count)
}

private fun amountText(amount: Double, currency: String): String =
    "${amount.format(currency)} $currency"

private fun tileAmountText(amount: Double, currency: String): String =
    if (shouldShortAmount(amount)) {
        "${shortenAmount(amount, currency)} $currency"
    } else {
        amountText(amount, currency)
    }

/** Only what the screen shows once it is added: a report can filter by more than it passes on. */
internal fun TransactionsState.quickAddTypes(): ImmutableList<TransactionType> = when {
    initWithTransactions -> persistentListOf()
    screen.accountId != null -> persistentListOf(
        TransactionType.INCOME,
        TransactionType.EXPENSE,
        TransactionType.TRANSFER
    )

    else -> screen.transactionType?.let { persistentListOf(it) }
        ?: persistentListOf(TransactionType.INCOME, TransactionType.EXPENSE)
}

/** Adds a transaction to the account or the category of the screen. */
@Composable
internal fun QuickActions(
    types: ImmutableList<TransactionType>,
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
        types.forEach { type ->
            val (icon, text) = when (type) {
                TransactionType.INCOME -> R.drawable.ic_income to R.string.add_income
                TransactionType.EXPENSE -> R.drawable.ic_expense to R.string.add_expense
                TransactionType.TRANSFER -> R.drawable.ic_transfer to R.string.transfer
            }
            QuickAction(icon, stringResource(text)) { onAdd(type) }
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
    val interactionSource = remember { MutableInteractionSource() }
    FilledTonalButton(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .pressScale(interactionSource, ActionPressedScale),
        shapes = ButtonDefaults.shapes(
            shape = MaterialTheme.shapes.largeIncreased,
            pressedShape = MaterialTheme.shapes.small
        ),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
        interactionSource = interactionSource,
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
