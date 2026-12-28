package com.ivy.categories

import com.ivy.base.model.TransactionType
import com.ivy.data.model.CategoryId
import com.ivy.wallet.domain.data.SortOrder
import com.ivy.ui.kit.model.KitPeriod
import kotlinx.collections.immutable.ImmutableList

sealed interface CategoriesScreenEvent {
    /** Every time the page is shown. */
    data object Start : CategoriesScreenEvent
    data class SetType(val type: TransactionType) : CategoriesScreenEvent
    data class SetQuery(val query: String) : CategoriesScreenEvent
    data class SetSortOrder(val sortOrder: SortOrder) : CategoriesScreenEvent

    /** The categories of the shown type in their new order, which becomes the own order. */
    data class Reorder(val ids: ImmutableList<CategoryId>) : CategoriesScreenEvent
    data class SetPeriod(val period: KitPeriod) : CategoriesScreenEvent
    data class LoadSpending(val year: Int) : CategoriesScreenEvent
}
