package com.ivy.reports

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.ivy.domain.RootScreen
import com.ivy.legacy.ui.kit.rememberKitEntry
import com.ivy.legacy.ui.kit.toKit
import com.ivy.legacy.ui.kit.toTimePeriod
import com.ivy.navigation.PlannedPaymentsScreen
import com.ivy.navigation.Screen
import com.ivy.ui.R
import com.ivy.ui.kit.filter.ExportKind
import com.ivy.ui.kit.filter.ExportSheet
import com.ivy.ui.kit.filter.FilePopup
import com.ivy.ui.kit.filter.FilterSheet
import com.ivy.ui.kit.filter.ReportRows
import com.ivy.ui.kit.frame.KitOverlayState
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalBaseCurrency
import com.ivy.ui.kit.frame.LocalKitOverlay
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.input.AccountSheet
import com.ivy.ui.kit.input.AmountSheet
import com.ivy.ui.kit.input.BillSheet
import com.ivy.ui.kit.input.DateTimeSheet
import com.ivy.ui.kit.input.KitChoice
import com.ivy.ui.kit.input.PeriodSheet
import com.ivy.ui.kit.input.SkipAllPopup
import com.ivy.ui.kit.input.TextSheet
import com.ivy.ui.kit.input.periodName
import com.ivy.ui.kit.model.KitPeriod
import kotlinx.collections.immutable.toImmutableList

/** The sheet of a bill and the sheets that take its place. */
internal enum class BillStep { Bill, Amount, Date, Account, Note }

/** What is open over the page. */
@Stable
internal class ReportSheetState {
    var isPickingPeriod by mutableStateOf(false)
    var isExporting by mutableStateOf(false)
    var isSkippingAll by mutableStateOf(false)
    var billStep by mutableStateOf(BillStep.Bill)
}

