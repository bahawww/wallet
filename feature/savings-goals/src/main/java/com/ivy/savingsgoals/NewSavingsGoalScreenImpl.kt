package com.ivy.savingsgoals

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.ivy.navigation.EditAccountScreen
import com.ivy.navigation.NewSavingsGoalScreen
import com.ivy.navigation.Picked
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.kit.component.LocalDraftCurrent

@Composable
fun NewSavingsGoalScreenImpl() {
    val viewModel: NewSavingsGoalViewModel = screenScopedViewModel()
    val goals by viewModel.goals.collectAsState()
    val nav = navigation()
    val onFailed = failedToast()
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    // The account that was made for this goal
    LaunchedEffect(Unit) {
        (nav.takeResult() as? Picked.Account)?.let { picked = it.id.toString() }
    }
    CompositionLocalProvider(LocalDraftCurrent provides (nav.currentScreen == NewSavingsGoalScreen)) {
        NewGoalPage(
            data = goals,
            picked = picked,
            onPick = { picked = it },
            onNewAccount = { nav.navigateTo(EditAccountScreen(accountId = null)) },
            onBack = { nav.back() },
            onSave = { goal ->
                if (!isSaving) {
                    isSaving = true
                    viewModel.save(
                        goal = goal,
                        onFailed = { retry ->
                            isSaving = false
                            onFailed(retry)
                        },
                        onDone = { nav.back() },
                    )
                }
            },
        )
    }
}
