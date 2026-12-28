package com.ivy.loans.loan.data

import com.ivy.legacy.datamodel.Loan

/** A loan with what [com.ivy.loans.loan.openTotals] adds up: [loanTotalAmount] less [amountPaid] is what is open. */
data class DisplayLoan(
    val loan: Loan,
    val loanTotalAmount: Double,
    val amountPaid: Double,
    val currencyCode: String?,
)
