package com.ivy.ui.kit.input

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.frame.HoldAction
import com.ivy.ui.kit.frame.KitLayer
import com.ivy.ui.kit.frame.KitLayerKind
import com.ivy.ui.kit.model.BillUi
import java.time.LocalDateTime

@Immutable
class BillActions(
    val onOpen: (BillUi) -> Unit,
    val onPay: (BillUi) -> Unit,
    val onSkip: (BillUi) -> Unit,
    /** Opens [SkipAllPopup]. */
    val onSkipAll: () -> Unit,
)

/**
 * "Telat" and "Berikutnya". [isFolded] null = never folded, else [onFold]. [hasAccount] false on the page of an account.
 * [nextTitle] = other title for the second group: name of the month in Saldo.
 */
fun LazyListScope.scheduleRows(
    late: List<BillUi>,
    next: List<BillUi>,
    actions: BillActions,
    isFolded: Boolean? = null,
    onFold: () -> Unit = {},
    hasAccount: Boolean = true,
    firstTop: Dp = 30.dp,
    nextTitle: String? = null,
) {
    TODO("04b ScheduleRows")
}

/** Flies with `sub-<ruleId>`, without a rule with `tx-<id>`. [actions] = HoldMenu. [subtitle] null = date, and the interval if it is not a month. */
@Composable
fun BillRow(
    bill: BillUi,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    hasAccount: Boolean = true,
    minHeight: Dp = KitSize.Row,
    subtitle: String? = null,
    selected: Boolean = false,
    actions: List<HoldAction> = emptyList(),
) {
    TODO("04b ScheduleRows")
}

/** "Catat bayar" and "Skip" below a late one. */
@Composable
fun BillPills(bill: BillUi, onPay: () -> Unit, onSkip: () -> Unit, modifier: Modifier = Modifier) {
    TODO("04b ScheduleRows")
}

/** [bills] = all that are skipped; the first 3 tiles stand side by side in the popup. */
@Composable
fun SkipAllPopup(bills: List<BillUi>, onSkip: () -> Unit, onDismiss: () -> Unit) {
    KitLayer(KitLayerKind.Popup, onDismiss) { TODO("04b ScheduleRows") }
}

/**
 * Pays one due payment. [bill] with the changes for this payment only: the caller keeps them (amount, account, [date], [note]).
 * [onAmount] and the others open their sheet in the place of this one: the page stops composing this sheet and composes that
 * one, afterwards the other way round. [onOpen] null = already in Langganan.
 */
@Composable
fun BillSheet(
    bill: BillUi,
    date: LocalDateTime,
    note: String?,
    onAmount: () -> Unit,
    onDate: () -> Unit,
    onAccount: () -> Unit,
    onNote: () -> Unit,
    onPay: () -> Unit,
    onSkip: () -> Unit,
    onDismiss: () -> Unit,
    onOpen: (() -> Unit)?,
) {
    KitLayer(KitLayerKind.Sheet, onDismiss) { TODO("04b BillSheet") }
}
