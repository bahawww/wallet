package com.ivy.budgets

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.ivy.navigation.BudgetScreen
import com.ivy.navigation.EditCategoryScreen
import com.ivy.base.model.TransactionType
import com.ivy.navigation.NewBudgetScreen
import com.ivy.navigation.Picked
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.kit.component.LocalDraftCurrent

@Composable
fun NewBudgetScreenImpl() {
    val viewModel: NewBudgetViewModel = screenScopedViewModel()
    val nav = navigation()
    // The category that was just made
    var made by remember { mutableStateOf<String?>(null) }
    val isCurrent = nav.currentScreen == NewBudgetScreen
    LaunchedEffect(isCurrent) {
        if (isCurrent) {
            (nav.takeResult() as? Picked.Category)?.let { made = it.id.toString() }
        }
    }
    CompositionLocalProvider(LocalDraftCurrent provides isCurrent) {
        NewBudgetPage(
            state = viewModel.uiState(),
            onEvent = viewModel::onEvent,
            onBack = { nav.back() },
            onFinish = {
                // Not when the form was left while it saved
                if (nav.currentScreen == NewBudgetScreen) nav.backTo(BudgetScreen)
            },
            onNewCategory = {
                nav.navigateTo(
                    EditCategoryScreen(categoryId = null, type = TransactionType.EXPENSE, name = null)
                )
            },
            made = made,
            onUseNew = { made = null },
        )
    }
}
