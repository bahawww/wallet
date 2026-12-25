package com.ivy.piechart

import androidx.compose.runtime.Immutable
import com.ivy.base.model.TransactionType
import com.ivy.legacy.data.model.TimePeriod
import java.util.UUID
import kotlinx.collections.immutable.ImmutableList

@Immutable
data class CategoriesPageState(
    /** What the [chart] is about. */
    val transactionType: TransactionType,
    val period: TimePeriod,
    val baseCurrency: String,
    /** Null until it is loaded. */
    val chart: CategoryChart?,
    val income: ImmutableList<CategoryAmount>,
    /** The [ChartShare.key] of a row or of a part of the strip. */
    val selectedKey: String?,
    val accountIdFilterList: ImmutableList<UUID>,
    /** Transactions that were picked by another screen do not follow a period. */
    val hasPeriod: Boolean,
    val hideIncome: Boolean,
    /** False until the first transaction is recorded, in whatever month. */
    val hasTransactions: Boolean,
)
