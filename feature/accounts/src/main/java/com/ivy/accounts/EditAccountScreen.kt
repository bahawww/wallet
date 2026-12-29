package com.ivy.accounts

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import com.ivy.navigation.EditAccountScreen
import com.ivy.navigation.Picked
import com.ivy.navigation.TransactionsScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.kit.component.LocalDraftCurrent
import com.ivy.ui.R
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalKitOverlay

@Composable
fun EditAccountScreenImpl(screen: EditAccountScreen) {
    val viewModel: EditAccountViewModel = screenScopedViewModel()
    val state = viewModel.uiState()
    val nav = navigation()
    val overlay = LocalKitOverlay.current
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        viewModel.onEvent(EditAccountEvent.Start(screen.accountId))
    }
    LaunchedEffect(state.done) {
        when (val done = state.done) {
            is EditAccountDone.Saved -> {
                val text = done.renamedTo
                    ?.let { context.getString(R.string.k3_accountedit_saved_as, it) }
                    ?: context.getString(R.string.k3_common_saved)
                overlay.show(KitToast(text))
                // Who asked for a new account takes it
                nav.back(if (done.isNew) Picked.Account(done.id) else null)
            }

            is EditAccountDone.Deleted -> {
                overlay.show(
                    KitToast(context.getString(R.string.k3_common_item_deleted, done.name))
                )
                // The pages of this account have nothing to show any more
                nav.forget {
                    it is TransactionsScreen &&
                        (it.accountId == done.id || done.id in it.accountIdFilterList)
                }
                nav.back()
            }

            null -> Unit
        }
    }
    CompositionLocalProvider(LocalDraftCurrent provides (nav.currentScreen == screen)) {
        EditAccountPage(
            state = state,
            isNew = screen.accountId == null,
            onEvent = viewModel::onEvent,
            onBack = { nav.back() },
        )
    }
}
