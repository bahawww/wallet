package com.ivy.loans.loan

import com.ivy.data.model.LoanType
import com.ivy.loans.loan.data.DisplayLoan

/**
 * What is still open on the loans of one side, per currency. Amounts of different currencies are
 * never added up. [mainCurrency] is first and always present.
 */
internal fun openTotals(
    loans: List<DisplayLoan>,
    type: LoanType,
    mainCurrency: String
): List<Pair<String, Double>> {
    val totals = loans
        .filter { it.loan.type == type }
        .groupBy { it.currencyCode ?: mainCurrency }
        .mapValues { (_, list) ->
            list.sumOf { (it.loanTotalAmount - it.amountPaid).coerceAtLeast(0.0) }
        }
    val others = totals.filter { it.key != mainCurrency && it.value > 0 }.toList().sortedBy { it.first }
    val main = totals[mainCurrency]
    return when {
        main == null && others.isNotEmpty() -> others
        else -> listOf(mainCurrency to (main ?: 0.0)) + others
    }
}
