package com.ivy.accounts

import com.ivy.ui.kit.model.AccountUi
import java.util.UUID
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * The rows of "Urutkan" in the order of the screen: the top row is the card at the back. The second
 * group, the accounts kept out of the total, can be empty.
 */
internal fun sortRows(accounts: List<AccountUi>): ImmutableList<ImmutableList<AccountUi>> {
    val (inTotal, outside) = accounts.asReversed().partition { it.isInTotal }
    return listOf(inTotal.toImmutableList(), outside.toImmutableList()).toImmutableList()
}

/**
 * All accounts from front to back after a row of [group] moved. The places that the accounts of the
 * other group have in the order of all accounts stay theirs.
 */
internal fun moved(accounts: List<AccountUi>, group: Int, from: Int, to: Int): ImmutableList<UUID> {
    val rows = sortRows(accounts).map { it.toMutableList() }
    rows[group].add(to, rows[group].removeAt(from))
    val (inTotal, outside) = rows.map { row -> row.asReversed().iterator() }
    return accounts
        .map { (if (it.isInTotal) inTotal.next() else outside.next()).id }
        .toImmutableList()
}
