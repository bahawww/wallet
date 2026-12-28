package com.ivy.planned.list

import com.ivy.navigation.Screen
import kotlinx.collections.immutable.ImmutableList
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

sealed interface PlannedPaymentsScreenEvent {
    data object Back : PlannedPaymentsScreenEvent
    data class Open(val screen: Screen) : PlannedPaymentsScreenEvent
    data class ShowMonth(val month: YearMonth) : PlannedPaymentsScreenEvent

    /** Null = no date is picked. */
    data class SelectDay(val day: LocalDate?) : PlannedPaymentsScreenEvent
    data object ToggleSort : PlannedPaymentsScreenEvent
    data object ToggleDone : PlannedPaymentsScreenEvent
    data object ScrolledToTop : PlannedPaymentsScreenEvent
    data object AskedNotification : PlannedPaymentsScreenEvent
    data object AllowNotifications : PlannedPaymentsScreenEvent

    @Suppress("DataClassTypedIDs") // the ids that the rows of the kit have
    data class SkipAll(val ids: ImmutableList<UUID>, val onResult: (WriteResult) -> Unit) : PlannedPaymentsScreenEvent
}
