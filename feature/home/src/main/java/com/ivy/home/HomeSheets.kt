package com.ivy.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.ivy.legacy.ui.kit.rememberKitEntry
import com.ivy.navigation.PlannedPaymentsScreen
import com.ivy.ui.R
import com.ivy.ui.kit.frame.KitOverlayState
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalKitOverlay
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.input.AccountSheet
import com.ivy.ui.kit.input.AmountSheet
import com.ivy.ui.kit.input.BillSheet
import com.ivy.ui.kit.input.DateTimeSheet
import com.ivy.ui.kit.input.KitChoice
import com.ivy.ui.kit.input.PeriodSheet
import com.ivy.ui.kit.input.SkipAllPopup
import com.ivy.ui.kit.input.TextSheet
import com.ivy.ui.kit.model.AccountUi
import com.ivy.ui.kit.model.KitPeriod
import kotlinx.collections.immutable.toImmutableList

/** The sheet of a bill and the sheets that take its place. */
internal enum class BillStep { Bill, Amount, Date, Account, Note }

/** What is open over the screen. */
@Stable
internal class HomeSheetState {
    var isPickingPeriod by mutableStateOf(false)
    var fill by mutableStateOf<AccountUi?>(null)
    var isSkippingAll by mutableStateOf(false)
    var billStep by mutableStateOf(BillStep.Bill)

    fun openPeriod(onEvent: (HomeEvent) -> Unit, state: HomeState) {
        isPickingPeriod = true
        val month = (state.period as? KitPeriod.Month)?.name
        onEvent(HomeEvent.LoadSpending(month?.year ?: state.firstYear))
    }
}

/** The toasts after a change. They also work when the screen is gone. */
internal class HomeToasts(
    private val overlay: KitOverlayState,
    private val words: ToastWords,
) {
    val recorded: (WriteResult) -> Unit = { show(it, words.recorded) }
    val skipped: (WriteResult) -> Unit = { show(it, words.skipped) }

    /** Nothing to say when it worked. */
    val saved: (WriteResult) -> Unit = { show(it, null) }

    fun noRate() {
        overlay.show(KitToast(words.noRate, isError = true))
    }

    private fun show(result: WriteResult, message: String?) {
        when (result) {
            is WriteResult.Done -> if (message != null) {
                val undo = result.undo ?: return
                overlay.show(
                    KitToast(message, words.undo) {
                        undo { overlay.show(KitToast(words.undoFailed, isError = true)) }
                    }
                )
            }

            is WriteResult.Failed -> overlay.show(
                KitToast(words.notSaved, words.retry, isError = true) { result.retry() }
            )
        }
    }
}

internal class ToastWords(
    val recorded: String,
    val skipped: String,
    val undo: String,
    val undoFailed: String,
    val notSaved: String,
    val retry: String,
    val noRate: String,
)

@Composable
internal fun rememberHomeToasts(): HomeToasts {
    val overlay = LocalKitOverlay.current
    val words = ToastWords(
        recorded = stringResource(R.string.k3_common_recorded),
        skipped = stringResource(R.string.k3_common_skipped),
        undo = stringResource(R.string.k3_common_undo),
        undoFailed = stringResource(R.string.k3_common_undo_failed),
        notSaved = stringResource(R.string.k3_common_not_saved),
        retry = stringResource(R.string.k3_common_retry),
        noRate = stringResource(R.string.k3_common_no_rate),
    )
    return remember(overlay, words.recorded) { HomeToasts(overlay, words) }
}

@Composable
internal fun HomeSheets(
    state: HomeState,
    onEvent: (HomeEvent) -> Unit,
    sheets: HomeSheetState,
    toasts: HomeToasts,
) {
    if (sheets.isPickingPeriod) {
        PeriodSheet(
            period = state.period,
            startDay = state.startDay,
            onPick = { onEvent(HomeEvent.SetPeriod(it)) },
            onDismiss = { sheets.isPickingPeriod = false },
            firstYear = state.firstYear,
            spending = state.monthlySpending,
            onYear = { onEvent(HomeEvent.LoadSpending(it)) },
        )
    }
    sheets.fill?.let { FillSheet(it, onEvent, sheets, toasts) }
    if (sheets.isSkippingAll) {
        SkipAllPopup(
            bills = state.overdue,
            onSkip = {
                val ids = state.overdue.map { it.id }.toImmutableList()
                onEvent(HomeEvent.SkipAllPlanned(ids, toasts.skipped))
            },
            onDismiss = { sheets.isSkippingAll = false },
        )
    }
    state.openBill?.let { BillSheets(it, state, onEvent, sheets, toasts) }
}

/** "Isi saldo": the first balance of an account of a new app. */
@Composable
private fun FillSheet(
    account: AccountUi,
    onEvent: (HomeEvent) -> Unit,
    sheets: HomeSheetState,
    toasts: HomeToasts,
) {
    val openingName = stringResource(R.string.k3_account_opening)
    AmountSheet(
        title = stringResource(R.string.k3_common_balance_of, account.name),
        entry = rememberKitEntry(account.id, value = 0.0, currency = account.currency, allowsMinus = true),
        onSave = { onEvent(HomeEvent.FillBalance(account.id, it, openingName, toasts.saved)) },
        onDismiss = { sheets.fill = null },
        allowsZero = true,
        allowsMinus = true,
    )
}

@Composable
private fun BillSheets(
    draft: BillDraft,
    state: HomeState,
    onEvent: (HomeEvent) -> Unit,
    sheets: HomeSheetState,
    toasts: HomeToasts,
) {
    val bill = draft.bill
    val now = kitNow()
    val back = { sheets.billStep = BillStep.Bill }
    val close = {
        back()
        onEvent(HomeEvent.CloseBill)
    }
    when (sheets.billStep) {
        BillStep.Bill -> BillSheet(
            bill = bill,
            date = draft.time ?: now,
            note = draft.note,
            onAmount = { sheets.billStep = BillStep.Amount },
            onDate = { sheets.billStep = BillStep.Date },
            onAccount = { sheets.billStep = BillStep.Account },
            onNote = { sheets.billStep = BillStep.Note },
            onPay = { onEvent(HomeEvent.PayOpenBill(toasts.recorded)) },
            onSkip = {
                onEvent(HomeEvent.SkipPlanned(bill.id, toasts.skipped))
                close()
            },
            onDismiss = close,
            onOpen = {
                close()
                onEvent(HomeEvent.Open(PlannedPaymentsScreen))
            },
        )

        BillStep.Amount -> AmountSheet(
            title = stringResource(R.string.k3_common_amount),
            entry = rememberKitEntry(bill.id, value = bill.amount, currency = bill.currency, replaces = true),
            onSave = { onEvent(HomeEvent.SetBillAmount(it)) },
            onDismiss = back,
        )

        BillStep.Date -> DateTimeSheet(
            dateTime = draft.time ?: now,
            onSave = { onEvent(HomeEvent.SetBillTime(it)) },
            onDismiss = back,
        )

        BillStep.Account -> AccountSheet(
            accounts = state.accounts,
            choice = KitChoice.One(draft.accountId) { id ->
                if (id != null) onEvent(HomeEvent.SetBillAccount(id, toasts::noRate))
            },
            onDismiss = back,
        )

        BillStep.Note -> TextSheet(
            title = stringResource(R.string.k3_common_note),
            value = draft.note.orEmpty(),
            onSave = { onEvent(HomeEvent.SetBillNote(it)) },
            onDismiss = back,
            isNote = true,
        )
    }
}
