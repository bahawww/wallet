package com.ivy.accounts

import androidx.compose.runtime.Immutable
import com.ivy.base.model.TransactionType
import com.ivy.ui.kit.model.BillUi
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import java.time.LocalDate
import java.time.YearMonth

/** This month and the 24 after it. */
internal const val ForecastMonths = 25

/** What is planned in one calendar month and what is left at its end. In the base currency. */
@Immutable
data class ForecastMonth(
    val month: YearMonth,
    /** The total now for the first month, else the end of the month before. */
    val before: Double,
    val out: Double,
    val incoming: Double,
    val end: Double,
    val late: ImmutableList<BillUi>,
    val bills: ImmutableList<BillUi>,
)

/**
 * [total] is the one of today. The first month takes all that is overdue, from whatever month it is.
 * [toBase] gives null without a rate, which counts as zero.
 */
internal fun forecast(
    total: Double,
    payments: List<DuePayment>,
    today: LocalDate,
    base: String,
    toBase: (DuePayment) -> Double?,
): ImmutableList<ForecastMonth> {
    val first = YearMonth.from(today)
    val byMonth = payments.groupBy { maxOf(YearMonth.from(it.dueDate), first) }
    var before = total
    return (0 until ForecastMonths).map { index ->
        val month = first.plusMonths(index.toLong())
        val due = byMonth[month].orEmpty()
        val (income, expense) = due.partition { it.type == TransactionType.INCOME }
        val incoming = income.sumOf { toBase(it) ?: 0.0 }
        val out = expense.sumOf { toBase(it) ?: 0.0 }
        val bills = due.mapNotNull { payment ->
            payment.bill?.let { bill ->
                if (bill.currency == base) bill else bill.copy(converted = toBase(payment))
            }
        }
        val (late, coming) = bills.partition { it.due < today }
        ForecastMonth(
            month = month,
            before = before,
            out = out,
            incoming = incoming,
            end = before + incoming - out,
            late = late.toImmutableList(),
            bills = coming.toImmutableList(),
        ).also { before = it.end }
    }.toImmutableList()
}
