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
import com.ivy.base.model.TransactionType
import com.ivy.legacy.data.AppBaseData
import com.ivy.legacy.data.LegacyDueSection
import com.ivy.legacy.ui.component.listItemMotion
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.Navigation
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.ui.component.EmptyState
import com.ivy.wallet.domain.data.TransactionHistoryDateDivider
import java.util.UUID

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
    /** Less than all while the rows come in one by one */
    historyRows: Int = Int.MAX_VALUE,
    /** Set in the list of one account */
    forAccount: UUID? = null,
    /** With descriptions and tags */
    showDetails: Boolean = false,
    shouldShowAccountSpecificColorInTransactions: Boolean,
    onPayOrGet: (Transaction) -> Unit,
    setUpcomingExpanded: (Boolean) -> Unit,
    setOverdueExpanded: (Boolean) -> Unit,
    onSkipTransaction: (Transaction) -> Unit = {},
    onSkipAllTransactions: (List<Transaction>) -> Unit = {}
) {
    val keys = ItemKeys()

    upcomingSection(
        keys = keys,
        baseData = baseData,
        forAccount = forAccount,
        upcoming = upcoming,
        currency = dueCurrency,
        shouldShowAccountSpecificColorInTransactions = shouldShowAccountSpecificColorInTransactions,
        onPayOrGet = onPayOrGet,
        onSkipTransaction = onSkipTransaction,
        setExpanded = setUpcomingExpanded
    )

    overdueSection(
        keys = keys,
        baseData = baseData,
        forAccount = forAccount,
        overdue = overdue,
        currency = dueCurrency,

        onPayOrGet = onPayOrGet,
        onSkipTransaction = onSkipTransaction,
        onSkipAllTransactions = onSkipAllTransactions,
        shouldShowAccountSpecificColorInTransactions = shouldShowAccountSpecificColorInTransactions,
        setExpanded = setOverdueExpanded
    )

    historySection(
        keys = keys,
        baseData = baseData,
        forAccount = forAccount,
        showDetails = showDetails,

        history = history,
        maxRows = historyRows,
        shouldShowAccountSpecificColorInTransactions = shouldShowAccountSpecificColorInTransactions,
        onPayOrGet = onPayOrGet
    )

    if (
        (upcoming == null || upcoming.trns.isEmpty()) &&
        (overdue == null || overdue.trns.isEmpty()) &&
        history.isEmpty()
    ) {
        item(key = "trns_empty") {
            Box(listItemMotion()) {
                EmptyState(
                    icon = R.drawable.ic_notransactions,
                    title = emptyStateTitle,
                    text = emptyStateText
                )
            }
        }
    }

    item(key = "trns_end") {
        Spacer(Modifier.height(lastItemSpacer))
    }
}

private fun LazyListScope.upcomingSection(
    keys: ItemKeys,
    baseData: AppBaseData,
    forAccount: UUID?,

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
                modifier = listItemMotion(),
                expanded = upcoming.expanded,
                setExpanded = setExpanded,
                title = stringRes(R.string.upcoming),
                titleColor = MaterialTheme.colorScheme.onSurface,
                baseCurrency = currency,
                income = upcoming.stats.income.toDouble(),
                expenses = upcoming.stats.expense.abs().toDouble()
            )
        }

        if (upcoming.expanded) {
            trnItems(
                keys = keys,
                baseData = baseData,
                forAccount = forAccount,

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
    keys: ItemKeys,
    baseData: AppBaseData,
    forAccount: UUID?,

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
                modifier = listItemMotion(),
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
            item(key = "overdue_skip_all") {
                Box(
                    modifier = listItemMotion()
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
                keys = keys,
                baseData = baseData,
                forAccount = forAccount,

                transactions = overdue.trns,
                shouldShowAccountSpecificColorInTransactions = shouldShowAccountSpecificColorInTransactions,
                onPayOrGet = onPayOrGet,
                onSkipTransaction = onSkipTransaction
            )
        }
    }
}

private fun LazyListScope.trnItems(
    keys: ItemKeys,
    baseData: AppBaseData,
    forAccount: UUID?,

    transactions: List<Transaction>,
    shouldShowAccountSpecificColorInTransactions: Boolean,
    onPayOrGet: (Transaction) -> Unit,
    onSkipTransaction: (Transaction) -> Unit,
) {
    val rowKeys = transactions.map { keys.unique(it.id.toString()) }
    itemsIndexed(
        items = transactions,
        key = { index, _ -> rowKeys[index] },
        contentType = { _, _ -> TransactionRow }
    ) { index, transaction ->
        val nav = navigation()
        TransactionCard(
            modifier = listItemMotion(),
            baseData = baseData,
            forAccount = forAccount,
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
    keys: ItemKeys,
    baseData: AppBaseData,
    forAccount: UUID?,
    showDetails: Boolean,

    history: List<TransactionHistoryItem>,
    maxRows: Int,
    shouldShowAccountSpecificColorInTransactions: Boolean,

    onPayOrGet: (Transaction) -> Unit
) {
    if (history.isEmpty()) return

    // Each day is one connected group
    val rows = history.withPlaceInDay(withTransfers = forAccount != null)
    val rowKeys = rows.map { row ->
        keys.unique(
            when (val item = row.item) {
                is Transaction -> item.id.toString()
                is TransactionHistoryDateDivider -> item.date.toString()
                else -> "unknown"
            }
        )
    }
    items(
        count = rows.size.coerceAtMost(maxRows),
        key = { rowKeys[it] },
        contentType = { if (rows[it].item is Transaction) TransactionRow else DateRow }
    ) { position ->
        val row = rows[position]
        when (val item = row.item) {
            is Transaction -> {
                val nav = navigation()
                TransactionCard(
                    modifier = listItemMotion(),
                    baseData = baseData,
                    forAccount = forAccount,
                    showDetails = showDetails,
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
                    modifier = listItemMotion(),
                    date = item.date,
                    baseCurrency = baseData.baseCurrency,
                    // The total of one transaction would only repeat its amount
                    total = (item.income - item.expenses).takeIf { row.count > 1 }
                )
            }
        }
    }
}

// A row that scrolls in reuses one of the same type that scrolled out
private const val TransactionRow = "transaction"
private const val DateRow = "date"

/** A lazy list crashes on a repeated key, so a second occurrence gets a suffix. */
internal class ItemKeys {
    private val used = mutableSetOf<String>()

    fun unique(base: String): String {
        var key = base
        var repeat = 1
        while (!used.add(key)) key = "$base#${repeat++}"
        return key
    }
}

/**
 * A history item and its place among the transactions of the same day. For a date, [count] is the
 * number of transactions that its total is about.
 */
@Immutable
internal data class HistoryRow(
    val item: TransactionHistoryItem,
    val index: Int,
    val count: Int,
)

/** Transfers only change a total in the list of one account ([withTransfers]). */
internal fun List<TransactionHistoryItem>.withPlaceInDay(withTransfers: Boolean): List<HistoryRow> {
    val rows = mutableListOf<HistoryRow>()
    var dayStart = 0
    while (dayStart < size) {
        val item = this[dayStart]
        if (item !is Transaction) {
            var inTotal = 0
            var next = dayStart + 1
            while (next < size) {
                val transaction = this[next++] as? Transaction ?: break
                if (withTransfers || transaction.type != TransactionType.TRANSFER) inTotal++
            }
            rows += HistoryRow(item, index = 0, count = inTotal)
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
