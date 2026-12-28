package com.ivy.budgets

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.ivy.legacy.ui.kit.rememberTxMenu
import com.ivy.navigation.BudgetDetailsScreen
import com.ivy.navigation.BudgetScreen
import com.ivy.navigation.Picked
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel

@Composable
fun BudgetDetailsScreenImpl(screen: BudgetDetailsScreen) {
    val viewModel: BudgetDetailsViewModel = screenScopedViewModel()
    LaunchedEffect(screen) { viewModel.start(screen.budgetId) }
    val nav = navigation()
    // The category that was just made
    var made by remember { mutableStateOf<String?>(null) }
    var isClosed by rememberSaveable { mutableStateOf(false) }
    val isCurrent = nav.currentScreen == screen
    LaunchedEffect(isCurrent) {
        if (isCurrent) {
            (nav.takeResult() as? Picked.Category)?.let { made = it.id.toString() }
        }
    }
    val state = viewModel.uiState()
    if (state.isGone && !isClosed) {
        LaunchedEffect(Unit) {
            isClosed = true
            nav.backTo(BudgetScreen)
        }
    }
    // A deleted budget stays on the page until the page is gone
    val last = remember { arrayOfNulls<BudgetDetailsState>(1) }
    if (!state.isGone) last[0] = state
    BudgetDetailsPage(
        state = last[0] ?: state,
        notes = viewModel.notes,
        onEvent = viewModel::onEvent,
        onBack = { nav.back() },
        onOpen = { nav.navigateTo(it) },
        made = made,
        onUseNew = { made = null },
        txMenu = rememberTxMenu(),
    )
}
