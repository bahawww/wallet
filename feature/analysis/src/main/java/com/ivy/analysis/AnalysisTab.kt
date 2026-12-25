package com.ivy.analysis

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.ivy.piechart.CategoriesPage
import com.ivy.reports.ReportPage
import com.ivy.trends.TrendsPage
import com.ivy.ui.R
import com.ivy.ui.component.ConnectedChoice
import com.ivy.ui.component.rememberChoiceMark

private enum class AnalysisPage(@param:StringRes val label: Int) {
    Categories(R.string.categories),
    Trends(R.string.trends),
    Report(R.string.reports),
}

/** Every page draws the same title and, as its first row, the choice between the pages. */
@Composable
fun BoxWithConstraintsScope.AnalysisTab() {
    var page by rememberSaveable { mutableStateOf(AnalysisPage.Categories) }
    val mark = rememberChoiceMark(AnalysisPage.entries, page)
    val pages = @Composable {
        ConnectedChoice(
            options = AnalysisPage.entries,
            selected = page,
            onSelect = { page = it },
            label = { stringResource(it.label) },
            mark = mark
        )
    }
    AnimatedContent(
        targetState = page,
        // The new page covers the old one, so what both have in common does not flicker
        transitionSpec = {
            fadeIn(tween(PageFadeMillis)) togetherWith ExitTransition.KeepUntilTransitionsFinished
        },
        label = "Analysis page"
    ) { shown ->
        when (shown) {
            AnalysisPage.Categories -> this@AnalysisTab.CategoriesPage(pages)
            AnalysisPage.Trends -> TrendsPage(pages)
            AnalysisPage.Report -> this@AnalysisTab.ReportPage(pages)
        }
    }
}

private const val PageFadeMillis = 200
