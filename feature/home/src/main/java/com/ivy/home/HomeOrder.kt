package com.ivy.home

import com.ivy.domain.money.PeriodRules
import com.ivy.domain.money.walletCards
import com.ivy.legacy.WalletSnapshot
import com.ivy.ui.kit.model.AccountUi
import com.ivy.ui.kit.model.KitPeriod
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID
import kotlinx.collections.immutable.toImmutableList

/**
 * Applies a live [WalletSnapshot] from Accounts onto [state] synchronously so the first frame of
 * returning to Home already draws the updated order (and, for a current period, updated card
 * membership) without waiting for an asynchronous reload.
 */
internal fun applyWalletSnapshot(
    state: HomeState,
    snapshot: WalletSnapshot?,
    today: LocalDate,
    homeLoadSeq: Long = 0L,
): HomeState {
    val fullAccounts = snapshot?.accounts
    val ratedIds = snapshot?.ratedIds
    val hasFreshBalances = snapshot != null && snapshot.balancesSeq >= homeLoadSeq
    return when {
        snapshot == null || state.isLoading -> state
        state.isCurrentPeriod(today) && hasFreshBalances && fullAccounts != null && ratedIds != null ->
            state.withFullSnapshot(snapshot, fullAccounts, ratedIds)
        else -> state.withReorderedOnly(snapshot)
    }
}

private fun HomeState.isCurrentPeriod(today: LocalDate): Boolean =
    period == KitPeriod.Month(PeriodRules(startDay).monthOf(today))

private fun HomeState.withReorderedOnly(snapshot: WalletSnapshot): HomeState {
    val rank = snapshot.orderedIds.withIndex().associate { it.value to it.index }
    val newCards = cards.sortedBy { rank[it.id] ?: rank.size }
    val newAccounts = accounts.sortedBy { rank[it.id] ?: rank.size }
    val cardsSame = newCards.indices.all { newCards[it].id == cards[it].id }
    val accountsSame = newAccounts.indices.all { newAccounts[it].id == accounts[it].id }
    return if (cardsSame && accountsSame) {
        this
    } else {
        copy(
            cards = newCards.toImmutableList(),
            accounts = newAccounts.toImmutableList(),
        )
    }
}

private fun HomeState.withFullSnapshot(
    snapshot: WalletSnapshot,
    fullAccounts: List<AccountUi>,
    ratedIds: Set<UUID>,
): HomeState {
    val rank = snapshot.orderedIds.withIndex().associate { it.value to it.index }
    val sorted = fullAccounts.sortedBy { rank[it.id] ?: rank.size }
    val inTotal = sorted.filter { it.isInTotal && it.id in ratedIds }
    val inBase = balancesInBase(inTotal, snapshot.baseCurrency)
    val split = walletCards(
        sorted = inTotal.map { it.id },
        balances = inBase,
        last = snapshot.orderedIds,
    )
    val byId = inTotal.associateBy { it.id }
    val newCards = split.shown.mapNotNull(byId::get).map { it.forHome(snapshot.unfilled) }.toImmutableList()
    val newOthers = otherCards(split.rest.mapNotNull(byId::get), inBase, snapshot)
    val newTotal = sumIncluded(inTotal, inBase, snapshot)
    val newAccounts = sorted.map { it.forHome(snapshot.unfilled) }.toImmutableList()
    val unchanged = newCards == cards &&
        newAccounts == accounts &&
        newOthers == others &&
        newTotal == total
    return if (unchanged) {
        this
    } else {
        copy(
            cards = newCards,
            others = newOthers,
            total = newTotal,
            accounts = newAccounts,
            isNewApp = snapshot.isNewApp,
            hasNoBalance = snapshot.isNewApp && inTotal.isNotEmpty() && inTotal.all { it.id in snapshot.unfilled },
            accountToFill = inTotal.lastOrNull { snapshot.isNewApp && it.id in snapshot.unfilled }
                ?.forHome(snapshot.unfilled),
        )
    }
}

private fun balancesInBase(accounts: List<AccountUi>, baseCurrency: String?): Map<UUID, BigDecimal> =
    accounts.associate { account ->
        val value = if (baseCurrency != null && account.currency == baseCurrency) {
            account.balance ?: 0.0
        } else {
            account.converted ?: 0.0
        }
        account.id to BigDecimal.valueOf(value)
    }

private fun otherCards(
    rest: List<AccountUi>,
    inBase: Map<UUID, BigDecimal>,
    snapshot: WalletSnapshot,
): OtherCards? = if (rest.isEmpty()) null else OtherCards(sumIncluded(rest, inBase, snapshot))

private fun sumIncluded(
    accounts: List<AccountUi>,
    inBase: Map<UUID, BigDecimal>,
    snapshot: WalletSnapshot,
): Double = accounts
    .filterNot { snapshot.isNewApp && it.id in snapshot.unfilled }
    .sumOf { inBase[it.id] ?: BigDecimal.ZERO }
    .toDouble()

private fun AccountUi.forHome(unfilled: Set<UUID>): AccountUi = copy(
    balance = balance.takeUnless { id in unfilled },
    converted = null,
)
