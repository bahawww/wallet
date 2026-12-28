package com.ivy.planned.list

import androidx.compose.runtime.Immutable
import com.ivy.navigation.Screen
import com.ivy.ui.kit.model.BillUi
import kotlinx.collections.immutable.ImmutableList
import java.util.UUID

/** One schedule, [bill] is its next payment. [hasPaid] = it was paid at least once. */
@Immutable
data class ScheduleUi(val bill: BillUi, val isLate: Boolean, val hasPaid: Boolean)

/** [average] = per month, in the currency of the app. */
@Immutable
data class AllSchedules(
    val average: Double,
    val expenses: ImmutableList<ScheduleUi>,
    val incomes: ImmutableList<ScheduleUi>,
    val stopped: ImmutableList<ScheduleUi>,
)

/** [schedules] null = loading. */
@Immutable
data class AllSchedulesState(val schedules: AllSchedules?)

sealed interface AllSchedulesEvent {
    data object Back : AllSchedulesEvent
    data class Open(val screen: Screen) : AllSchedulesEvent

    @Suppress("DataClassTypedIDs") // the ids that the rows of the kit have
    data class Delete(val ruleId: UUID, val onResult: (WriteResult) -> Unit) : AllSchedulesEvent
}
