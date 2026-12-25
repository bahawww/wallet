package com.ivy.reports

import androidx.compose.runtime.Immutable
import java.math.BigDecimal

/** The number at the top of a report, and what it is the sum of. */
@Immutable
data class ReportTotal(val kind: Kind, val amount: Double) {
    enum class Kind { Nothing, Income, Expenses, Difference, Transfers }

    companion object {
        val Nothing = ReportTotal(Kind.Nothing, 0.0)
    }
}

/** [transferred] matters only for a report without any income and expenses. */
internal fun reportTotal(
    income: BigDecimal,
    expenses: BigDecimal,
    transferred: BigDecimal
): ReportTotal = when {
    income.signum() > 0 && expenses.signum() > 0 ->
        ReportTotal(ReportTotal.Kind.Difference, (income - expenses).toDouble())

    expenses.signum() > 0 -> ReportTotal(ReportTotal.Kind.Expenses, expenses.toDouble())
    income.signum() > 0 -> ReportTotal(ReportTotal.Kind.Income, income.toDouble())
    transferred.signum() > 0 -> ReportTotal(ReportTotal.Kind.Transfers, transferred.toDouble())
    else -> ReportTotal.Nothing
}
