package com.ivy.piechart

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** One stack of coins: a category, or the small ones together. */
@Immutable
data class ChartPart(
    val key: String,
    val categories: ImmutableList<CategoryAmount>,
    val amount: Double,
) {
    /** Null for the small categories together. */
    val category: CategoryAmount? get() = categories.singleOrNull()
}

/** The [rows] are all categories. The [parts] are the stacks, where the small ones are together. */
@Immutable
data class CategoryChart(
    val total: Double,
    val rows: ImmutableList<CategoryAmount>,
    val parts: ImmutableList<ChartPart>,
)

internal fun CategoryChart.find(key: String?): ChartPart? = parts.firstOrNull { it.key == key }

/** Names the stack of the small categories. */
internal const val SmallCategoriesKey = "small"

private const val MaxStacks = 7

internal fun CategoryTotals.toChart(): CategoryChart {
    val single = categories.map { ChartPart(it.key, persistentListOf(it), it.amount) }
    val parts = if (categories.size <= MaxStacks) {
        single
    } else {
        val small = categories.drop(MaxStacks - 1)
        single.take(MaxStacks - 1) +
            ChartPart(SmallCategoriesKey, small.toImmutableList(), small.sumOf { it.amount })
    }
    return CategoryChart(total = total, rows = categories, parts = parts.toImmutableList())
}
