package com.ivy.transaction

import com.ivy.ui.kit.frame.WaitSheet
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight // kit-ok: for sizes made with Kit.type.style
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.domain.undo.UndoToken
import com.ivy.legacy.ui.kit.DeleteTxPopup
import com.ivy.legacy.ui.kit.rememberKitEntry
import com.ivy.legacy.ui.kit.toUi
import com.ivy.navigation.EditAccountScreen
import com.ivy.navigation.EditCategoryScreen
import com.ivy.navigation.EditPlannedScreen
import com.ivy.navigation.EditTemplateScreen
import com.ivy.navigation.EditTransactionScreen
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.frame.ConfirmPopup
import com.ivy.ui.kit.component.KitPill
import com.ivy.ui.kit.component.KitTile
import com.ivy.ui.kit.component.Segmented
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalKitOverlay
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.input.AccountSheet
import com.ivy.ui.kit.input.AmountSheet
import com.ivy.ui.kit.input.CategorySheet
import com.ivy.ui.kit.input.DateSheet
import com.ivy.ui.kit.input.DateTimeSheet
import com.ivy.ui.kit.input.KitChoice
import com.ivy.ui.kit.input.PickSheet
import com.ivy.ui.kit.model.OptionUi
import com.ivy.ui.kit.model.TileUi
import com.ivy.ui.kit.model.TxUi
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID
import kotlinx.collections.immutable.toImmutableList

private val PopupTile = 60.dp

// The sheet already has air below its title, the picture has the segments that much higher
private val SegmentUp = (-4).dp
private val BelowSegment = 12.dp
private val AboveLeft = 6.dp
private val AbovePill = 4.dp
private val BelowPill = 14.dp
private val AboveKeys = 12.dp
private const val LeftCap = .048f
private const val SegmentCap = 4.2f
private const val LeftSize = 14.5f
private const val LeftHeight = 1.3f
private const val LeftSpacing = -.0166f
private const val RateDecimals = 4

internal enum class EntrySheet {
    Amount, Name, Category, Account, Destination, Rate, Fee, Date, Note, Tags, More, Delete, Skip
}

/** One sheet or popup is open at a time. */
@Stable
internal class DetailForm(
    sheet: MutableState<EntrySheet?>,
    side: MutableState<AccountSide>,
    away: MutableState<Boolean>,
) {
    var sheet: EntrySheet? by sheet

    /** Of the account that a new one is added for. */
    var side: AccountSide by side

    /** A page was opened from a sheet, which can bring something back. */
    var isAway: Boolean by away

    fun close() {
        sheet = null
    }
}

@Composable
internal fun rememberDetailForm(sheet: EntrySheet? = null): DetailForm {
    val open = rememberSaveable { mutableStateOf(sheet) }
    val side = rememberSaveable { mutableStateOf(AccountSide.Source) }
    val away = rememberSaveable { mutableStateOf(false) }
    return remember(open, side, away) { DetailForm(open, side, away) }
}

/** Says [message] with "Batalin". It outlives the page. */
@Composable
internal fun rememberUndoToast(
    message: String,
    onEvent: (EditTransactionViewEvent) -> Unit,
): (UndoToken) -> Unit {
    val overlay = LocalKitOverlay.current
    val undo = stringResource(R.string.k3_common_undo)
    val failed = stringResource(R.string.k3_common_undo_failed)
    return { token ->
        overlay.show(
            KitToast(message, undo) {
                onEvent(
                    EditTransactionViewEvent.Undo(token) { overlay.show(KitToast(failed, isError = true)) }
                )
            }
        )
    }
}

/**
 * What stays on the account after this change, only when the change takes it below zero.
 * Null for an income and for an account that was already empty without this transaction.
 */
internal fun leftOfChange(
    state: EditTransactionViewState,
    type: TransactionType,
    amount: Double,
): Double? {
    val balance = state.account?.let { state.entry.balances?.get(it.id) }
    if (balance == null || type == TransactionType.INCOME) return null
    val counted = when {
        state.isScheduled -> 0.0
        state.transactionType == TransactionType.INCOME -> -state.amount
        else -> state.amount
    }
    val without = balance + counted
    val left = without - amount
    return left.takeIf { without >= 0 && left < 0 && left < balance }
}

