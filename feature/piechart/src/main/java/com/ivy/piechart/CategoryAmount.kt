package com.ivy.piechart

import androidx.compose.runtime.Immutable
import com.ivy.base.legacy.Transaction
import com.ivy.data.model.Category
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Immutable
data class CategoryAmount(
    val category: Category?,
    val amount: Double,
    val associatedTransactions: List<Transaction> = emptyList(),
    val isCategoryUnspecified: Boolean = false
) {
    /** Names the category in the list, in the strip and as the selection. */
    val key: String get() = category?.id?.value?.toString() ?: "unspecified"
}

/** The income or the expenses of a period, with the largest category first. */
@Immutable
data class CategoryTotals(
    val total: Double,
    val categories: ImmutableList<CategoryAmount>,
) {
    companion object {
        val Nothing = CategoryTotals(total = 0.0, categories = persistentListOf())
    }
}