/** The toasts of the page. They also work when the page is gone. */
internal class ReportToasts(
    private val overlay: KitOverlayState,
    private val words: ToastWords,
) {
    val recorded: (WriteResult) -> Unit = { show(it, words.recorded) }
    val skipped: (WriteResult) -> Unit = { show(it, words.skipped) }

    fun noRate(): Unit = overlay.show(KitToast(words.noRate, isError = true))

    fun nothing(): Unit = overlay.show(KitToast(words.nothing))

    fun exportFailed(): Unit = overlay.show(KitToast(words.exportFailed, isError = true))

    private fun show(result: WriteResult, message: String) {
        when (result) {
            is WriteResult.Done -> result.undo?.let { undo ->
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
    val nothing: String,
    val exportFailed: String,
)

@Composable
private fun rememberReportToasts(): ReportToasts {
    val overlay = LocalKitOverlay.current
    val words = ToastWords(
        recorded = stringResource(R.string.k3_common_recorded),
        skipped = stringResource(R.string.k3_common_skipped),
        undo = stringResource(R.string.k3_common_undo),
        undoFailed = stringResource(R.string.k3_common_undo_failed),
        notSaved = stringResource(R.string.k3_common_not_saved),
        retry = stringResource(R.string.k3_common_retry),
        noRate = stringResource(R.string.k3_common_no_rate),
        nothing = stringResource(R.string.k3_common_no_transactions),
        exportFailed = stringResource(R.string.k3_export_failed),
    )
    return remember(overlay, words.recorded) { ReportToasts(overlay, words) }
}

@Composable
internal fun ReportSheets(
    state: ReportScreenState,
    words: ReportWords,
    onEvent: (ReportScreenEvent) -> Unit,
    sheets: ReportSheetState,
    onOpen: (Screen) -> Unit,
) {
    val toasts = rememberReportToasts()
    val event by rememberUpdatedState(onEvent)
    // PeriodSheet takes the place of the filter sheet, which comes back with its draft
    if (sheets.isPickingPeriod) {
        val year = (state.period as? KitPeriod.Month)?.name?.year ?: kitNow().year
        LaunchedEffect(Unit) { event(ReportScreenEvent.OnLoadSpending(year)) }
        PeriodSheet(
            period = state.period,
            startDay = state.startDay,
            onPick = { onEvent(ReportScreenEvent.OnPeriod(it.toTimePeriod(state.startDay))) },
            onDismiss = { sheets.isPickingPeriod = false },
            firstYear = state.firstYear,
            spending = state.spending,
            onYear = { onEvent(ReportScreenEvent.OnLoadSpending(it)) },
        )
    } else if (state.filterSheetVisible && state.draft != null) {
        ReportFilterSheet(state, state.draft, words.period, onEvent, sheets)
    }
    ExportSheets(state, words, onEvent, sheets, toasts)
    if (sheets.isSkippingAll) {
        SkipAllPopup(
            bills = state.overdueBills,
            onSkip = {
                val ids = state.overdueBills.map { it.id }.toImmutableList()
                onEvent(ReportScreenEvent.SkipTransactions(ids, toasts.skipped))
            },
            onDismiss = { sheets.isSkippingAll = false },
        )
    }
    state.openBill?.let { BillSheets(it, state, onEvent, sheets, toasts, onOpen) }
}

@Composable
private fun ReportFilterSheet(
    state: ReportScreenState,
    draft: ReportFilter,
    shownPeriod: String,
    onEvent: (ReportScreenEvent) -> Unit,
    sheets: ReportSheetState,
) {
    val currency = state.baseCurrency.ifEmpty { LocalBaseCurrency.current }
    val period = draft.period?.let {
        periodName(it.toKit(state.startDay), state.startDay, kitNow().toLocalDate(), kitLocale())
    } ?: shownPeriod
    val button = when {
        state.matches > 0 -> pluralStringResource(R.plurals.k3_filter_show, state.matches, state.matches)
        state.matchesPlanned > 0 -> pluralStringResource(
            R.plurals.k3_filter_show_planned,
            state.matchesPlanned,
            state.matchesPlanned,
        )

        else -> stringResource(R.string.k3_common_not_found)
    }
    FilterSheet(
        filter = draft.toTransactionFilter(range = null, unspecified = state.unspecified),
        choices = state.choices,
        button = button,
        onChange = { onEvent(ReportScreenEvent.OnDraftFilter(it)) },
        onUse = { onEvent(ReportScreenEvent.OnApplyDraft) },
        onDismiss = { onEvent(ReportScreenEvent.OnFilterSheetVisible(false)) },
        canUse = state.matches > 0 || state.matchesPlanned > 0,
        report = ReportRows(
            period = period,
            onPeriod = { sheets.isPickingPeriod = true },
            countsTransfers = draft.countsTransfers,
            onCountsTransfers = { onEvent(ReportScreenEvent.OnDraftCounts(it)) },
            from = rememberKitEntry(
                draft.id,
                value = draft.minAmount ?: 0.0,
                currency = currency,
                replaces = true,
            ),
            to = rememberKitEntry(
                draft.id,
                value = draft.maxAmount ?: 0.0,
                currency = currency,
                replaces = true,
            ),
        ),
    )
}

@Composable
private fun ExportSheets(
    state: ReportScreenState,
    words: ReportWords,
    onEvent: (ReportScreenEvent) -> Unit,
    sheets: ReportSheetState,
    toasts: ReportToasts,
) {
    // The activity, taken only when it is needed: a preview has none
    val context = LocalContext.current
    if (sheets.isExporting) {
        ExportSheet(
            onPick = { kind: ExportKind ->
                sheets.isExporting = false
                val request = ExportRequest(
                    kind = kind,
                    root = context as RootScreen,
                    period = words.period,
                    chips = words.pdfChips,
                    onNothing = toasts::nothing,
                    onFailed = toasts::exportFailed,
                )
                onEvent(ReportScreenEvent.OnExport(request))
            },
            onDismiss = { sheets.isExporting = false },
        )
    }
    state.export?.let { job ->
        FilePopup(
            job = job,
            onCancel = { onEvent(ReportScreenEvent.OnExportClose) },
            onShare = { onEvent(ReportScreenEvent.OnExportShare(context as RootScreen)) },
            onRetry = { onEvent(ReportScreenEvent.OnExportRetry(context as RootScreen)) },
        )
    }
}

@Composable
private fun BillSheets(
    draft: BillDraft,
    state: ReportScreenState,
    onEvent: (ReportScreenEvent) -> Unit,
    sheets: ReportSheetState,
    toasts: ReportToasts,
    onOpen: (Screen) -> Unit,
) {
    val bill = draft.bill
    val now = kitNow()
    val back = { sheets.billStep = BillStep.Bill }
    val close = {
        back()
        onEvent(ReportScreenEvent.OnCloseBill)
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
            onPay = { onEvent(ReportScreenEvent.OnPayOrGet(toasts.recorded)) },
            onSkip = {
                back()
                onEvent(ReportScreenEvent.SkipTransaction(bill.id, toasts.skipped))
            },
            onDismiss = close,
            onOpen = {
                close()
                onOpen(PlannedPaymentsScreen)
            },
        )

        BillStep.Amount -> AmountSheet(
            title = stringResource(R.string.k3_common_amount),
            entry = rememberKitEntry(bill.id, value = bill.amount, currency = bill.currency, replaces = true),
            onSave = { onEvent(ReportScreenEvent.OnBillAmount(it)) },
            onDismiss = back,
        )

        BillStep.Date -> DateTimeSheet(
            dateTime = draft.time ?: now,
            onSave = { onEvent(ReportScreenEvent.OnBillTime(it)) },
            onDismiss = back,
        )

        BillStep.Account -> AccountSheet(
            accounts = state.choices.accounts,
            choice = KitChoice.One(draft.accountId) { id ->
                if (id != null) onEvent(ReportScreenEvent.OnBillAccount(id, toasts::noRate))
            },
            onDismiss = back,
        )

        BillStep.Note -> TextSheet(
            title = stringResource(R.string.k3_common_note),
            value = draft.note.orEmpty(),
            onSave = { onEvent(ReportScreenEvent.OnBillNote(it)) },
            onDismiss = back,
            isNote = true,
        )
    }
}
