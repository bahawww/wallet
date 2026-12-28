package com.ivy.home

import com.ivy.home.customerjourney.CustomerJourneyCardModel
import com.ivy.navigation.Screen
import com.ivy.ui.kit.model.KitPeriod
import kotlinx.collections.immutable.ImmutableList
import java.time.LocalDateTime
import java.util.UUID

/** How a change of the data went. */
sealed interface WriteResult {
    /** [undo] null = there is nothing to bring back. */
    data class Done(val undo: ((onFailed: () -> Unit) -> Unit)?) : WriteResult

    /** Nothing is saved. [retry] does the same again. */
    data class Failed(val retry: () -> Unit) : WriteResult
}

@Suppress("DataClassTypedIDs") // the ids that the rows of the kit and the pages have
sealed interface HomeEvent {
    /** A tap that goes to another page. */
    data class Open(val screen: Screen) : HomeEvent

    /** The pocket: the spending on Tren. */
    data object OpenSpendingTrend : HomeEvent

    data class SetPeriod(val period: KitPeriod) : HomeEvent
    data object SelectNextMonth : HomeEvent
    data object SelectPreviousMonth : HomeEvent

    /** Hides or shows the balance until it is changed again. */
    data class SetHideBalance(val hide: Boolean) : HomeEvent

    data class SetOverdueExpanded(val expanded: Boolean) : HomeEvent

    data class PayOrGetPlanned(val id: UUID, val onResult: (WriteResult) -> Unit) : HomeEvent
    data class SkipPlanned(val id: UUID, val onResult: (WriteResult) -> Unit) : HomeEvent
    data class SkipAllPlanned(val ids: ImmutableList<UUID>, val onResult: (WriteResult) -> Unit) : HomeEvent

    data class OpenBill(val id: UUID) : HomeEvent
    data object CloseBill : HomeEvent
    data class SetBillAmount(val amount: Double) : HomeEvent
    data class SetBillTime(val time: LocalDateTime) : HomeEvent
    data class SetBillNote(val note: String) : HomeEvent
    data class SetBillAccount(val accountId: UUID, val onNoRate: () -> Unit) : HomeEvent

    /** Pays the bill of the sheet with its changes and closes the sheet. */
    data class PayOpenBill(val onResult: (WriteResult) -> Unit) : HomeEvent

    /** "Isi saldo": [title] is the name of the opening balance. */
    data class FillBalance(
        val accountId: UUID,
        val amount: Double,
        val title: String,
        val onResult: (WriteResult) -> Unit,
    ) : HomeEvent

    data class DismissCustomerJourneyCard(val card: CustomerJourneyCardModel) : HomeEvent
    data object DismissPickSetup : HomeEvent

    /** PeriodSheet shows another year. */
    data class LoadSpending(val year: Int) : HomeEvent
}
