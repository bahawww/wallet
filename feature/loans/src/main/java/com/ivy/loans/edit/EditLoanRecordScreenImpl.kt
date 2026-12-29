package com.ivy.loans.edit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.res.stringResource
import com.ivy.navigation.EditAccountScreen
import com.ivy.navigation.EditLoanRecordScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.kit.component.LocalDraftCurrent
import com.ivy.ui.R
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalKitOverlay

@Composable
fun EditLoanRecordScreenImpl(screen: EditLoanRecordScreen) {
    val viewModel: EditLoanRecordViewModel = screenScopedViewModel()
    val state = viewModel.uiState().state
    val nav = navigation()
    val picked = rememberPickedAccount()
    val notSaved = rememberNotSaved()
    val overlay = LocalKitOverlay.current
    val deleted = stringResource(R.string.k3_common_deleted)
    val undo = stringResource(R.string.k3_common_undo)
    val undoFailed = stringResource(R.string.k3_common_undo_failed)

    LaunchedEffect(screen) { viewModel.onEvent(EditLoanRecordEvent.Load(screen) { nav.back() }) }

    if (state == null) {
        KitPage(bar = { KitBar(title = "", onBack = { nav.back() }) }) {}
        return
    }

    fun save(save: RecordSave, onFailed: () -> Unit) {
        viewModel.onEvent(
            EditLoanRecordEvent.Save(save, onDone = { nav.back() }) {
                onFailed()
                notSaved { save(save, onFailed) }
            }
        )
    }

    fun delete() {
        val id = screen.recordId ?: return
        viewModel.onEvent(
            EditLoanRecordEvent.Delete(
                recordId = id,
                onDeleted = { restore ->
                    overlay.show(
                        KitToast(deleted, undo) {
                            restore { overlay.show(KitToast(undoFailed, isError = true)) }
                        }
                    )
                    nav.back()
                },
                onFailed = { notSaved { delete() } },
            )
        )
    }

    CompositionLocalProvider(LocalDraftCurrent provides (nav.currentScreen == screen)) {
        RecordPage(
            state = state,
            onSave = ::save,
            onDelete = ::delete,
            onBack = { nav.back() },
            onEditAccount = { nav.navigateTo(EditAccountScreen(accountId = it)) },
            pickedAccount = picked,
        )
    }
}
