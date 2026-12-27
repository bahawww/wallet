// The name of the spec, not of the one class in it
@file:Suppress("Filename")

package com.ivy.domain.money

import java.math.BigDecimal
import java.util.UUID

/** The cards in the wallet of Beranda, from front to back. [rest] = the accounts of the card "Lainnya", behind them. */
data class WalletCards(val shown: List<UUID>, val rest: List<UUID>)

/**
 * [sorted] = the accounts that belong in the wallet, in the order of `AccountOrder.sorted`. Above four:
 * the three with the most money stay. [balances] null (still loading) = the first three of [last],
 * `accounts_last_order`; without it the first three.
 */
fun walletCards(sorted: List<UUID>, balances: Map<UUID, BigDecimal>?, last: List<UUID>): WalletCards {
    if (sorted.size <= MostCards) return WalletCards(sorted, emptyList())
    val byMoney = balances?.let { known -> sorted.sortedByDescending { known[it] ?: BigDecimal.ZERO } }
        ?: sorted.sortedBy { account -> last.indexOf(account).takeIf { it >= 0 } ?: last.size }
    val (shown, rest) = sorted.partition(byMoney.take(MostCards - 1).toSet()::contains)
    return WalletCards(shown, rest)
}

private const val MostCards = 4
