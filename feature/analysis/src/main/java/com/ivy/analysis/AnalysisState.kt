package com.ivy.analysis

import com.ivy.domain.RootScreen
import com.ivy.domain.money.InsightFilter
import com.ivy.domain.money.TransactionFilter
import com.ivy.reports.ExportRequest
import com.ivy.ui.kit.filter.FilterChipKey
import com.ivy.ui.kit.filter.FilterChoices
import com.ivy.ui.kit.model.FileJob

/** The filter and the export that Kategori and Tren share. [draft] not null = the sheet of the filter is open. */
internal data class AnalysisState(
    val filter: InsightFilter,
    val choices: FilterChoices,
    val draft: TransactionFilter?,
    val export: FileJob?,
)

internal sealed interface AnalysisEvent {
    data object OnOpenFilter : AnalysisEvent
    data class OnDraft(val filter: TransactionFilter) : AnalysisEvent
    data object OnApplyDraft : AnalysisEvent
    data object OnCloseFilter : AnalysisEvent
    data class OnRemoveChip(val key: FilterChipKey) : AnalysisEvent
    data class OnExport(val request: ExportRequest) : AnalysisEvent
    data class OnExportRetry(val root: RootScreen) : AnalysisEvent
    data class OnExportShare(val root: RootScreen) : AnalysisEvent
    data object OnExportClose : AnalysisEvent
}
