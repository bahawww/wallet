package com.ivy.planned.edit

import androidx.compose.runtime.Immutable
import com.ivy.base.model.TransactionType
import com.ivy.ui.kit.model.AccountUi
import com.ivy.ui.kit.model.BillUi
import com.ivy.ui.kit.model.CategoryUi
import com.ivy.ui.kit.model.KitInterval
import com.ivy.ui.kit.model.TagUi
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

/**
 * Of one subscription and of the form of a new one. [date] is the next due date, the start of a new one,
 * null for a stopped one. [badge] is the day on the big tile, null while it loads.
 */
@Immutable
data class EditPlannedScreenState(
    val isLoading: Boolean,
    val type: TransactionType,
    val title: String,
    val amount: Double,
    /** Of the account, empty while it loads. */
    val currency: String,
    val baseCurrency: String,
    val note: String?,
    /** Null = once. */
    val every: KitInterval?,
    val date: LocalDate?,
    val badge: Int?,
    val today: LocalDate,
    val isLate: Boolean,
    val isStopped: Boolean,
    /** The first date that can be chosen: the next month when the bill of this month is paid. */
    val minDate: LocalDate,
    val maxDate: LocalDate,
    /** In the currency of the app. Null without a rate. */
    val converted: Double?,
    val yearly: Double?,
    val account: AccountUi?,
    val category: CategoryUi?,
    val accounts: ImmutableList<AccountUi>,
    /** Of [type]. */
    val categories: ImmutableList<CategoryUi>,
    val tags: ImmutableList<TagUi>,
    val selectedTags: ImmutableSet<UUID>,
    /** Made in the open TagSheet, which marks them. */
    val madeTags: ImmutableSet<UUID>,
    /** Newest first. */
    val paid: ImmutableList<PaidUi>,
    /** The next payment, for the BillSheet. */
    val bill: BillUi?,
    /** The open BillSheet. */
    val draft: PayDraft?,
    /** The form differs from what it was opened with. */
    val isChanged: Boolean,
)

@Immutable
@Suppress("DataClassTypedIDs") // the ids of the pages
data class PaidUi(val id: UUID, val date: LocalDate, val amount: Double, val currency: String)

/** What the BillSheet records. [time] null = now. */
@Immutable
@Suppress("DataClassTypedIDs") // the ids of the pages
data class PayDraft(val bill: BillUi, val accountId: UUID, val time: LocalDateTime?, val note: String?)
