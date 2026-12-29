package com.ivy.trends

import androidx.compose.runtime.Immutable
import com.ivy.ui.kit.model.DayUi
import kotlinx.collections.immutable.ImmutableList
import java.time.LocalDate

@Immutable
data class DayState(
    val from: LocalDate,
    val to: LocalDate,
    val content: DayContent,
)

@Immutable
sealed interface DayContent {
    data object Loading : DayContent
    data object Failed : DayContent
    data class Shown(
        val expense: Double,
        val days: ImmutableList<DayUi>,
        val currency: String,
    ) : DayContent
}

sealed interface DayEvent {
    data object Retry : DayEvent
}
