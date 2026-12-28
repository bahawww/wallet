package com.ivy.transactions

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
import com.ivy.ui.kit.model.KitPeriod
import kotlinx.collections.immutable.toImmutableList

/** What is open over the page. [Balance] is "Edit saldo" or "Isi saldo". */
internal enum class PageSheet { None, Period, Balance, SkipAll }

/** The sheet of a bill and the sheets that take its place. */
internal enum class BillStep { Bill, Amount, Date, Account, Note }

@Stable
internal class PageSheetState(opened: PageSheet) {
    var open by mutableStateOf(opened)
    var billStep by mutableStateOf(BillStep.Bill)

    fun openPeriod(state: TransactionsState, onEvent: (TransactionsEvent) -> Unit) {
        open = PageSheet.Period
        val month = (state.period as? KitPeriod.Month)?.name
        onEvent(TransactionsEvent.LoadSpending(month?.year ?: state.firstYear))
    }
}

/** The toasts after a change. They also work when the screen is gone. */
internal class PageToasts(
    private val overlay: KitOverlayState,
    private val words: ToastWords,
) {
    val recorded: (WriteResult) -> Unit = { show(it, words.recorded) }
    val skipped: (WriteResult) -> Unit = { show(it, words.skipped) }
    val updated: (WriteResult) -> Unit = { show(it, words.updated) }

    fun noRate() {
        overlay.show(KitToast(words.noRate, isError = true))
    }

    private fun show(result: WriteResult, message: String) {
        when (result) {
            is WriteResult.Done -> {
                val undo = result.undo
                overlay.show(
                    if (undo == null) {
                        KitToast(message)
                    } else {
                        KitToast(message, words.undo) {
                            undo { overlay.show(KitToast(words.undoFailed, isError = true)) }
                        }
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
    val updated: String,
    val undo: String,
    val undoFailed: String,
    val notSaved: String,
    val retry: String,
    val noRate: String,
)

@Composable
internal fun rememberPageToasts(): PageToasts {
    val overlay = LocalKitOverlay.current
    val words = ToastWords(
        recorded = stringResource(R.string.k3_common_recorded),
        skipped = stringResource(R.string.k3_common_skipped),
        updated = stringResource(R.string.k3_account_balance_updated),
        undo = stringResource(R.string.k3_common_undo),
        undoFailed = stringResource(R.string.k3_common_undo_failed),
        notSaved = stringResource(R.string.k3_common_not_saved),
        retry = stringResource(R.string.k3_common_retry),
        noRate = stringResource(R.string.k3_common_no_rate),
    )
    return remember(overlay, words.recorded) { PageToasts(overlay, words) }
}

@Composable
internal fun PageSheets(
    state: TransactionsState,
    actions: PageActions,
    sheets: PageSheetState,
    toasts: PageToasts,
) {
    val close = { sheets.open = PageSheet.None }
    when (sheets.open) {
        PageSheet.None -> Unit
        PageSheet.Period -> PeriodSheet(
            period = state.period,
            startDay = state.startDay,
            onPick = { actions.onEvent(TransactionsEvent.SetPeriod(it)) },
            onDismiss = close,
            firstYear = state.firstYear,
            spending = state.monthlySpending,
            onYear = { actions.onEvent(TransactionsEvent.LoadSpending(it)) },
        )

        PageSheet.Balance -> state.account?.let { BalanceSheet(it, actions, toasts, close) }
        PageSheet.SkipAll -> SkipAllPopup(
            bills = state.late,
            onSkip = {
                val ids = state.late.map { it.id }.toImmutableList()
                actions.onEvent(TransactionsEvent.SkipAll(ids, toasts.skipped))
            },
            onDismiss = close,
        )
    }
    state.openBill?.let { BillSheets(it, state, actions, sheets, toasts) }
}

/** "Edit saldo" starts with the balance of today, "Isi saldo" empty. */
@Composable
private fun BalanceSheet(
    content: AccountContent,
    actions: PageActions,
    toasts: PageToasts,
    onDismiss: () -> Unit,
) {
    val account = content.account
    val isMissing = content.isBalanceMissing
    val title = stringResource(
        if (isMissing) R.string.k3_account_opening else R.string.k3_account_adjustment
    )
    AmountSheet(
        title = stringResource(R.string.k3_common_balance_now),
        entry = rememberKitEntry(
            account.id,
            value = if (isMissing) 0.0 else content.balance,
            currency = account.currency,
            replaces = true,
            allowsMinus = true,
        ),
        onSave = {
            actions.onEvent(
                if (isMissing) {
                    TransactionsEvent.FillBalance(it, title, toasts.updated)
                } else {
                    TransactionsEvent.EditBalance(it, title, toasts.updated)
                }
            )
        },
        onDismiss = onDismiss,
        allowsZero = true,
        allowsMinus = true,
    )
}

@Composable
private fun BillSheets(
    draft: BillDraft,
    state: TransactionsState,
    actions: PageActions,
    sheets: PageSheetState,
    toasts: PageToasts,
) {
    val bill = draft.bill
    val now = kitNow()
    val back = { sheets.billStep = BillStep.Bill }
    val close = {
        back()
        actions.onEvent(TransactionsEvent.CloseBill)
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
            onPay = { actions.onEvent(TransactionsEvent.PayOpenBill(toasts.recorded)) },
            onSkip = {
                actions.onEvent(TransactionsEvent.SkipBill(bill.id, toasts.skipped))
                close()
            },
            onDismiss = close,
            onOpen = {
                close()
                actions.onOpen(PlannedPaymentsScreen)
            },
        )

        BillStep.Amount -> AmountSheet(
            title = stringResource(R.string.k3_common_amount),
            entry = rememberKitEntry(bill.id, value = bill.amount, currency = bill.currency, replaces = true),
            onSave = { actions.onEvent(TransactionsEvent.SetBillAmount(it)) },
            onDismiss = back,
        )

        BillStep.Date -> DateTimeSheet(
            dateTime = draft.time ?: now,
            onSave = { actions.onEvent(TransactionsEvent.SetBillTime(it)) },
            onDismiss = back,
        )

        BillStep.Account -> AccountSheet(
            accounts = state.accounts,
            choice = KitChoice.One(draft.accountId) { id ->
                if (id != null) actions.onEvent(TransactionsEvent.SetBillAccount(id, toasts::noRate))
            },
            onDismiss = back,
        )

        BillStep.Note -> TextSheet(
            title = stringResource(R.string.k3_common_note),
            value = draft.note.orEmpty(),
            onSave = { actions.onEvent(TransactionsEvent.SetBillNote(it)) },
            onDismiss = back,
            isNote = true,
        )
    }
}
