package com.ivy.domain.money

import java.math.BigDecimal

/** One budget in its current period. [limit] includes what is carried over. */
data class BudgetShare(
    val isWeekly: Boolean,
    /** Without categories: "Semua pengeluaran". */
    val isForAll: Boolean,
    val limit: BigDecimal,
    val spent: BigDecimal,
)

data class BudgetSum(val isWeekly: Boolean, val limit: BigDecimal, val spent: BigDecimal) {
    /** Below zero: Over. */
    val left: BigDecimal get() = limit - spent
}

/** Null without a budget of that period. A week and a month never add up. */
data class BudgetTotals(val month: BudgetSum?, val week: BudgetSum?) {
    /** The big number of Budget and the pocket of the wallet on Beranda. */
    val first: BudgetSum? get() = month ?: week
}

fun List<BudgetShare>.totals(): BudgetTotals {
    val (weekly, monthly) = partition { it.isWeekly }
    return BudgetTotals(month = monthly.sum(), week = weekly.sum())
}

/** The largest budget for everything is the limit. Without one, the category budgets add up to it. */
private fun List<BudgetShare>.sum(): BudgetSum? {
    if (isEmpty()) return null
    val counted = filter { it.isForAll }.maxByOrNull { it.limit }?.let(::listOf) ?: this
    return BudgetSum(
        isWeekly = first().isWeekly,
        limit = counted.sumOf { it.limit },
        spent = counted.sumOf { it.spent },
    )
}
