package com.ivy.piechart

import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.runtime.Composable

/** The first page of the analysis: how the money of a month is spread over the categories. */
@Composable
fun BoxWithConstraintsScope.CategoriesPage(pages: @Composable () -> Unit) {
    pages()
}
