package com.ivy.planned.edit

import com.ivy.base.model.TransactionType
import com.ivy.navigation.Picked
import com.ivy.navigation.Screen
import com.ivy.planned.list.WriteResult
import com.ivy.ui.kit.model.KitInterval
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

/** One change of the subscription. One that exists is saved at once. */
sealed interface PlannedChange {
    data class Amount(val amount: Double) : PlannedChange
    data class Title(val title: String) : PlannedChange
    data class Note(val note: String) : PlannedChange
    data class Type(val type: TransactionType) : PlannedChange

    @Suppress("DataClassTypedIDs") // the ids of the pages
    data class Account(val id: UUID) : PlannedChange

    @Suppress("DataClassTypedIDs") // the ids of the pages
    data class Category(val id: UUID?) : PlannedChange

    /** [every] null = once. */
    data class Schedule(val every: KitInterval?) : PlannedChange

    /** "Berikutnya" and "Mulai". */
    data class Date(val date: LocalDate) : PlannedChange
}

/** One change of what the BillSheet records. */
sealed interface PayChange {
    data class Amount(val amount: Double) : PayChange

    @Suppress("DataClassTypedIDs") // the ids of the pages
    data class Account(val id: UUID) : PayChange
    data class Time(val time: LocalDateTime) : PayChange
    data class Note(val note: String) : PayChange
}

/** What the screen says when a change did not go through. */
sealed interface PlannedProblem {
    data object NoRate : PlannedProblem

    /** Nothing is saved. [retry] does the same again. */
    data class NotSaved(val retry: () -> Unit) : PlannedProblem
}

sealed interface EditPlannedScreenEvent {
    data object Back : EditPlannedScreenEvent

    /** A form opened from a sheet, or a paid transaction of the history. */
    data class Open(val screen: Screen) : EditPlannedScreenEvent

    /** What such a form came back with. */
    data class OnPicked(val picked: Picked, val onProblem: (PlannedProblem) -> Unit) : EditPlannedScreenEvent

    data class OnChange(val change: PlannedChange, val onProblem: (PlannedProblem) -> Unit) :
        EditPlannedScreenEvent

    data class OnTags(val selected: Set<UUID>, val newName: String?) : EditPlannedScreenEvent
    data class OnCreateTag(val name: String) : EditPlannedScreenEvent

    @Suppress("DataClassTypedIDs") // the ids that the rows of the kit have
    data class OnRenameTag(val id: UUID, val name: String) : EditPlannedScreenEvent

    @Suppress("DataClassTypedIDs")
    data class OnDeleteTag(val id: UUID) : EditPlannedScreenEvent

    data object OnCopy : EditPlannedScreenEvent

    /** Simpan of a complete form. [canNotify] = the phone lets the bills notify. */
    data class OnSave(
        val amount: Double,
        val canNotify: Boolean,
        val onProblem: (PlannedProblem) -> Unit,
    ) : EditPlannedScreenEvent

    data object OnOpenBill : EditPlannedScreenEvent
    data object OnCloseBill : EditPlannedScreenEvent
    data class OnBill(val change: PayChange, val onProblem: (PlannedProblem) -> Unit) :
        EditPlannedScreenEvent

    data class OnPay(val onResult: (WriteResult) -> Unit) : EditPlannedScreenEvent
    data class OnSkip(val onResult: (WriteResult) -> Unit) : EditPlannedScreenEvent
    data class OnStop(val onResult: (WriteResult) -> Unit) : EditPlannedScreenEvent
    data class OnResume(val onResult: (WriteResult) -> Unit) : EditPlannedScreenEvent
}
