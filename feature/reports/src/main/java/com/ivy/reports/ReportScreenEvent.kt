package com.ivy.reports

import com.ivy.domain.RootScreen
import com.ivy.domain.money.TransactionFilter
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.ui.kit.filter.ExportKind
import java.time.LocalDateTime
import java.util.UUID

/** What became of a write, for the toast. */
sealed interface WriteResult {
    /** [undo] null = nothing was written. */
    class Done(val undo: ((onFailed: () -> Unit) -> Unit)?) : WriteResult
    class Failed(val retry: () -> Unit) : WriteResult
}

/** What the export needs of the page: names in the language of the display, and what to say. */
class ExportRequest(
    val kind: ExportKind,
    val root: RootScreen,
    val period: String,
    /** With real amounts, the file does not follow Hide saldo. */
    val chips: List<String>,
    val onNothing: () -> Unit,
    val onFailed: () -> Unit,
)

@Suppress("DataClassTypedIDs") // the ids that the kit and the pages have
sealed class ReportScreenEvent {
    data class OnFilter(val filter: ReportFilter?) : ReportScreenEvent()
    data class OnPeriod(val period: TimePeriod) : ReportScreenEvent()
    data class OnRemovePart(val part: FilterPart) : ReportScreenEvent()

    /** [key] of a chip. */
    data class OnRemoveChip(val key: Any) : ReportScreenEvent()
    data object OnRemoveAllParts : ReportScreenEvent()
    data object OnRetry : ReportScreenEvent()
    data object OnShowMore : ReportScreenEvent()
    data class OnUpcomingExpanded(val upcomingExpanded: Boolean) : ReportScreenEvent()
    data class OnOverdueExpanded(val overdueExpanded: Boolean) : ReportScreenEvent()
    data class OnFilterSheetVisible(val visible: Boolean) : ReportScreenEvent()
    data class OnDraft(val draft: ReportFilter) : ReportScreenEvent()

    /** What the sheet changed in the draft. */
    data class OnDraftFilter(val filter: TransactionFilter) : ReportScreenEvent()
    data class OnDraftCounts(val countsTransfers: Boolean) : ReportScreenEvent()
    data object OnApplyDraft : ReportScreenEvent()
    data class OnLoadSpending(val year: Int) : ReportScreenEvent()

    data class OnOpenBill(val id: UUID) : ReportScreenEvent()
    data object OnCloseBill : ReportScreenEvent()
    data class OnBillAmount(val amount: Double) : ReportScreenEvent()
    data class OnBillTime(val time: LocalDateTime) : ReportScreenEvent()
    data class OnBillNote(val note: String) : ReportScreenEvent()
    data class OnBillAccount(val accountId: UUID, val onNoRate: () -> Unit) : ReportScreenEvent()

    /** Records the open bill. */
    data class OnPayOrGet(val onResult: (WriteResult) -> Unit) : ReportScreenEvent()
    data class SkipTransaction(val id: UUID, val onResult: (WriteResult) -> Unit) : ReportScreenEvent()
    data class SkipTransactions(val ids: List<UUID>, val onResult: (WriteResult) -> Unit) :
        ReportScreenEvent()

    data class OnExport(val request: ExportRequest) : ReportScreenEvent()
    data class OnExportRetry(val root: RootScreen) : ReportScreenEvent()
    data class OnExportShare(val root: RootScreen) : ReportScreenEvent()
    data object OnExportClose : ReportScreenEvent()
}
