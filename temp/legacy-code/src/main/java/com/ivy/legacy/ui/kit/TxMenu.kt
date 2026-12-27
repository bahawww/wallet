package com.ivy.legacy.ui.kit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ivy.data.db.dao.read.TransactionDao
import com.ivy.data.model.TransactionId
import com.ivy.data.model.feeId
import com.ivy.legacy.domain.undo.DeleteTransactionUseCase
import com.ivy.legacy.domain.undo.UndoToken
import com.ivy.legacy.domain.undo.UndoUseCase
import com.ivy.navigation.EditTemplateScreen
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.kit.frame.HoldAction
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalKitOverlay
import com.ivy.ui.kit.model.TxUi
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

/** The delete of the popup "Hapus". It outlives the popup, so the token reaches the toast. */
@HiltViewModel
internal class TxMenuViewModel @Inject constructor(
    private val deleteTransaction: DeleteTransactionUseCase,
    private val undo: UndoUseCase,
    private val transactions: TransactionDao,
) : ViewModel() {
    /** The row the popup asks about, with its admin fee. */
    var asked by mutableStateOf<Pair<TxUi, Double?>?>(null)
        private set

    fun ask(tx: TxUi) {
        viewModelScope.launch {
            val fee = transactions.findById(TransactionId(tx.id).feeId().value)?.takeUnless { it.isDeleted }
            asked = tx to fee?.amount
        }
    }

    fun dismiss() {
        asked = null
    }

    fun delete(tx: TxUi, onDeleted: (UndoToken) -> Unit) {
        asked = null
        viewModelScope.launch {
            deleteTransaction(tx.id)?.let(onDeleted)
        }
    }

    /** In the scope of the app: the page may be gone when Batalin is tapped. */
    fun undo(token: UndoToken, onFailed: () -> Unit) {
        undo.launch(token, onFailed)
    }
}

@Composable
internal fun txMenu(): (TxUi) -> List<HoldAction> {
    val viewModel: TxMenuViewModel = screenScopedViewModel()
    val nav = navigation()
    val overlay = LocalKitOverlay.current

    val edit = stringResource(R.string.k3_common_edit)
    val copy = stringResource(R.string.k3_common_copy)
    val template = stringResource(R.string.k3_common_make_template)
    val delete = stringResource(R.string.k3_common_delete)
    val deleted = stringResource(R.string.k3_common_deleted)
    val undo = stringResource(R.string.k3_common_undo)
    val undoFailed = stringResource(R.string.k3_common_undo_failed)

    viewModel.asked?.let { (tx, fee) ->
        DeleteTxPopup(
            tx = tx,
            fee = fee,
            onConfirm = {
                viewModel.delete(tx) { token ->
                    overlay.show(
                        KitToast(deleted, undo) {
                            viewModel.undo(token) { overlay.show(KitToast(undoFailed, isError = true)) }
                        }
                    )
                }
            },
            onDismiss = viewModel::dismiss,
        )
    }

    return remember(viewModel, nav, edit, copy, template, delete) {
        val menu: (TxUi) -> List<HoldAction> = { tx ->
            listOf(
                HoldAction(edit, R.drawable.kit_edit) {
                    nav.navigateTo(EditTransactionScreen(initialTransactionId = tx.id, type = tx.type))
                },
                HoldAction(copy, R.drawable.kit_copy) {
                    nav.navigateTo(
                        EditTransactionScreen(initialTransactionId = null, type = tx.type, copyOf = tx.id)
                    )
                },
                HoldAction(template, R.drawable.kit_template) {
                    nav.navigateTo(EditTemplateScreen(templateId = null, fromTransactionId = tx.id))
                },
                HoldAction(delete, R.drawable.kit_trash, isApart = true) { viewModel.ask(tx) },
            )
        }
        menu
    }
}
