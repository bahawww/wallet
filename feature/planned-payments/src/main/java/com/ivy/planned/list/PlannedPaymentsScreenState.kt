package com.ivy.planned.list

import androidx.compose.runtime.Immutable
import com.ivy.ui.kit.model.BillUi
import kotlinx.collections.immutable.ImmutableList
import java.time.LocalDate
import java.time.YearMonth

/** The marked date [day] of a month, [bills] in the order of the data. */
@Immutable
data class BillDay(
    val day: Int,
    val bills: ImmutableList<BillUi>,
    val isDone: Boolean,
    val isLate: Boolean,
)

/** What one month shows. [total] = "Harus dibayar", in the currency of the app. */
@Immutable
data class BillMonth(
    val month: YearMonth,
    val total: Double,
    val late: ImmutableList<BillUi>,
    /** By date; the pill can sort it by amount. */
    val next: ImmutableList<BillUi>,
    /** Newest first. */
    val done: ImmutableList<BillUi>,
    val days: ImmutableList<BillDay>,
)

@Immutable
data class PlannedPaymentsScreenState(
    val isLoading: Boolean,
    val today: LocalDate,
    /** The month that is shown. */
    val month: YearMonth,
    /** Only the shown month and its two neighbours. */
    val months: ImmutableList<BillMonth>,
    /** The date that is picked in the calendar. */
    val day: LocalDate?,
    val isByAmount: Boolean,
    val isDoneOpen: Boolean,
    val goesToTop: Boolean,
    val asksNotification: Boolean,
)