@Composable
internal fun DetailSheets(
    screen: EditTransactionScreen,
    state: EditTransactionViewState,
    actions: DetailActions,
) {
    val form = actions.form
    val onEvent = actions.onEvent
    val fee = rememberKitEntry(state.fee, value = state.fee ?: 0.0, currency = state.currency, replaces = true)
    RateSheets(state, actions)
    LoanMoveDialogs(state, onEvent)
    // The rate that a destination waits for comes before everything else
    if (state.detail.rateAsk != null) return
    when (form.sheet) {
        EntrySheet.Amount -> AmountEntrySheet(screen.isFee, state, actions)
        EntrySheet.Name -> NameSheet(state, onEvent, form::close)
        EntrySheet.Category -> CategoryEntrySheet(state, actions)
        EntrySheet.Account -> AccountEntrySheet(state, AccountSide.Source, actions)
        EntrySheet.Destination -> AccountEntrySheet(state, AccountSide.Destination, actions)
        EntrySheet.Fee -> FeeSheet(state, fee, onEvent, form::close)
        EntrySheet.Date -> DateEntrySheet(state, actions)
        EntrySheet.Note -> NoteSheet(state, onEvent, form::close)
        EntrySheet.Tags -> TagsSheet(state, onEvent, form::close)
        EntrySheet.More -> MoreSheet(screen, state, actions)
        EntrySheet.Delete -> DeletePopup(screen.initialTransactionId, state, actions)
        EntrySheet.Skip -> SkipPopup(state, actions)
        EntrySheet.Rate, null -> Unit
    }
}

/** "Pindah ke GoPay?" of the debt that the transaction belongs to (layar/satu-utang.md). */
@Composable
private fun LoanMoveDialogs(state: EditTransactionViewState, onEvent: (EditTransactionViewEvent) -> Unit) {
    state.detail.loanMove?.let { ask ->
        val to = ask.account.currency ?: state.baseCurrency
        ConfirmPopup(
            title = stringResource(R.string.k3_loan_move_title, ask.account.name),
            confirm = stringResource(R.string.k3_loan_move),
            onConfirm = { onEvent(EditTransactionViewEvent.OnMoveLoan) },
            onDismiss = { onEvent(EditTransactionViewEvent.OnKeepLoanAccount) },
            text = stringResource(
                if (ask.isRecord) R.string.k3_loan_move_record_text else R.string.k3_loan_move_text,
                money(ask.amount, ask.currency),
                money(ask.newAmount, to),
            ),
            item = { KitTile(TileUi.Letter(ask.name.trim().take(1).uppercase()), size = PopupTile) },
        )
    }
    if (state.detail.isLoanMoving) WaitSheet(stringResource(R.string.k3_loan_wait))
}

/** The rate of a transfer that exists, or of the destination that it is about to get. */
@Composable
private fun RateSheets(state: EditTransactionViewState, actions: DetailActions) {
    val form = actions.form
    val ask = state.detail.rateAsk
    val exchange = state.customExchangeRateState
    val to = ask ?: state.toAccount
    val quote = quoteOf(
        state.currency,
        to?.currency ?: state.baseCurrency,
        state.baseCurrency,
        if (ask == null) exchange.exchangeRate else 0.0
    )
    val entry = rememberKitEntry(
        quote.of,
        quote.to,
        value = quote.value ?: 0.0,
        currency = quote.to,
        decimals = RateDecimals,
        replaces = true
    )
    if (ask != null) {
        RateSheet(
            state = state.copy(entry = state.entry.copy(isRateTyped = false)),
            quote = quote,
            from = state.currency,
            entry = entry,
            onDismiss = { actions.onEvent(EditTransactionViewEvent.OnDestinationRate(null)) }
        ) { actions.onEvent(EditTransactionViewEvent.OnDestinationRate(it)) }
    } else if (form.sheet == EntrySheet.Rate && exchange.showCard) {
        RateSheet(state, quote, state.currency, entry, form::close) {
            actions.onEvent(EditTransactionViewEvent.UpdateExchangeRate(it))
            form.close()
        }
    }
}

