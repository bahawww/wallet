package com.ivy.loans.edit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.ivy.navigation.EditAccountScreen
import com.ivy.navigation.EditLoanScreen
import com.ivy.navigation.Picked
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.kit.component.LocalDraftCurrent
import java.util.UUID

@Composable
fun EditLoanScreenImpl(screen: EditLoanScreen) {
    val viewModel: EditLoanViewModel = screenScopedViewModel()
    val state = viewModel.uiState()
    val nav = navigation()
    val picked = rememberPickedAccount()
    val notSaved = rememberNotSaved()

    fun save(save: NewLoanSave) {
        viewModel.onEvent(
            EditLoanEvent.Save(save, onDone = { nav.back() }, onFailed = { notSaved { save(save) } })
        )
    }

    CompositionLocalProvider(LocalDraftCurrent provides (nav.currentScreen == screen)) {
        NewLoanPage(
            state = state,
            type = screen.type,
            onSave = ::save,
            onBack = { nav.back() },
            onEditAccount = { nav.navigateTo(EditAccountScreen(accountId = it)) },
            pickedAccount = picked,
        )
    }
}

/** The account that the form of an account made and handed back. */
@Composable
internal fun rememberPickedAccount(): UUID? {
    val nav = navigation()
    var picked by rememberSaveable { mutableStateOf<UUID?>(null) }
    LaunchedEffect(Unit) {
        (nav.takeResult() as? Picked.Account)?.let { picked = it.id }
    }
    return picked
}
