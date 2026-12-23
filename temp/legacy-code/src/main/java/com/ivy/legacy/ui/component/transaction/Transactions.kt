package com.ivy.legacy.ui.component.transaction

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.base.legacy.Transaction
import com.ivy.base.legacy.TransactionHistoryItem
import com.ivy.base.legacy.stringRes
import com.ivy.design.system.warning
import com.ivy.legacy.data.AppBaseData
import com.ivy.legacy.data.LegacyDueSection
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.Navigation
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.ui.component.EmptyState
import com.ivy.wallet.domain.data.TransactionHistoryDateDivider

@Deprecated("Old design system. Use `:ivy-design` and Material3")
fun LazyListScope.transactions(
    baseData: AppBaseData,

    upcoming: LegacyDueSection?,
    overdue: LegacyDueSection?,
    history: List<TransactionHistoryItem>,

    emptyStateTitle: String = stringRes(R.string.no_transactions),
    emptyStateText: String,

    /** Of the upcoming and the overdue totals */
    dueCurrency: String = baseData.baseCurrency,
    /** By default, room for the navigation bar and the FAB that the main screen draws over the list */
    lastItemSpacer: Dp = 180.dp,
    shouldShowAccountSpecificColorInTransactions: Boolean,
    onPayOrGet: (Transaction) -> Unit,
    setUpcomingExpanded: (Boolean) -> Unit,
    setOverdueExpanded: (Boolean) -> Unit,
    onSkipTransaction: (Transaction) -> Unit = {},
    onSkipAllTransactions: (List<Transaction>) -> Unit = {}
) {
    upcomingSection(
        baseData = baseData,
        upcoming = upcoming,
        currency = dueCurrency,
        shouldShowAccountSpecificColorInTransactions = shouldShowAccountSpecificColorInTransactions,
        onPayOrGet = onPayOrGet,
        onSkipTransaction = onSkipTransaction,
        setExpanded = setUpcomingExpanded
    )

    overdueSection(
        baseData = baseData,
        overdue = overdue,
        currency = dueCurrency,

        onPayOrGet = onPayOrGet,
        onSkipTransaction = onSkipTransaction,
        onSkipAllTransactions = onSkipAllTransactions,
        shouldShowAccountSpecificColorInTransactions = shouldShowAccountSpecificColorInTransactions,
        setExpanded = setOverdueExpanded
    )

    historySection(
        baseData = baseData,

        history = history,
        shouldShowAccountSpecificColorInTransactions = shouldShowAccountSpecificColorInTransactions,
        onPayOrGet = onPayOrGet
    )

    if (
        (upcoming == null || upcoming.trns.isEmpty()) &&
        (overdue == null || overdue.trns.isEmpty()) &&
        history.isEmpty()
    ) {
        item {
            EmptyState(
                icon = R.drawable.ic_notransactions,
                title = emptyStateTitle,
                text = emptyStateText
            )
        }
    }

    item {
        Spacer(Modifier.height(lastItemSpacer))
    }
}

