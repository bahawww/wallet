package com.ivy.loans.loan

import androidx.compose.runtime.Immutable
import com.ivy.data.model.LoanType
import com.ivy.domain.money.LoanSum
import com.ivy.legacy.datamodel.Loan
import com.ivy.loans.loan.data.DisplayLoan
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import java.util.UUID

/** [currency] = that of its account, else of the app. */
@Immutable
data class LoanItem(val loan: Loan, val currency: String, val sum: LoanSum)

/** [open] and [paidOff] are the loans of [side], [totals] what is still open there per currency. */
@Immutable
data class LoanScreenState(
    val isLoading: Boolean,
    val side: LoanType,
    val currency: String,
    val open: ImmutableList<LoanItem>,
    val paidOff: ImmutableList<LoanItem>,
    val totals: ImmutableList<Pair<String, Double>>,
)

sealed interface LoanScreenEvent {
    data class SetSide(val side: LoanType) : LoanScreenEvent

    /** The open loans of the side in their new order. [onFailed] = the old order is back. */
    data class Reorder(val ids: List<UUID>, val onFailed: () -> Unit) : LoanScreenEvent
}

/** Null [side] = the one with an open loan, LEND when both have one or none has. */
internal fun loanScreenState(
    loans: List<LoanItem>,
    side: LoanType?,
    currency: String,
    isLoading: Boolean,
): LoanScreenState {
    val shown = side ?: firstSide(loans)
    val (open, paidOff) = loans.filter { it.loan.type == shown }.partition { it.sum.rest.signum() != 0 }
    val totals = openTotals(
        loans = loans.map {
            DisplayLoan(
                loan = it.loan,
                loanTotalAmount = (it.sum.paid + it.sum.rest).toDouble(),
                amountPaid = it.sum.paid.toDouble(),
                currencyCode = it.currency,
            )
        },
        type = shown,
        mainCurrency = currency,
    )
    return LoanScreenState(
        isLoading = isLoading,
        side = shown,
        currency = currency,
        open = open.toImmutableList(),
        paidOff = paidOff.toImmutableList(),
        totals = totals.toImmutableList(),
    )
}

private fun firstSide(loans: List<LoanItem>): LoanType {
    val open = loans.filter { it.sum.rest.signum() != 0 }.map { it.loan.type }.toSet()
    return if (open == setOf(LoanType.BORROW)) LoanType.BORROW else LoanType.LEND
}

/** The loans of [ids] swap their places among themselves, all others stay where they are. */
internal fun reordered(loans: List<LoanItem>, ids: List<UUID>): List<LoanItem> {
    val byId = loans.associateBy { it.loan.id }
    val moved = ids.toSet()
    val next = ids.iterator()
    return loans.map { if (it.loan.id in moved) byId.getValue(next.next()) else it }
}