/** The amount and, where it can change, the type. Both count at "Simpan". */
@Composable
private fun AmountEntrySheet(
    isFee: Boolean,
    state: EditTransactionViewState,
    actions: DetailActions,
) {
    val entry = rememberKitEntry(value = state.amount, currency = state.currency, replaces = true)
    var chosen by rememberSaveable { mutableStateOf(state.transactionType) }
    val types = EntryTypes.takeUnless { isFee || state.detail.loan != null }
    val isNewTransfer = chosen == TransactionType.TRANSFER && state.transactionType != chosen

    fun save(amount: Double, then: EntrySheet?) {
        if (amount != state.amount) actions.onEvent(EditTransactionViewEvent.OnAmountChanged(amount))
        if (isNewTransfer) {
            // It becomes one together with its destination
            actions.open(EntrySheet.Destination)
            return
        }
        if (chosen != state.transactionType) {
            actions.onEvent(EditTransactionViewEvent.OnSetTransactionType(chosen))
        }
        actions.form.sheet = then
    }

    val hasPill = chosen != TransactionType.INCOME && state.fee == null &&
        !isFee && !isNewTransfer && !state.isScheduled
    AmountSheet(
        title = stringResource(R.string.k3_common_amount),
        entry = entry,
        onSave = { save(it, then = null) },
        onDismiss = actions.form::close,
        above = {
            if (types != null) {
                Segmented(
                    items = types.map { stringResource(it.nameRes()) },
                    selected = types.indexOf(chosen),
                    onSelect = { chosen = types[it] },
                    modifier = Modifier.offset(y = SegmentUp),
                    cap = SegmentCap
                )
                Spacer(Modifier.height(BelowSegment))
            }
        },
        below = {
            val value = entry.value ?: 0.0
            LeftLine(state.account, leftOfChange(state, chosen, value), state.currency)
            if (hasPill) {
                Spacer(Modifier.height(AbovePill))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    KitPill(
                        text = stringResource(R.string.k3_transaction_add_fee),
                        onClick = { entry.value?.let { save(it, then = EntrySheet.Fee) } }
                    )
                }
                Spacer(Modifier.height(BelowPill))
            } else {
                Spacer(Modifier.height(AboveKeys))
            }
        }
    )
}

/** "Sisa GoPay −8.615.500". Its place is kept while there is nothing to say. */
@Composable
private fun LeftLine(account: Account?, left: Double?, currency: String) {
    val type = Kit.type
    val text = left?.let {
        stringResource(R.string.k3_entry_left, account?.name.orEmpty(), money(it, currency))
    }
    Column(Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(AboveLeft))
        BasicText(
            text = text.orEmpty(),
            modifier = Modifier.fillMaxWidth(),
            style = type.style(LeftSize, type.k, LeftHeight, FontWeight.SemiBold, LeftSpacing, LeftCap) // kit-ok: 04
                .copy(color = Kit.colors.on, textAlign = TextAlign.Center),
            maxLines = 1
        )
    }
}

@Composable
private fun CategoryEntrySheet(state: EditTransactionViewState, actions: DetailActions) {
    val form = actions.form
    // A transfer is filed under a category of the expenses
    val type = state.transactionType.takeIf { it != TransactionType.TRANSFER } ?: TransactionType.EXPENSE
    CategorySheet(
        categories = state.categories.map { it.toUi(type) }.toImmutableList(),
        choice = KitChoice.One(state.category?.id?.value) { id ->
            val category = state.categories.find { it.id.value == id }
            actions.onEvent(EditTransactionViewEvent.OnCategoryChanged(category))
            form.close()
        },
        onDismiss = form::close,
        onNew = { actions.create(EditCategoryScreen(categoryId = null, type = type, name = null)) },
        onEdit = { actions.create(EditCategoryScreen(it, type, name = null)) }
    )
}

/** Rows, without balances. */
@Composable
private fun AccountEntrySheet(
    state: EditTransactionViewState,
    side: AccountSide,
    actions: DetailActions,
) {
    val form = actions.form
    val isSource = side == AccountSide.Source
    val isTransfer = state.transactionType == TransactionType.TRANSFER
    val selected = if (isSource) state.account else state.toAccount
    val accounts = state.accounts
    val title = when {
        !isSource -> R.string.k3_common_to
        isTransfer -> R.string.k3_common_from
        else -> R.string.k3_common_account
    }
    AccountSheet(
        accounts = accounts.map { it.toKit(state).copy(balance = null) }.toImmutableList(),
        choice = KitChoice.One(selected?.id?.takeIf { isSource || isTransfer }) { id ->
            accounts.find { it.id == id }?.let { actions.onEvent(pickEvent(it, isSource, isTransfer)) }
            form.close()
        },
        onDismiss = form::close,
        title = stringResource(title),
        // A transfer that is being made can't go back to where it comes from
        exclude = setOfNotNull(state.account?.id.takeUnless { isSource || isTransfer }),
        onNew = { actions.create(EditAccountScreen(accountId = null), side) }
    )
}

private fun pickEvent(
    account: Account,
    isSource: Boolean,
    isTransfer: Boolean,
): EditTransactionViewEvent = when {
    isSource -> EditTransactionViewEvent.OnAccountChanged(account)
    isTransfer -> EditTransactionViewEvent.OnToAccountChanged(account)
    else -> EditTransactionViewEvent.ToTransfer(account)
}

