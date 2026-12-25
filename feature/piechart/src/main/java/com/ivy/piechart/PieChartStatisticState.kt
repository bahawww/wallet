package com.ivy.piechart

import androidx.compose.runtime.Immutable
import com.ivy.base.model.TransactionType
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.wallet.ui.theme.modal.ChoosePeriodModalData
import kotlinx.collections.immutable.ImmutableList
import java.util.UUID

@Immutable
data class PieChartStatisticState(
    /** The one that the chart is about. */
    val transactionType: TransactionType,
    val period: TimePeriod,
    val baseCurrency: String,
    val expenses: CategoryTotals,
    val income: CategoryTotals,
    /** [CategoryAmount.key] or [SmallCategoriesKey]. */
    val selectedKey: String?,
    val accountIdFilterList: ImmutableList<UUID>,
    /** Transactions that were picked by another screen do not follow a period. */
    val hasPeriod: Boolean,
    val hideIncome: Boolean,
    val choosePeriodModal: ChoosePeriodModalData?,
    val loading: Boolean
) {
    val chart: CategoryTotals
        get() = if (transactionType == TransactionType.INCOME) income else expenses
}
