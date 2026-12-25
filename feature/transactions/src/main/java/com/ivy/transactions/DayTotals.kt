package com.ivy.transactions

import com.ivy.base.legacy.Transaction
import com.ivy.base.legacy.TransactionHistoryItem
import com.ivy.base.model.TransactionType
import com.ivy.wallet.domain.data.TransactionHistoryDateDivider
import java.math.BigDecimal
import java.util.UUID
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * The totals of the days as one account sees them: a transfer adds to it or takes from it. The
 * totals are in the base currency and the transfers in the one of the account.
 */
internal suspend fun List<TransactionHistoryItem>.withTransfersInTotals(
    accountId: UUID,
    toBaseCurrency: suspend (BigDecimal) -> Double,
): ImmutableList<TransactionHistoryItem> {
    val items = this
    return items.mapIndexed { index, item ->
        if (item !is TransactionHistoryDateDivider) return@mapIndexed item

        val transfers = items.subList(index + 1, items.size)
            .takeWhile { it is Transaction }
            .filterIsInstance<Transaction>()
            .filter { it.type == TransactionType.TRANSFER && it.accountId != it.toAccountId }
        val received = transfers.filter { it.toAccountId == accountId }.sumOf { it.toAmount }
        val sent = transfers.filter { it.accountId == accountId }.sumOf { it.amount }
        item.copy(
            income = item.income + received.inBaseCurrency(toBaseCurrency),
            expenses = item.expenses + sent.inBaseCurrency(toBaseCurrency)
        )
    }.toImmutableList()
}

private suspend fun BigDecimal.inBaseCurrency(toBaseCurrency: suspend (BigDecimal) -> Double): Double =
    if (signum() == 0) 0.0 else toBaseCurrency(this)
