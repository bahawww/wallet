package com.ivy.budgets

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.ivy.budgets.model.DisplayBudget
import com.ivy.ui.R

@Composable
fun determineBudgetType(categoriesCount: Int): String {
    return when (categoriesCount) {
        0 -> stringResource(R.string.total_budget)
        1 -> stringResource(R.string.category_budget)
        else -> stringResource(R.string.multi_category_budget, categoriesCount.toString())
    }
}

internal data class PeriodBudget(val limit: Double, val spent: Double)

/** The total budget is the limit of the period. Without one, the category budgets add up to it. */
internal fun periodBudget(budgets: List<DisplayBudget>): PeriodBudget {
    val total = budgets
        .filter { it.budget.parseCategoryIds().isEmpty() }
        .maxByOrNull { it.budget.amount }
    val counted = total?.let(::listOf) ?: budgets
    return PeriodBudget(
        limit = counted.sumOf { it.budget.amount.toBigDecimal() }.toDouble(),
        spent = counted.sumOf { it.spentAmount.toBigDecimal() }.toDouble()
    )
}
