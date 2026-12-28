package com.ivy.budgets

import com.ivy.budgets.model.BudgetGroup
import com.ivy.budgets.model.DisplayBudget
import com.ivy.budgets.model.PeriodBudget
import com.ivy.data.model.IntervalType
import com.ivy.legacy.data.model.FromToTimeRange
import com.ivy.legacy.domain.action.budget.BudgetSpent
import com.ivy.legacy.domain.action.budget.CurrentBudgets
import com.ivy.legacy.utils.isNotNullOrBlank
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** The budgets by period, the monthly ones first. Only the periods that have budgets. */
internal fun budgetGroups(current: CurrentBudgets): ImmutableList<BudgetGroup> {
    val (weekly, monthly) = current.budgets.partition { it.budget.period == IntervalType.WEEK }
    return listOfNotNull(
        budgetGroup(IntervalType.MONTH, current.month, monthly),
        budgetGroup(IntervalType.WEEK, current.week, weekly),
    ).toImmutableList()
}

private fun budgetGroup(
    period: IntervalType,
    range: FromToTimeRange,
    spent: List<BudgetSpent>,
): BudgetGroup? {
    if (spent.isEmpty()) return null

    val budgets = spent.map {
        DisplayBudget(
            budget = it.budget,
            spentAmount = it.spent,
            limit = it.period.limit,
            carried = it.period.carried,
            // A month is cut short after its start day was changed
            dates = it.range.takeIf { dates -> period == IntervalType.WEEK || dates != range },
        )
    }.toImmutableList()
    val (forCategories, forAll) = budgets.partition {
        it.budget.categoryIdsSerialized.isNotNullOrBlank()
    }
    return BudgetGroup(
        period = period,
        range = range,
        budgets = budgets,
        total = periodBudget(budgets),
        categoryBudgetsTotal = forCategories.sumOf { it.limit },
        appBudgetMax = forAll.maxOfOrNull { it.limit } ?: 0.0,
    )
}

/** The total budget is the limit of the period. Without one, the category budgets add up to it. */
internal fun periodBudget(budgets: List<DisplayBudget>): PeriodBudget {
    val total = budgets
        .filter { it.budget.parseCategoryIds().isEmpty() }
        .maxByOrNull { it.limit }
    val counted = total?.let(::listOf) ?: budgets
    return PeriodBudget(
        limit = counted.sumOf { it.limit.toBigDecimal() }.toDouble(),
        spent = counted.sumOf { it.spentAmount.toBigDecimal() }.toDouble()
    )
}
