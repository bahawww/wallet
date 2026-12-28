package com.ivy.transaction

import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.node.Ref
import com.ivy.base.model.TransactionType
import com.ivy.data.model.TransactionId
import com.ivy.data.model.looksLikeFeeId
import com.ivy.legacy.ui.kit.rememberKitEntry
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.MainScreen
import com.ivy.navigation.Navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.motion.isScreenCurrent
import com.ivy.wallet.domain.data.IvyCurrency

/** A new transaction is entered with the keypad, one that exists shows what it is about. */
@Composable
fun BoxWithConstraintsScope.EditTransactionScreen(screen: EditTransactionScreen) {
    val viewModel: EditTransactionViewModel = screenScopedViewModel()
    val uiState = viewModel.uiState()

    // The screen can come back before it is gone, when another one used the same view model
    val isCurrent = isScreenCurrent()
    LaunchedEffect(screen, isCurrent) {
        if (isCurrent) viewModel.start(screen)
    }

    val started = uiState.takeIf { viewModel.isShowing(screen) }
    // While the screen moves away the view model can already load another entry
    val last = remember { Ref<EditTransactionViewState>() }
    if (started?.isLoading == false) last.value = started
    val onEvent = remember(viewModel, screen) {
        { event: EditTransactionViewEvent -> if (viewModel.isShowing(screen)) viewModel.onEvent(event) }
    }

    if (screen.initialTransactionId == null) {
        val state = last.value
        val amount = started?.amount ?: state?.amount ?: 0.0
        val entry = rememberKitEntry(
            // A template starts the keypad again with its amount
            state?.entry?.fill ?: 0,
            value = amount,
            currency = state?.currency
                ?: uiState.currency.ifEmpty { IvyCurrency.getDefault().code }
        )
        NewEntry(
            screen = screen,
            state = state,
            type = started?.transactionType ?: state?.transactionType ?: screen.type,
            entry = entry,
            onEvent = onEvent
        )
    } else {
        EntryDetail(
            screen = screen,
            state = last.value,
            onEvent = onEvent,
            // Batalin and Coba lagi are tapped after the page is left
            onLateEvent = viewModel::onEvent,
            isGone = started?.detail?.isGone == true
        )
    }
}

/** A fee stays an expense, because its transaction can't find it as anything else. */
internal val EditTransactionScreen.isFee: Boolean
    get() = initialTransactionId?.let { TransactionId(it).looksLikeFeeId() } == true

internal val EntryTypes =
    listOf(TransactionType.EXPENSE, TransactionType.INCOME, TransactionType.TRANSFER)

internal fun Navigation.leaveEntry() {
    if (backStackEmpty()) {
        // Opened from the widget
        resetBackStack()
        navigateTo(MainScreen)
    } else {
        back()
    }
}
