package com.ivy.analysis

import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.runtime.Composable
import com.ivy.piechart.CategoriesPage
import com.ivy.reports.ReportPage
import com.ivy.trends.TrendsPage

@Composable
fun BoxWithConstraintsScope.AnalysisTab() {
    AnalysisPages { page, pages ->
        when (page) {
            AnalysisPage.Categories -> CategoriesPage(pages)
            AnalysisPage.Trends -> TrendsPage(pages)
            AnalysisPage.Report -> ReportPage(pages)
        }
    }
}
