package com.ivy.budgets

import com.ivy.budgets.model.BudgetGroup
import com.ivy.data.model.Category
import com.ivy.legacy.data.model.FromToTimeRange
import com.ivy.legacy.datamodel.Account
import javax.annotation.concurrent.Immutable
import kotlinx.collections.immutable.ImmutableList

@Immutable
data class BudgetScreenState(
    val baseCurrency: String,
    val groups: ImmutableList<BudgetGroup>,
    val categories: ImmutableList<Category>,
    val accounts: ImmutableList<Account>,
    /** The period of the only group. Null while the budgets load. */
    val timeRange: FromToTimeRange?,
    val reorderModalVisible: Boolean,
    val budgetModalData: BudgetModalData?
)
