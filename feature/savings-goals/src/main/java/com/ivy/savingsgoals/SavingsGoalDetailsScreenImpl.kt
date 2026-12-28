package com.ivy.savingsgoals

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import com.ivy.base.model.TransactionType
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.SavingsGoalDetailsScreen
import com.ivy.navigation.SavingsGoalsScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalKitOverlay

@Composable
fun SavingsGoalDetailsScreenImpl(screen: SavingsGoalDetailsScreen) {
    val viewModel: SavingsGoalDetailsViewModel = screenScopedViewModel()
    val data by viewModel.goals.collectAsState()
    val nav = navigation()
    val overlay = LocalKitOverlay.current
    val onFailed = failedToast()
    val goal = data?.goals?.find { it.id == screen.goalId }
    val isGone = data != null && goal == null
    // Deleted, here or with its account: there is nothing to show any more
    LaunchedEffect(isGone) {
        if (isGone) nav.backTo(SavingsGoalsScreen)
    }

    val deleted = stringResource(R.string.k3_common_deleted)
    val undo = stringResource(R.string.k3_common_undo)
    val taken = stringResource(R.string.k3_goal_taken)
    val record = stringResource(R.string.k3_goal_record)
    GoalDetailsPage(
        data = data,
        goal = goal,
        actions = GoalActions(
            back = { nav.back() },
            change = { transform -> viewModel.change(screen.goalId, onFailed, transform) },
            delete = { old ->
                viewModel.delete(old, onFailed) {
                    overlay.show(KitToast(deleted, undo) { viewModel.restore(old, onFailed) })
                }
            },
            taken = { account, amount ->
                overlay.show(
                    KitToast(taken, record) {
                        nav.navigateTo(
                            EditTransactionScreen(
                                initialTransactionId = null,
                                type = TransactionType.EXPENSE,
                                accountId = account,
                                amount = amount,
                            )
                        )
                    }
                )
            },
            transfer = { from, to, amount ->
                nav.navigateTo(
                    EditTransactionScreen(
                        initialTransactionId = null,
                        type = TransactionType.TRANSFER,
                        accountId = from,
                        toAccountId = to,
                        amount = amount,
                    )
                )
            },
        )
    )
}
