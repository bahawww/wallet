package com.ivy.analysis

import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ivy.domain.money.within
import com.ivy.legacy.data.model.InsightPage
import com.ivy.legacy.ivyWalletCtx
import com.ivy.legacy.ui.kit.toKit
import com.ivy.piechart.CategoriesPage
import com.ivy.reports.ReportPage
import com.ivy.trends.TrendsPage
import com.ivy.ui.kit.filter.FilterChipKey
import com.ivy.ui.kit.filter.InsightActions
import com.ivy.ui.kit.filter.filterChips
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.input.periodName
import kotlinx.collections.immutable.toImmutableList

@Composable
fun BoxWithConstraintsScope.AnalysisTab() {
    val viewModel: AnalysisViewModel = viewModel()
    val state = viewModel.uiState()
    val ivyContext = ivyWalletCtx()
    var isExporting by rememberSaveable { mutableStateOf(false) }

    val resources = LocalContext.current.resources
    // Only categories and accounts: no chip has an amount
    val chips = filterChips(resources, state.filter.within(range = null), state.choices, false) { "" }
    val startDay = ivyContext.startDayOfMonth
    val period = periodName(
        ivyContext.selectedPeriod.toKit(startDay),
        startDay,
        kitNow().toLocalDate(),
        kitLocale()
    )
    val actions = InsightActions(
        chips = chips,
        onRemoveChip = { viewModel.onEvent(AnalysisEvent.OnRemoveChip(it.key as FilterChipKey)) },
        onFilter = { viewModel.onEvent(AnalysisEvent.OnOpenFilter) },
        onExport = { isExporting = true },
    )

    AnalysisPages(page = ivyContext.insightPage, onSelect = { ivyContext.insightPage = it }) { page, pages ->
        when (page) {
            InsightPage.Categories -> this@AnalysisTab.CategoriesPage(pages, actions)
            InsightPage.Trends -> TrendsPage(pages, actions)
            InsightPage.Report -> this@AnalysisTab.ReportPage(pages)
        }
    }
    AnalysisSheets(
        state = state,
        isExporting = isExporting,
        onCloseExport = { isExporting = false },
        period = period,
        chips = chips.map { it.text }.toImmutableList(),
        onEvent = viewModel::onEvent,
    )
}
