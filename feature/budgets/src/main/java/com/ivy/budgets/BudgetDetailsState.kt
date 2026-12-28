package com.ivy.budgets

import androidx.compose.runtime.Immutable
import com.ivy.budgets.model.DisplayBudget
import com.ivy.legacy.datamodel.Budget
import com.ivy.ui.kit.model.CategoryUi
import com.ivy.ui.kit.model.DayUi
import kotlinx.collections.immutable.ImmutableList

@Immutable
data class BudgetDetailsState(
    /** The budgets are not read yet. */
    val isLoading: Boolean,
    /** Deleted: the page closes. */
    val isGone: Boolean,
    val budget: DisplayBudget?,
    val currency: String,
    val toRupiah: Double,
    val seed: Int,
    val perDay: Double,
    val categories: ImmutableList<CategoryUi>,
    /** The transactions of this period. Null while they load. */
    val days: ImmutableList<DayUi>?,
)

sealed interface BudgetDetailsEvent {
    /** [rollover]: the rest goes into the next period. */
    data class OnChange(
        val budget: Budget,
        val rollover: Boolean,
        val onFailed: (retry: () -> Unit) -> Unit,
    ) : BudgetDetailsEvent

    data class OnDelete(
        val budget: Budget,
        val onFailed: (retry: () -> Unit) -> Unit,
        val onDone: () -> Unit,
    ) : BudgetDetailsEvent

    data class OnRestore(
        val budget: Budget,
        val onFailed: (retry: () -> Unit) -> Unit,
    ) : BudgetDetailsEvent
}
