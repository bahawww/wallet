@file:Suppress("DataClassTypedIDs") // the plain ids of the pages and tables

package com.ivy.loans.loandetails

import androidx.compose.runtime.Immutable
import com.ivy.domain.money.LoanStepKind
import com.ivy.domain.money.LoanSum
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.datamodel.Loan
import com.ivy.legacy.datamodel.LoanRecord
import kotlinx.collections.immutable.ImmutableList
import java.time.LocalDate
import java.util.UUID

/** A record of the history. [accountCurrency] = the one its `amount` is in. */
@Immutable
internal data class LoanRow(
    val record: LoanRecord,
    val kind: LoanStepKind,
    val date: LocalDate?,
    val accountName: String?,
    val accountCurrency: String,
    val hasTransaction: Boolean,
)

/**
 * A loan that is read. [currency] = that of its [account], else of the app. [rows] are newest first,
 * [startDate] is that of "Pinjaman awal", [hasTransaction] the one of the loan itself.
 */
@Immutable
internal data class LoanPage(
    val loan: Loan,
    val currency: String,
    val sum: LoanSum,
    val rows: ImmutableList<LoanRow>,
    val accounts: ImmutableList<Account>,
    val account: Account?,
    val baseCurrency: String,
    val startDate: LocalDate?,
    val hasTransaction: Boolean,
)

/** "Pindah ke GoPay?": what is left now and in the currency of that account. */
@Immutable
internal data class MoveAsk(
    val accountId: UUID,
    val accountName: String,
    val rest: Double,
    val currency: String,
    val newRest: Double,
    val newCurrency: String,
)

/** [page] is null while the loan loads. [isGone] = the loan is no more. */
@Immutable
internal data class LoanPageState(
    val page: LoanPage?,
    val ask: MoveAsk?,
    val isMoving: Boolean,
    val isGone: Boolean,
)
