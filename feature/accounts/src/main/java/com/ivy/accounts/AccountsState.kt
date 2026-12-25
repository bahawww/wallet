package com.ivy.accounts

import androidx.compose.runtime.Immutable
import com.ivy.legacy.data.model.AccountData
import kotlinx.collections.immutable.ImmutableList

@Immutable
data class AccountsState(
    val isLoading: Boolean,
    val baseCurrency: String,
    /** In the order of the user. */
    val accountsData: ImmutableList<AccountData>,
    /** Without the accounts that the user keeps out of it. */
    val totalBalance: Double,
    val duePayments: ImmutableList<DuePayment>,
    val balanceAfterDuePayments: Double,
    /** What the user does not want to spend. It is no account of its own. */
    val reserve: Double,
    /** False until the first transaction of the app. */
    val hasTransactions: Boolean,
    val reorderVisible: Boolean,
    val hideTotalBalance: Boolean,
)
