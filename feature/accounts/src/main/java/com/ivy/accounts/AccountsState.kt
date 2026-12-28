package com.ivy.accounts

import androidx.compose.runtime.Immutable
import com.ivy.ui.kit.model.AccountUi
import kotlinx.collections.immutable.ImmutableList

@Immutable
data class AccountsState(
    /** The cards are there already, without their numbers. */
    val isLoading: Boolean,
    val baseCurrency: String,
    /**
     * Every account from front to back. The balance is null while it loads and for an account
     * whose balance the user did not give yet.
     */
    val accounts: ImmutableList<AccountUi>,
    /** No transaction yet, or a balance is missing: no overview, only "Isi saldo". */
    val isNewApp: Boolean,
    /** The account that "Isi saldo" fills. */
    val toFill: AccountUi?,
    /** Without the accounts that the user keeps out of it. */
    val total: Double,
    /** Set while no account has a balance: the big number is then the spending of the Home period. */
    val spent: Double?,
    /** The total after all that is planned until the end of this month. */
    val monthEnd: Double,
    /** The planned expenses until the end of this month. */
    val dueOut: Double,
    /** What the user does not want to spend. It is no account of its own. */
    val reserve: Double,
    /** False while the accounts stand by their balance. */
    val isOwnOrder: Boolean,
    val isCompact: Boolean,
    /** What could not be saved, to try again. */
    val failed: AccountsEvent?,
)
