package com.ivy.accounts

import androidx.compose.runtime.Immutable
import java.util.UUID
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap

/** What goes with an account when it is deleted. */
@Immutable
data class Losses(
    val transactions: Int,
    val subscriptions: Int,
    val goals: Int,
    val templates: Int,
)

/** The form is over: the screen says so and closes. */
@Suppress("DataClassTypedIDs") // the ids of the pages
@Immutable
sealed interface EditAccountDone {
    data class Saved(val id: UUID, val isNew: Boolean, val renamedTo: String?) : EditAccountDone
    data class Deleted(val id: UUID, val name: String) : EditAccountDone
}

@Immutable
internal data class EditAccountState(
    /** Only the bar is there until the account is read. */
    val isLoading: Boolean,
    /** Null for a new account. */
    val stored: StoredAccount?,
    /** The other accounts: name and saved color. */
    val others: ImmutableList<Pair<String, Int>>,
    val baseCurrency: String,
    /** What one of the base currency is in another one. */
    val rates: ImmutableMap<String, Double>,
    val losses: Losses,
    /** The amounts of an account with transactions are calculated in its new currency. */
    val isWaiting: Boolean,
    val done: EditAccountDone?,
    /** What could not be done, to try again. */
    val failed: EditAccountEvent?,
)

@Suppress("DataClassTypedIDs") // the ids of the pages
internal sealed interface EditAccountEvent {
    /** [accountId] null for a new account. */
    data class Start(val accountId: UUID?) : EditAccountEvent
    data class Save(val draft: AccountDraft) : EditAccountEvent
    data object Delete : EditAccountEvent
    data object FailureShown : EditAccountEvent
}
