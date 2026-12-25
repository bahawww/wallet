package com.ivy.reports

import android.content.Context
import com.ivy.data.model.Transaction
import com.ivy.legacy.data.model.TimePeriod

sealed class ReportScreenEvent {
    data class OnFilter(val filter: ReportFilter?) : ReportScreenEvent()
    data class OnPeriod(val period: TimePeriod) : ReportScreenEvent()
    data class OnRemovePart(val part: FilterPart) : ReportScreenEvent()
    data object OnRemoveAllParts : ReportScreenEvent()
    data class OnExport(val context: Context) : ReportScreenEvent()
    data class OnPayOrGet(val transaction: Transaction) : ReportScreenEvent()
    data class SkipTransaction(val transaction: Transaction) : ReportScreenEvent()
    data class SkipTransactions(val transactions: List<Transaction>) : ReportScreenEvent()
    data class OnUpcomingExpanded(val upcomingExpanded: Boolean) : ReportScreenEvent()
    data class OnOverdueExpanded(val overdueExpanded: Boolean) : ReportScreenEvent()
    data class OnFilterSheetVisible(val visible: Boolean) : ReportScreenEvent()
    data class OnDraft(val draft: ReportFilter) : ReportScreenEvent()
    data object OnApplyDraft : ReportScreenEvent()
    data class OnTagSearch(val data: String) : ReportScreenEvent()

    @Deprecated("Uses legacy Transaction")
    data class SkipTransactionsLegacy(val transactions: List<com.ivy.base.legacy.Transaction>) :
        ReportScreenEvent()

    @Deprecated("Uses legacy Transaction")
    data class SkipTransactionLegacy(val transaction: com.ivy.base.legacy.Transaction) :
        ReportScreenEvent()

    @Deprecated("Uses legacy Transaction")
    data class OnPayOrGetLegacy(val transaction: com.ivy.base.legacy.Transaction) :
        ReportScreenEvent()
}
