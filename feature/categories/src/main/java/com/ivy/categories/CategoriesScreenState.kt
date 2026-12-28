package com.ivy.categories

import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.wallet.domain.data.SortOrder
import com.ivy.ui.kit.model.KitPeriod
import java.time.YearMonth
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap

/** A category with both sides of it in the period, in the base currency. */
data class CategoryData(
    val category: Category,
    val expenses: Double,
    val income: Double,
)

data class CategoriesScreenState(
    val isLoading: Boolean,
    val type: TransactionType,
    val period: KitPeriod,
    val startDay: Int,
    val baseCurrency: String,
    val total: Double,
    /** With money in the period, in the chosen order. While loading: all of the type. */
    val used: ImmutableList<CategoryData>,
    val unused: ImmutableList<CategoryData>,
    /** All of the type in the own order, for the sheet that arranges them. */
    val own: ImmutableList<CategoryData>,
    val sortOrder: SortOrder,
    val isCompact: Boolean,
    val isSearchOn: Boolean,
    val query: String,
    val firstYear: Int,
    val spending: ImmutableMap<YearMonth, Double>,
)
