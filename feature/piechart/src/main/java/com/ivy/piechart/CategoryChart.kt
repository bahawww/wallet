package com.ivy.piechart

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** A row or a part of the strip, and what a tap on it selects. [share] is from 0 to 1. */
@Immutable
data class ChartShare(
    val key: String,
    val categories: ImmutableList<CategoryAmount>,
    val amount: Double,
    val share: Double,
    val tone: ChartTone,
) {
    /** Null for the small categories together. */
    val category: CategoryAmount? get() = categories.singleOrNull()
}

/** The row of a small category belongs to the part that it shares with others, and the other way round. */
internal fun ChartShare.overlaps(other: ChartShare): Boolean = categories.any { it in other.categories }

/** The [rows] are all categories. The [parts] of the strip are the same, but the small ones are together. */
@Immutable
data class CategoryChart(
    val total: Double,
    val rows: ImmutableList<ChartShare>,
    val parts: ImmutableList<ChartShare>,
)

internal fun CategoryChart.find(key: String?): ChartShare? =
    rows.firstOrNull { it.key == key } ?: parts.firstOrNull { it.key == key }

/** Names the part of the small categories. */
internal const val SmallCategoriesKey = "small"

internal fun CategoryTotals.toChart(): CategoryChart {
    val sum = categories.sumOf { it.amount }
    val large = categories.take(ChartTone.Colored.size)
    val small = categories.drop(large.size)
    val tones = tonesOf(large)
    val rows = categories.map {
        ChartShare(
            key = it.key,
            categories = persistentListOf(it),
            amount = it.amount,
            share = it.amount / sum,
            tone = tones[it.key] ?: ChartTone.Neutral
        )
    }
    val rest = small.sumOf { it.amount }
    return CategoryChart(
        total = total,
        rows = rows.toImmutableList(),
        parts = if (small.size <= 1) {
            rows.toImmutableList()
        } else {
            rows.take(large.size) + ChartShare(
                key = SmallCategoriesKey,
                categories = small.toImmutableList(),
                amount = rest,
                share = rest / sum,
                tone = ChartTone.Neutral
            )
        }.toImmutableList()
    )
}
