package com.ivy.loans.loandetails

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.ivy.navigation.LoanDetailsScreen
import com.ivy.navigation.LoansScreen
import com.ivy.navigation.Picked
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalKitOverlay

/** One debt (layar/satu-utang.md). */
@Composable
fun LoanDetailsScreen(screen: LoanDetailsScreen) {
    val viewModel: LoanDetailsViewModel = screenScopedViewModel()
    val state = viewModel.uiState()
    val nav = navigation()
    val overlay = LocalKitOverlay.current
    val context = LocalContext.current
    val notSaved = stringResource(R.string.k3_common_not_saved)
    val retry = stringResource(R.string.k3_common_retry)

    /** A write that failed can be tried again. */
    fun save(event: (onFailed: () -> Unit) -> LoanPageEvent) {
        viewModel.onEvent(
            event { overlay.show(KitToast(notSaved, retry, isError = true) { save(event) }) }
        )
    }

    fun pick(accountId: java.util.UUID) {
        save { onFailed ->
            LoanPageEvent.PickAccount(
                accountId = accountId,
                onNoRate = {
                    overlay.show(KitToast(context.getString(R.string.k3_loan_no_rate, it), isError = true))
                },
                onFailed = onFailed,
            )
        }
    }

    LaunchedEffect(screen) { viewModel.onEvent(LoanPageEvent.Load(screen.loanId)) }
    // A new account that comes back from its form; there is nothing to pick before the loan is there
    LaunchedEffect(state.page != null) {
        if (state.page != null) (nav.takeResult() as? Picked.Account)?.let { pick(it.id) }
    }
    LaunchedEffect(state.isGone) {
        if (state.isGone) nav.backTo(LoansScreen)
    }

    LoanDetailsPage(
        state = state,
        type = screen.type,
        actions = LoanActions(
            onEvent = viewModel::onEvent,
            save = ::save,
            pickAccount = ::pick,
            open = { nav.navigateTo(it) },
            back = { nav.back() },
        ),
    )
}
