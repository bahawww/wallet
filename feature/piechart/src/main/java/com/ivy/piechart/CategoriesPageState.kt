package com.ivy.piechart

import androidx.compose.runtime.Immutable
import com.ivy.base.model.TransactionType
import com.ivy.domain.money.InsightFilter
import com.ivy.legacy.data.model.TimePeriod
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import java.time.YearMonth
import java.util.UUID

@Immutable
data class CategoriesPageState(
    /** What the coins are about: the expenses of Insight, or the direction of the account page. */
    val type: TransactionType,
    val period: TimePeriod,
    val startDay: Int,
    /** The account of the account page. Null on Insight. */
    val accountName: String?,
    /** Null until it is loaded, and after a read that failed. */
    val data: CategoriesData?,
    val isFailed: Boolean,
    /** The [ChartPart.key] of the selected stack. */
    val selectedKey: String?,
    /** Transactions that were picked by another screen do not follow a period. */
    val hasPeriod: Boolean,
    /** The icons of the first categories, for the dents without coins. */
    val dentIcons: ImmutableList<String?>,
    /** The coins fall only the first time. */
    val coinsDropped: Boolean,
    /** For the sheet of the period. */
    val firstYear: Int,
    val monthlySpending: ImmutableMap<YearMonth, Double>,
)

/** What was read for a period and a filter. */
@Immutable
data class CategoriesData(
    val chart: CategoryChart,
    /** The rows below the stacks. */
    val lines: ImmutableList<CategoryLine>,
    /** Only on Insight. */
    val income: ImmutableList<CategoryLine>,
    val filter: InsightFilter,
    /** What the page of a category is filtered by, empty = all accounts. */
    val accountIds: ImmutableList<UUID>,
    /** False until the first transaction is recorded, in whatever month. */
    val hasTransactions: Boolean,
)
