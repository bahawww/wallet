package com.ivy.piechart

import com.ivy.legacy.data.model.TimePeriod
import com.ivy.navigation.PieChartStatisticScreen

sealed interface PieChartStatisticEvent {
    data class OnStart(val screen: PieChartStatisticScreen) : PieChartStatisticEvent
    data class OnSetPeriod(val timePeriod: TimePeriod) : PieChartStatisticEvent

    /** Selects the part of the chart with the [key], or nothing when it is selected already. */
    data class OnPartClicked(val key: String) : PieChartStatisticEvent
    data class OnShowMonthModal(val timePeriod: TimePeriod?) : PieChartStatisticEvent
}
