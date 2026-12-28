package com.ivy.loans

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ivy.domain.money.LoanStepKind
import com.ivy.ui.R
import com.ivy.ui.kit.component.KitTile
import com.ivy.ui.kit.frame.ConfirmPopup

private val ItemSize = 60.dp

/**
 * "Hapus bayaran 300.000?" (satu-utang.md). [amount] is written already, [account] = the one of its transaction,
 * null without a transaction.
 */
@Composable
internal fun LoanRecordDeletePopup(
    kind: LoanStepKind,
    amount: String,
    name: String,
    account: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val title = when (kind) {
        LoanStepKind.PAYMENT -> R.string.k3_loan_record_delete_pay
        LoanStepKind.INTEREST -> R.string.k3_loan_record_delete_interest
        LoanStepKind.MORE -> R.string.k3_loan_record_delete_more
        LoanStepKind.RETURN -> R.string.k3_loan_record_delete_return
    }
    ConfirmPopup(
        title = stringResource(title, amount),
        confirm = stringResource(R.string.k3_common_delete),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        text = account?.let { stringResource(R.string.k3_loan_delete_balance, it) },
        item = { KitTile(loanTile(name), size = ItemSize) },
    )
}

/** "Pindah ke GoPay?", also for the account of a loan or a record that is changed elsewhere. */
@Composable
internal fun LoanMovePopup(
    account: String,
    text: String,
    name: String,
    onMove: () -> Unit,
    onDismiss: () -> Unit,
) {
    ConfirmPopup(
        title = stringResource(R.string.k3_loan_move_title, account),
        confirm = stringResource(R.string.k3_loan_move),
        onConfirm = onMove,
        onDismiss = onDismiss,
        text = text,
        item = { KitTile(loanTile(name), size = ItemSize) },
    )
}
