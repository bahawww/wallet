package com.ivy.trends

import androidx.compose.runtime.Immutable
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.ui.chart.ChartPoint
import kotlinx.collections.immutable.ImmutableList

internal const val ShortestRange = 6
internal const val Year = 12

/** [months] is null for the whole history. */
enum class TrendsRange(val months: Int?) {
    SixMonths(ShortestRange),
    TwelveMonths(Year),
    All(null),
}

@Immutable
data class TrendsState(
    /** The one of the spending per day. The months always go on until now. */
    val period: TimePeriod,
    val range: TrendsRange,
    val content: TrendsContent,
)

@Immutable
sealed interface TrendsContent {
    data object Loading : TrendsContent

    /** There is no transaction at all. */
    data class Empty(val currency: String) : TrendsContent
    data class Failed(val message: String) : TrendsContent

    @Immutable
    data class Charts(
        val spending: SpendingChart,
        val months: MonthsChart,
        val currency: String,
        val hideBalance: Boolean,
    ) : TrendsContent
}

@Immutable
data class SpendingChart(
    val spending: Spending,
    val line: ImmutableList<ChartPoint>,
    /** Null when nothing was spent. */
    val averageHeight: Float?,
)

@Immutable
data class MonthsChart(
    /** The last one is the current month. */
    val months: ImmutableList<MonthTrend>,
    val balance: ImmutableList<ChartPoint>,
    val expenses: ImmutableList<ChartPoint>,
    /** Null when the user hides the income. */
    val income: ImmutableList<ChartPoint>?,
    /** Over the months with history that are over. Null while there is none. */
    val averageExpense: Double?,
)

sealed interface TrendsEvent {
    data class SelectPeriod(val period: TimePeriod) : TrendsEvent
    data class SelectRange(val range: TrendsRange) : TrendsEvent
    data object Retry : TrendsEvent
}
