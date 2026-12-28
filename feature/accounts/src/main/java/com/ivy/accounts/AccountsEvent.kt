package com.ivy.accounts

import java.util.UUID
import kotlinx.collections.immutable.ImmutableList

@Suppress("DataClassTypedIDs") // the ids of the cards
sealed interface AccountsEvent {
    /** "Isi saldo": the account has exactly [amount] from now on. */
    data class FillBalance(val accountId: UUID, val amount: Double) : AccountsEvent

    data class SetReserve(val amount: Double) : AccountsEvent

    /** [ids] are all accounts from front to back, as the user put them. */
    data class Reorder(val ids: ImmutableList<UUID>) : AccountsEvent

    /** "Pakai saldo". */
    data object OrderByBalance : AccountsEvent

    data object FailureShown : AccountsEvent
}
