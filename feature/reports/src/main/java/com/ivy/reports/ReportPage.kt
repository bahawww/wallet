package com.ivy.reports

import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.runtime.Composable

/** The third page of the analysis: the total and the list of the transactions that match a filter. */
@Composable
fun BoxWithConstraintsScope.ReportPage(pages: @Composable () -> Unit) {
    pages()
}
