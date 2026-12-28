package com.ivy.piechart

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import java.util.UUID

/** A row: a category, its amount of the period and what it [change]d since the time before. */
@Immutable
data class CategoryLine(
    val item: CategoryAmount,
    val amount: Double,
    /** Null where there is nothing to compare with. */
    val change: Double?,
)

/**
 * The rows of one group. With [before], the amounts of the time before, the categories that only had
 * something then come last, with 0. A group without any amount in the period stays empty.
 */
internal fun CategoryTotals.lines(before: CategoryTotals?): ImmutableList<CategoryLine> {
    val old = before?.categories?.associateBy { it.key }
    val now = categories.map {
        CategoryLine(
            item = it,
            amount = it.amount,
            change = old?.let { amounts -> it.amount - (amounts[it.key]?.amount ?: 0.0) }
        )
    }
    if (before == null || categories.isEmpty()) return now.toImmutableList()

    val shown = categories.mapTo(HashSet()) { it.key }
    val gone = before.categories
        .filterNot { it.key in shown }
        .map { CategoryLine(item = it, amount = 0.0, change = -it.amount) }
    return (now + gone).toImmutableList()
}

/**
 * Only the categories of the filter of Insight (empty = all, null = without a category), the largest
 * first. [order] is the place of each category in the order of the user, which decides between equal ones.
 */
internal fun CategoryTotals.shownWith(filter: Set<UUID?>, order: Map<UUID, Int>): CategoryTotals {
    val kept = categories
        .filter { filter.isEmpty() || it.category?.id?.value in filter }
        .sortedWith(
            compareByDescending<CategoryAmount> { it.amount }
                .thenBy { order[it.category?.id?.value] ?: Int.MAX_VALUE }
        )
        .toImmutableList()
    return CategoryTotals(
        total = if (filter.isEmpty()) total else kept.sumOf { it.amount },
        categories = kept
    )
}
