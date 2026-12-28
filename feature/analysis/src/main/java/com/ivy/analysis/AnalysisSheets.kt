package com.ivy.analysis

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.ivy.domain.RootScreen
import com.ivy.reports.ExportRequest
import com.ivy.ui.R
import com.ivy.ui.kit.filter.ExportKind
import com.ivy.ui.kit.filter.ExportSheet
import com.ivy.ui.kit.filter.FilePopup
import com.ivy.ui.kit.filter.FilterSheet
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalKitOverlay
import kotlinx.collections.immutable.ImmutableList

/** The sheets and the popup of Kategori and Tren. [period] and [chips] are what a PDF says about its rows. */
@Composable
internal fun AnalysisSheets(
    state: AnalysisState,
    isExporting: Boolean,
    onCloseExport: () -> Unit,
    period: String,
    chips: ImmutableList<String>,
    onEvent: (AnalysisEvent) -> Unit,
) {
    state.draft?.let { draft ->
        FilterSheet(
            filter = draft,
            choices = state.choices,
            button = stringResource(R.string.k3_common_use),
            onChange = { onEvent(AnalysisEvent.OnDraft(it)) },
            onUse = { onEvent(AnalysisEvent.OnApplyDraft) },
            onDismiss = { onEvent(AnalysisEvent.OnCloseFilter) },
        )
    }

    val overlay = LocalKitOverlay.current
    val nothing = stringResource(R.string.k3_common_no_transactions)
    val failed = stringResource(R.string.k3_export_failed)
    // The activity, taken only when it is needed: a preview has none
    val context = LocalContext.current
    if (isExporting) {
        ExportSheet(
            onPick = { kind: ExportKind ->
                onCloseExport()
                val request = ExportRequest(
                    kind = kind,
                    root = context as RootScreen,
                    period = period,
                    chips = chips,
                    onNothing = { overlay.show(KitToast(nothing)) },
                    onFailed = { overlay.show(KitToast(failed, isError = true)) },
                )
                onEvent(AnalysisEvent.OnExport(request))
            },
            onDismiss = onCloseExport,
        )
    }
    state.export?.let { job ->
        FilePopup(
            job = job,
            onCancel = { onEvent(AnalysisEvent.OnExportClose) },
            onShare = { onEvent(AnalysisEvent.OnExportShare(context as RootScreen)) },
            onRetry = { onEvent(AnalysisEvent.OnExportRetry(context as RootScreen)) },
        )
    }
}
