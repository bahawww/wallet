package com.ivy.piechart

import com.ivy.legacy.data.model.TimePeriod
import com.ivy.navigation.PieChartStatisticScreen

sealed interface CategoriesPageEvent {
    data class OnStart(val screen: PieChartStatisticScreen) : CategoriesPageEvent
    data class OnSetPeriod(val timePeriod: TimePeriod) : CategoriesPageEvent

    /** Selects the stack with the [key], or nothing when it is selected already. */
    data class OnSelect(val key: String) : CategoriesPageEvent
    data object OnRetry : CategoriesPageEvent
    data object OnCoinsDropped : CategoriesPageEvent
    data class OnLoadSpending(val year: Int) : CategoriesPageEvent
}
