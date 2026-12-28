package com.ivy.transaction

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.Navigation
import com.ivy.navigation.Picked
import com.ivy.navigation.Screen
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.component.KitButtonPair
import com.ivy.ui.kit.frame.BarIcon
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalKitOverlay
import com.ivy.ui.kit.frame.money
import com.ivy.ui.motion.isScreenCurrent

/** What the page of a transaction that exists does. */
internal class DetailActions(
    private val nav: Navigation,
    val form: DetailForm,
    val onEvent: (EditTransactionViewEvent) -> Unit,
    /** For what a toast does, which can be after the page is gone. */
    val onLateEvent: (EditTransactionViewEvent) -> Unit,
) {
    fun open(sheet: EntrySheet) {
        form.sheet = sheet
    }

    fun go(screen: Screen) {
        form.close()
        nav.navigateTo(screen)
    }

    /** A page that makes an account or a category, and brings it back. */
    fun create(screen: Screen, side: AccountSide = AccountSide.Source) {
        form.side = side
        form.isAway = true
        go(screen)
    }
}

/**
 * A transaction that exists (layar/transaksi.md). Every change is saved at once.
 *
 * @param state null while the transaction loads.
 * @param isGone it does not exist: the page closes.
 */
@Composable
internal fun BoxWithConstraintsScope.EntryDetail(
    screen: EditTransactionScreen,
    state: EditTransactionViewState?,
    onEvent: (EditTransactionViewEvent) -> Unit,
    onLateEvent: (EditTransactionViewEvent) -> Unit = onEvent,
    isGone: Boolean = false,
    form: DetailForm = rememberDetailForm(),
) {
    val nav = navigation()
    val actions = DetailActions(nav, form, onEvent, onLateEvent)
    val shown = state.takeUnless { isGone }
    DetailEffects(shown, isGone, actions)

    val isScheduled = shown?.isScheduled == true
    KitPage(
        bar = { DetailBar(screen, shown, actions, nav::leaveEntry) },
        bottom = if (shown != null && isScheduled) {
            { PlannedButtons(shown, actions) }
        } else {
            null
        }
    ) {
        if (shown == null) {
            item(key = "skeleton") { DetailSkeleton() }
        } else {
            item(key = "head") {
                DetailHead(
                    id = screen.initialTransactionId,
                    state = shown,
                    onAmount = { actions.open(EntrySheet.Amount) },
                    onName = { actions.open(EntrySheet.Name) }
                )
            }
            item(key = "rows") { DetailRows(shown, screen.isFee, actions) }
            if (!isScheduled && shown.others.isNotEmpty()) {
                item(key = "others") { OtherEntries(shown, actions) }
            }
        }
    }
    if (shown != null) DetailSheets(screen, shown, actions)
}

/** A payment that is planned and not paid yet. */
internal val EditTransactionViewState.isScheduled: Boolean
    get() = dueDate != null && dateTime == null

/** The name that the page shows: the one that was typed, else the category, else the type. */
@Composable
internal fun EditTransactionViewState.shownName(): String =
    title?.takeIf { it.isNotBlank() }
        ?: category?.name?.value?.takeIf { transactionType != TransactionType.TRANSFER }
        ?: stringResource(transactionType.nameRes())

internal fun TransactionType.nameRes(): Int = when (this) {
    TransactionType.EXPENSE -> R.string.k3_common_expense
    TransactionType.INCOME -> R.string.k3_common_income
    TransactionType.TRANSFER -> R.string.k3_common_transfer
}

@Composable
private fun DetailBar(
    screen: EditTransactionScreen,
    state: EditTransactionViewState?,
    actions: DetailActions,
    onBack: () -> Unit,
) {
    KitBar(
        title = stringResource((state?.transactionType ?: screen.type).nameRes()),
        onBack = onBack,
        mini = state?.let { money(it.amount, it.currency) }
    ) {
        BarIcon(
            icon = R.drawable.kit_b_copy,
            description = stringResource(R.string.k3_transaction_copy),
            onClick = { actions.onEvent(EditTransactionViewEvent.Duplicate) },
            enabled = state != null
        )
        if (state?.isScheduled != true) {
            BarIcon(
                icon = R.drawable.kit_b_trash,
                description = stringResource(R.string.k3_transaction_delete),
                onClick = { actions.open(EntrySheet.Delete) },
                enabled = state != null
            )
        }
    }
}

/** "Skip" and "Catat bayar" of a payment without a schedule. */
@Composable
private fun PlannedButtons(state: EditTransactionViewState, actions: DetailActions) {
    val onPaid = rememberUndoToast(stringResource(R.string.k3_common_recorded), actions.onLateEvent)
    val color = Kit.colors.bg
    val pay = if (state.transactionType == TransactionType.INCOME) {
        R.string.k3_input_bill_get
    } else {
        R.string.k3_input_bill_pay
    }
    KitButtonPair(
        left = stringResource(R.string.k3_common_skip),
        onLeft = { actions.open(EntrySheet.Skip) },
        right = stringResource(pay),
        onRight = { actions.onEvent(EditTransactionViewEvent.PayPlanned(onPaid)) },
        modifier = Modifier
            .drawBehind {
                // The page fades out above the buttons and is covered beside and below them
                val fade = FadeAbove.toPx()
                val side = PageSide.toPx()
                drawRect(
                    brush = Brush.verticalGradient(listOf(Color.Transparent, color), -fade, 0f),
                    topLeft = Offset(-side, -fade),
                    size = Size(size.width + side * 2, fade)
                )
            }
            .fillMaxWidth()
    )
}

private val FadeAbove = 28.dp
private val PageSide = 20.dp

@Composable
private fun DetailEffects(
    state: EditTransactionViewState?,
    isGone: Boolean,
    actions: DetailActions,
) {
    val overlay = LocalKitOverlay.current
    val nav = navigation()
    val gone = stringResource(R.string.k3_transaction_gone)
    LaunchedEffect(isGone) {
        if (isGone) {
            overlay.show(KitToast(gone))
            nav.leaveEntry()
        }
    }

    val failed = stringResource(R.string.k3_common_not_saved)
    val retry = stringResource(R.string.k3_common_retry)
    val noRate = stringResource(R.string.k3_common_no_rate)
    val notice = state?.detail?.notice
    val late by rememberUpdatedState(actions.onLateEvent)
    LaunchedEffect(notice?.serial) {
        if (notice == null) return@LaunchedEffect
        overlay.show(
            if (notice.isSaveFailed) {
                KitToast(failed, retry, isError = true) { late(EditTransactionViewEvent.RetrySave) }
            } else {
                KitToast(noRate, isError = true)
            }
        )
        late(EditTransactionViewEvent.NoticeShown)
    }

    val form = actions.form
    val isCurrent = isScreenCurrent()
    val isLoaded = state != null
    LaunchedEffect(isCurrent, isLoaded) {
        if (isCurrent && isLoaded && form.isAway) {
            form.isAway = false
            actions.onEvent(EditTransactionViewEvent.Refresh(nav.takeResult() as? Picked, form.side))
        }
    }
}

/** The page of one transaction without its viewModel: for the pictures of a wide window. */
@Composable
fun EntryDetailUi(screen: EditTransactionScreen, state: EditTransactionViewState, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier) { EntryDetail(screen = screen, state = state, onEvent = {}) }
}
