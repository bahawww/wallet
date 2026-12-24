package com.ivy.budgets.model

import androidx.compose.runtime.Immutable
import com.ivy.data.model.IntervalType
import com.ivy.legacy.data.model.FromToTimeRange
import kotlinx.collections.immutable.ImmutableList

@Immutable
data class PeriodBudget(val limit: Double, val spent: Double)

/** The budgets of one kind of period. Amounts of a week and of a month don't add up. */
@Immutable
data class BudgetGroup(
    val period: IntervalType,
    val range: FromToTimeRange,
    val budgets: ImmutableList<DisplayBudget>,
    val total: PeriodBudget,
    val categoryBudgetsTotal: Double,
    val appBudgetMax: Double,
)
