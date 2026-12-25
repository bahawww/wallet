package com.ivy.piechart

import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.runtime.Composable
import com.ivy.navigation.PieChartStatisticScreen

/** The categories of one account or of the transactions that another screen picked. */
@Composable
fun BoxWithConstraintsScope.PieChartStatisticScreen(screen: PieChartStatisticScreen) {
    val viewModel = categoriesViewModel(key = "Categories of ${screen.type}", screen = screen)
    CategoriesUi(state = viewModel.uiState(), onEvent = viewModel::onEvent)
}
