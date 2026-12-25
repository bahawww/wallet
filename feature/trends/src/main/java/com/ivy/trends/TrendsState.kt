package com.ivy.trends

import androidx.compose.runtime.Immutable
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
    val range: TrendsRange,
    val content: TrendsContent,
    /** The selected one of the months of the chart. Null is the current month. */
    val month: Int?,
    /** The day under the finger, and null without one. */
    val day: Int?,
)

@Immutable
sealed interface TrendsContent {
    data object Loading : TrendsContent
    data object Empty : TrendsContent
    data class Failed(val message: String) : TrendsContent

    @Immutable
    data class Chart(
        val days: DayTrend,
        /** The last one is the current month. */
        val months: ImmutableList<MonthTrend>,
        val balanceScale: ChartScale,
        /** Of income and expenses, or of only the expenses if the income is hidden. */
        val flowScale: ChartScale,
        /** Over the months with history that are over. Null while there is none. */
        val averageExpense: Double?,
        val currency: String,
        val hideBalance: Boolean,
        val hideIncome: Boolean,
    ) : TrendsContent
}

sealed interface TrendsEvent {
    data class SelectRange(val range: TrendsRange) : TrendsEvent

    /** Null goes back to the current month. */
    data class SelectMonth(val index: Int?) : TrendsEvent
    data class ReadDay(val index: Int?) : TrendsEvent
    data object Retry : TrendsEvent
}