private fun LazyListScope.upcomingSection(
    baseData: AppBaseData,

    upcoming: LegacyDueSection?,
    currency: String,
    shouldShowAccountSpecificColorInTransactions: Boolean,
    onPayOrGet: (Transaction) -> Unit,
    onSkipTransaction: (Transaction) -> Unit,
    setExpanded: (Boolean) -> Unit
) {
    if (upcoming == null) return // guard

    if (upcoming.trns.isNotEmpty()) {
        item(
            key = "upcoming_section"
        ) {
            SectionDivider(
                expanded = upcoming.expanded,
                setExpanded = setExpanded,
                title = stringRes(R.string.upcoming),
                titleColor = MaterialTheme.colorScheme.warning,
                baseCurrency = currency,
                income = upcoming.stats.income.toDouble(),
                expenses = upcoming.stats.expense.abs().toDouble()
            )
        }

        if (upcoming.expanded) {
            trnItems(
                baseData = baseData,

                transactions = upcoming.trns,
                shouldShowAccountSpecificColorInTransactions = shouldShowAccountSpecificColorInTransactions,
                onPayOrGet = onPayOrGet,
                onSkipTransaction = onSkipTransaction
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun LazyListScope.overdueSection(
    baseData: AppBaseData,

    overdue: LegacyDueSection?,
    currency: String,
    shouldShowAccountSpecificColorInTransactions: Boolean,
    onPayOrGet: (Transaction) -> Unit,
    onSkipTransaction: (Transaction) -> Unit,
    onSkipAllTransactions: (List<Transaction>) -> Unit,
    setExpanded: (Boolean) -> Unit
) {
    if (overdue == null) return

    if (overdue.trns.isNotEmpty()) {
        item(
            key = "overdue_section"
        ) {
            SectionDivider(
                expanded = overdue.expanded,
                setExpanded = setExpanded,
                title = stringRes(R.string.overdue),
                titleColor = MaterialTheme.colorScheme.error,
                baseCurrency = currency,
                income = overdue.stats.income.toDouble(),
                expenses = overdue.stats.expense.abs().toDouble()
            )
        }

        if (overdue.expanded) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    TextButton(
                        shapes = ButtonDefaults.shapes(),
                        onClick = { onSkipAllTransactions(overdue.trns) }
                    ) {
                        Text(stringResource(R.string.skip_all))
                    }
                }
            }

            trnItems(
                baseData = baseData,

                transactions = overdue.trns,
                shouldShowAccountSpecificColorInTransactions = shouldShowAccountSpecificColorInTransactions,
                onPayOrGet = onPayOrGet,
                onSkipTransaction = onSkipTransaction
            )
        }
    }
}

private fun LazyListScope.trnItems(
    baseData: AppBaseData,

    transactions: List<Transaction>,
    shouldShowAccountSpecificColorInTransactions: Boolean,
    onPayOrGet: (Transaction) -> Unit,
    onSkipTransaction: (Transaction) -> Unit,
) {
    itemsIndexed(
        items = transactions,
        key = { _, transaction -> transaction.id }
    ) { index, transaction ->
        val nav = navigation()
        TransactionCard(
            modifier = Modifier.groupGap(isFirst = index == 0),
            baseData = baseData,
            index = index,
            count = transactions.size,

            transaction = transaction,
            shouldShowAccountSpecificColorInTransactions = shouldShowAccountSpecificColorInTransactions,
            onPayOrGet = onPayOrGet,
            onSkipTransaction = onSkipTransaction
        ) { trn ->
            onTransactionClick(
                nav = nav,
                transaction = trn
            )
        }
    }
}

private fun LazyListScope.historySection(
    baseData: AppBaseData,

    history: List<TransactionHistoryItem>,
    shouldShowAccountSpecificColorInTransactions: Boolean,

    onPayOrGet: (Transaction) -> Unit
) {
    if (history.isEmpty()) return

    // Each day is one connected group
    val rows = history.withPlaceInDay()
    itemsIndexed(
        items = rows,
        key = { index, row ->
            when (val item = row.item) {
                is Transaction -> item.id.toString()
                is TransactionHistoryDateDivider -> item.date.toString()
                else -> "unknown_$index"
            }
        }
    ) { _, row ->
        when (val item = row.item) {
            is Transaction -> {
                val nav = navigation()
                TransactionCard(
                    modifier = Modifier.groupGap(isFirst = row.index == 0),
                    baseData = baseData,
                    index = row.index,
                    count = row.count,

                    transaction = item,
                    shouldShowAccountSpecificColorInTransactions = shouldShowAccountSpecificColorInTransactions,
                    onPayOrGet = onPayOrGet
                ) { trn ->
                    onTransactionClick(
                        nav = nav,
                        transaction = trn
                    )
                }
            }

            is TransactionHistoryDateDivider -> {
                HistoryDateDivider(
                    date = item.date,
                    baseCurrency = baseData.baseCurrency,
                    income = item.income,
                    expenses = item.expenses
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun Modifier.groupGap(isFirst: Boolean): Modifier =
    if (isFirst) this else padding(top = ListItemDefaults.SegmentedGap)

/** A history item and its place among the transactions of the same day. */
@Immutable
internal data class HistoryRow(
    val item: TransactionHistoryItem,
    val index: Int,
    val count: Int,
)

internal fun List<TransactionHistoryItem>.withPlaceInDay(): List<HistoryRow> {
    val rows = mutableListOf<HistoryRow>()
    var dayStart = 0
    while (dayStart < size) {
        val item = this[dayStart]
        if (item !is Transaction) {
            rows += HistoryRow(item, index = 0, count = 1)
            dayStart++
            continue
        }
        var dayEnd = dayStart
        while (dayEnd < size && this[dayEnd] is Transaction) dayEnd++
        for (position in dayStart until dayEnd) {
            rows += HistoryRow(this[position], index = position - dayStart, count = dayEnd - dayStart)
        }
        dayStart = dayEnd
    }
    return rows
}

private fun onTransactionClick(
    nav: Navigation,
    transaction: Transaction
) {
    nav.navigateTo(
        EditTransactionScreen(
            initialTransactionId = transaction.id,
            type = transaction.type
        )
    )
}