/** A payment that waits has only a day. */
@Composable
private fun DateEntrySheet(state: EditTransactionViewState, actions: DetailActions) {
    val form = actions.form
    val zone = ZoneId.systemDefault()
    fun choose(event: EditTransactionViewEvent) {
        actions.onEvent(event)
        form.close()
    }
    if (state.isScheduled) {
        DateSheet(
            title = stringResource(R.string.k3_common_date),
            date = state.dueDate?.atZone(zone)?.toLocalDate(),
            onSave = { choose(EditTransactionViewEvent.OnDateTimeChanged(it.atTime(LocalTime.NOON))) },
            onDismiss = form::close
        )
    } else {
        val now = kitNow()
        val at = state.dateTime?.atZone(zone)?.toLocalDateTime() ?: now
        DateTimeSheet(
            dateTime = at,
            onSave = { choose(EditTransactionViewEvent.OnDateTimeChanged(it)) },
            onDismiss = form::close,
            // One of 2.0 can be in the future, it stays there
            max = at.takeIf { it > now }
        )
    }
}

@Composable
private fun MoreSheet(
    screen: EditTransactionScreen,
    state: EditTransactionViewState,
    actions: DetailActions,
) {
    val choices = moreChoices(state, screen.isFee)
    val options = choices.map { OptionUi(title = stringResource(it.label), tile = TileUi.Plain(it.icon)) }
    PickSheet(
        title = stringResource(R.string.k3_common_more),
        options = options.toImmutableList(),
        onPick = { index ->
            actions.form.close()
            when (choices[index]) {
                MoreChoice.Fee -> actions.open(EntrySheet.Fee)
                MoreChoice.Category -> actions.open(EntrySheet.Category)
                MoreChoice.Repeat -> actions.go(repeatOf(state))
                MoreChoice.Template -> actions.go(
                    EditTemplateScreen(templateId = null, fromTransactionId = screen.initialTransactionId)
                )
            }
        },
        onDismiss = actions.form::close
    )
}

/** A new subscription with what this transaction has. */
private fun repeatOf(state: EditTransactionViewState): EditPlannedScreen = EditPlannedScreen(
    plannedPaymentRuleId = null,
    type = state.transactionType,
    amount = state.amount,
    accountId = state.account?.id,
    categoryId = state.category?.id?.value,
    title = state.title,
    description = state.description,
    startDate = state.dateTime?.atZone(ZoneId.systemDefault())?.toLocalDate(),
    tagIds = state.transactionAssociatedTags.map { it.value },
    fromEntry = true
)

/** The popup of every list, only the delete happens here. */
@Composable
private fun DeletePopup(
    id: UUID?,
    state: EditTransactionViewState,
    actions: DetailActions,
) {
    if (id == null) return
    val onDeleted = rememberUndoToast(stringResource(R.string.k3_common_deleted), actions.onLateEvent)
    val isTransfer = state.transactionType == TransactionType.TRANSFER
    val name = state.title?.takeIf { it.isNotBlank() }
    DeleteTxPopup(
        tx = TxUi(
            id = id,
            type = state.transactionType,
            title = name,
            category = state.category?.name?.value?.takeUnless { isTransfer },
            tile = state.tile(),
            date = kitNow().toLocalDate(),
            amount = state.amount,
            currency = state.currency,
            accountId = state.account?.id,
            account = state.account?.name,
            toAccountId = state.toAccount?.id,
            toAccount = state.toAccount?.name?.takeIf { isTransfer }
        ),
        fee = state.fee,
        onConfirm = {
            actions.form.close()
            actions.onEvent(EditTransactionViewEvent.Delete(onDeleted))
        },
        onDismiss = actions.form::close
    )
}

@Composable
private fun SkipPopup(state: EditTransactionViewState, actions: DetailActions) {
    val onSkipped = rememberUndoToast(stringResource(R.string.k3_common_skipped), actions.onLateEvent)
    ConfirmPopup(
        title = stringResource(R.string.k3_common_skip_title, state.shownName()),
        confirm = stringResource(R.string.k3_common_skip),
        onConfirm = {
            actions.form.close()
            actions.onEvent(EditTransactionViewEvent.SkipPlanned(onSkipped))
        },
        onDismiss = actions.form::close,
        text = stringResource(R.string.k3_common_skip_text_once),
        item = { KitTile(state.tile(), size = PopupTile) }
    )
}
