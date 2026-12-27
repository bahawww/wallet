package com.ivy.categories

import androidx.compose.runtime.Immutable
import com.ivy.wallet.domain.data.SortOrder
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** Every category is in exactly one group, because its id is the key of its row. */
@Immutable
internal data class CategoryGroups(
    val expenses: ImmutableList<CategoryData>,
    val income: ImmutableList<CategoryData>,
    val unused: ImmutableList<CategoryData>,
)

/** A part of the spending bar. The part of all the smaller categories together has no category. */
internal data class SpendingShare(
    val category: CategoryData?,
    val amount: Double,
)

/** A category with both expenses and income counts as an expense category. */
internal fun groupByUse(categories: List<CategoryData>, sortOrder: SortOrder): CategoryGroups {
    val (expenses, notSpent) = categories.partition { it.monthlyExpenses > 0 }
    val (income, unused) = notSpent.partition { it.monthlyIncome > 0 }
    // The incoming list is sorted by balance, which is not the amount that a group shows
    return CategoryGroups(
        expenses = if (sortOrder.isByAmount()) {
            expenses.sortedByDescending { it.monthlyExpenses }.toImmutableList()
        } else {
            expenses.toImmutableList()
        },
        income = if (sortOrder.isByAmount()) {
            income.sortedByDescending { it.monthlyIncome }.toImmutableList()
        } else {
            income.toImmutableList()
        },
        unused = unused.toImmutableList(),
    )
}

/**
 * The list of the reorder sheet. Saving it as it is must not move a row on the screen, so it has
 * the order of the screen when that is not the order of [categories].
 */
internal fun CategoryGroups.toReorder(
    categories: ImmutableList<CategoryData>,
    sortOrder: SortOrder,
): ImmutableList<CategoryData> = if (sortOrder.isByAmount()) {
    (expenses + income + unused).toImmutableList()
} else {
    categories
}

private fun SortOrder.isByAmount(): Boolean = when (this) {
    SortOrder.BALANCE_AMOUNT, SortOrder.EXPENSES -> true
    SortOrder.DEFAULT, SortOrder.ALPHABETICAL, SortOrder.FREQUENT -> false
}

/**
 * The parts of the bar, in the order of the list below it. Only the biggest [maxShares]
 * categories get their own part, the others are one part at the end.
 */
internal fun spendingShares(expenses: List<CategoryData>, maxShares: Int): List<SpendingShare> {
    val biggest = expenses.sortedByDescending { it.monthlyExpenses }
        .take(maxShares)
        .mapTo(HashSet()) { it.category.id }
    val (own, others) = expenses.partition { it.category.id in biggest }
    val shares = own.map { SpendingShare(it, it.monthlyExpenses) }
    return if (others.isEmpty()) {
        shares
    } else {
        shares + SpendingShare(category = null, amount = others.sumOf { it.monthlyExpenses })
    }
}
