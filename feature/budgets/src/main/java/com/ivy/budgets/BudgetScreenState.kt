package com.ivy.budgets

import androidx.compose.runtime.Immutable
import com.ivy.budgets.model.BudgetGroup
import com.ivy.ui.kit.model.CategoryUi
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import java.time.LocalDate
import java.util.UUID

@Immutable
data class BudgetScreenState(
    val isLoading: Boolean,
    val currency: String,
    /** Rupiah for one of [currency]: the paper money is always rupiah. */
    val toRupiah: Double,
    /** The monthly ones first. */
    val groups: ImmutableList<BudgetGroup>,
    val categories: ImmutableList<CategoryUi>,
    /** The tilt of the notes of each envelope. */
    val seeds: ImmutableMap<UUID, Int>,
    /** The first and the last day of this week. */
    val week: Pair<LocalDate, LocalDate>?,
)
