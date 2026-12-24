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
)

@Immutable
sealed interface TrendsContent {
    data object Loading : TrendsContent
    data object Empty : TrendsContent
    data class Failed(val message: String) : TrendsContent

    @Immutable
    data class Chart(
        val months: ImmutableList<MonthTrend>,
        /** An index of [months]. The last one is the current month. */
        val selected: Int,
        /** Over the months with history that are over, or the current one if there is no other. */
        /** Null while no month with data is over. */
        val averageExpense: Double?,
        val currency: String,
        val hideBalance: Boolean,
        val hideIncome: Boolean,
    ) : TrendsContent
}

sealed interface TrendsEvent {
    data class SelectRange(val range: TrendsRange) : TrendsEvent
    data class SelectMonth(val index: Int) : TrendsEvent
    data object Retry : TrendsEvent
}
