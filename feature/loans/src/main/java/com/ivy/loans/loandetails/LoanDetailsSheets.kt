package com.ivy.loans.loandetails

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

import com.ivy.data.model.LoanType
import com.ivy.loans.LoanMovePopup
import com.ivy.loans.dueDates
import com.ivy.loans.loanTile
import com.ivy.loans.toKit
import com.ivy.navigation.EditAccountScreen
import com.ivy.navigation.TransactionsScreen
import com.ivy.ui.R
import com.ivy.ui.kit.component.KitTile
import com.ivy.ui.kit.frame.ConfirmPopup
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalKitOverlay
import com.ivy.ui.kit.frame.SheetLink
import com.ivy.ui.kit.frame.WaitSheet
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.input.AccountSheet
import com.ivy.ui.kit.input.DateSheet
import com.ivy.ui.kit.input.KitChoice
import com.ivy.ui.kit.input.ListSheet
import com.ivy.ui.kit.input.TextSheet
import com.ivy.ui.kit.model.OptionUi
import kotlinx.collections.immutable.toImmutableList

private const val NameMax = 24
private const val NoteMax = 200
private val ItemSize = 60.dp
private val Types = listOf(LoanType.LEND, LoanType.BORROW)

/** The toast of a deleted loan or record, with "Batalin". */
@Composable
internal fun rememberDeletedToast(): (undo: (onFailed: () -> Unit) -> Unit) -> Unit {
    val overlay = LocalKitOverlay.current
    val deleted = stringResource(R.string.k3_common_deleted)
    val undo = stringResource(R.string.k3_common_undo)
    val failed = stringResource(R.string.k3_common_undo_failed)
    return remember(overlay, deleted, undo, failed) {
        fun(restore: (onFailed: () -> Unit) -> Unit) {
            overlay.show(
                KitToast(deleted, undo) { restore { overlay.show(KitToast(failed, isError = true)) } }
            )
        }
    }
}

@Composable
internal fun LoanSheets(
    page: LoanPage,
    state: LoanPageState,
    sheet: LoanSheet?,
    actions: LoanActions,
    onClose: () -> Unit,
) {
    val loan = page.loan
    when (sheet) {
        LoanSheet.Name -> TextSheet(
            title = stringResource(R.string.k3_common_name),
            value = loan.name,
            onSave = { name ->
                onClose()
                actions.save { LoanPageEvent.Rename(name, it) }
            },
            onDismiss = onClose,
            placeholder = stringResource(R.string.k3_input_name_hint),
            max = NameMax,
        )

        LoanSheet.Note -> TextSheet(
            title = stringResource(R.string.k3_common_note),
            value = loan.note.orEmpty(),
            onSave = { note ->
                onClose()
                actions.save { LoanPageEvent.SetNote(note, it) }
            },
            onDismiss = onClose,
            placeholder = stringResource(R.string.k3_input_note_hint),
            max = NoteMax,
            isOptional = true,
            isNote = true,
        )

        LoanSheet.Due -> DueSheet(page, actions, onClose)
        LoanSheet.Account -> LoanAccountSheet(page, actions, onClose)
        LoanSheet.Type -> ListSheet(
            title = stringResource(R.string.k3_common_type),
            options = Types.map { OptionUi(title = stringResource(it.nameRes())) },
            selected = Types.indexOf(loan.type),
            onPick = { i ->
                onClose()
                if (Types[i] != loan.type) actions.save { LoanPageEvent.SetType(Types[i], it) }
            },
            onDismiss = onClose,
        )

        LoanSheet.Delete -> DeleteLoan(page, actions, onClose)
        null -> Unit
    }
    MoveDialogs(page, state, actions)
}

@Composable
private fun DueSheet(page: LoanPage, actions: LoanActions, onClose: () -> Unit) {
    val dates = dueDates(page.loan, page.sum)
    val next = dates.getOrNull(page.sum.paidCoupons)
    val (min, max) = dueLimits(kitNow().toLocalDate(), next)
    DateSheet(
        title = stringResource(R.string.k3_loan_due),
        date = next,
        onSave = { date ->
            onClose()
            actions.save { LoanPageEvent.SetDue(date, it) }
        },
        onDismiss = onClose,
        min = min,
        max = max,
    )
}

@Composable
private fun LoanAccountSheet(page: LoanPage, actions: LoanActions, onClose: () -> Unit) {
    val account = page.account
    val open = account?.let { stringResource(R.string.k3_common_open_item, it.name) }
    AccountSheet(
        accounts = page.accounts.map { it.toKit(page.baseCurrency) }.toImmutableList(),
        choice = KitChoice.One(account?.id) { id ->
            onClose()
            if (id != null) actions.pickAccount(id)
        },
        onDismiss = onClose,
        onNew = {
            onClose()
            actions.open(EditAccountScreen(accountId = null))
        },
        action = {
            if (account != null && open != null) {
                SheetLink(
                    text = open,
                    onClick = {
                        onClose()
                        actions.open(TransactionsScreen(accountId = account.id, categoryId = null))
                    },
                )
            }
        },
    )
}

@Composable
private fun MoveDialogs(page: LoanPage, state: LoanPageState, actions: LoanActions) {
    state.ask?.let { ask ->
        LoanMovePopup(
            account = ask.accountName,
            text = stringResource(
                R.string.k3_loan_move_text,
                money(ask.rest, ask.currency),
                money(ask.newRest, ask.newCurrency),
            ),
            name = page.loan.name,
            onMove = { actions.save { LoanPageEvent.Move(ask.accountId, it) } },
            onDismiss = { actions.onEvent(LoanPageEvent.KeepAccount) },
        )
    }
    if (state.isMoving) WaitSheet(stringResource(R.string.k3_loan_wait))
}

/** "Hapus utang Raka?". The count is without "Pinjaman awal". */
@Composable
private fun DeleteLoan(page: LoanPage, actions: LoanActions, onClose: () -> Unit) {
    val toast = rememberDeletedToast()
    val count = page.rows.size
    val hasTransaction = page.hasTransaction || page.rows.any { it.hasTransaction }
    val account = page.account?.name
    val text = when {
        count > 0 && hasTransaction ->
            pluralStringResource(R.plurals.k3_loan_delete_records_balance, count, count)

        count > 0 -> pluralStringResource(R.plurals.k3_loan_delete_records, count, count)
        hasTransaction && account != null -> stringResource(R.string.k3_loan_delete_balance, account)
        else -> null
    }
    ConfirmPopup(
        title = stringResource(R.string.k3_loan_delete_title, page.loan.name),
        confirm = stringResource(R.string.k3_common_delete),
        onConfirm = {
            onClose()
            actions.save { LoanPageEvent.Delete(toast, it) }
        },
        onDismiss = onClose,
        text = text,
        item = { KitTile(loanTile(page.loan.name), size = ItemSize) },
    )
}
