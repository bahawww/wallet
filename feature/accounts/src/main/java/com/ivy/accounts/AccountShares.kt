package com.ivy.accounts

import com.ivy.ui.kit.model.AccountUi
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

private const val Percent = 100

/** A row of "Total saldo": [value] is in the base currency, null without a rate. */
internal class Share(val account: AccountUi, val value: Double?) {
    /** Only an account with money has a part of the line. */
    val amount: Double get() = value?.coerceAtLeast(0.0) ?: 0.0
}

/** The pieces of the line, from the largest one. */
internal const val MostPieces = 4

/** The largest balance first, those without a rate at the end. */
internal fun shares(accounts: List<AccountUi>, baseCurrency: String): ImmutableList<Share> =
    accounts
        .map { Share(it, if (it.currency == baseCurrency) it.balance else it.converted) }
        .sortedWith(compareBy<Share> { it.value == null }.thenByDescending { it.value ?: 0.0 })
        .toImmutableList()

/** The parts of the line as fractions of all money. With more than four the last one holds the rest. */
internal fun pieces(shares: List<Share>): ImmutableList<Double> {
    val amounts = shares.map { it.amount }.filter { it > 0 }
    val sum = amounts.sum()
    val joined = if (amounts.size > MostPieces) {
        amounts.take(MostPieces - 1) + amounts.drop(MostPieces - 1).sum()
    } else {
        amounts
    }
    return joined.map { it / sum }.toImmutableList()
}

/** Rounded, null for an account without a part. 0 means "<1%". */
internal fun percent(share: Share, shares: List<Share>): Int? {
    if (share.amount <= 0) return null
    val exact = share.amount / shares.sumOf { it.amount } * Percent
    return if (exact < 1) 0 else exact.roundToInt()
}
