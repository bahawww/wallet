package com.ivy.transactions

import com.ivy.navigation.TransactionsScreen
import com.ivy.ui.kit.model.KitPeriod
import java.time.LocalDateTime
import java.util.UUID

@Suppress("DataClassTypedIDs") // the ids that the rows of the kit and the pages have
sealed interface TransactionsEvent {
    data class SetPeriod(val period: KitPeriod) : TransactionsEvent

    /** The month before or after, nothing when the period is not a month. */
    data class MoveMonth(val months: Long) : TransactionsEvent

    data object ToggleNext : TransactionsEvent
    data class PayBill(val id: UUID, val onResult: (WriteResult) -> Unit) : TransactionsEvent
    data class SkipBill(val id: UUID, val onResult: (WriteResult) -> Unit) : TransactionsEvent
    data class SkipAll(val ids: List<UUID>, val onResult: (WriteResult) -> Unit) : TransactionsEvent

    data class OpenBill(val id: UUID) : TransactionsEvent
    data object CloseBill : TransactionsEvent
    data class SetBillAmount(val amount: Double) : TransactionsEvent
    data class SetBillTime(val time: LocalDateTime) : TransactionsEvent
    data class SetBillNote(val note: String) : TransactionsEvent
    data class SetBillAccount(val accountId: UUID, val onNoRate: () -> Unit) : TransactionsEvent
    data class PayOpenBill(val onResult: (WriteResult) -> Unit) : TransactionsEvent

    /** "Edit saldo": the difference becomes a transaction named [title]. */
    data class EditBalance(
        val balance: Double,
        val title: String,
        val onResult: (WriteResult) -> Unit,
    ) : TransactionsEvent

    /** "Isi saldo": the opening balance, named [title]. */
    data class FillBalance(
        val balance: Double,
        val title: String,
        val onResult: (WriteResult) -> Unit,
    ) : TransactionsEvent

    data class LoadSpending(val year: Int) : TransactionsEvent
}

sealed interface WriteResult {
    /** [undo] is null when there is nothing to take back. */
    data class Done(val undo: ((onFailed: () -> Unit) -> Unit)?) : WriteResult
    data class Failed(val retry: () -> Unit) : WriteResult
}

/** What the screen opens with, before anything of [screen] is read. */
internal fun TransactionsScreen.isAccountPage(): Boolean = accountId != null
