package com.ivy.planned.edit

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.legacy.ui.kit.rememberKitEntry
import com.ivy.navigation.EditAccountScreen
import com.ivy.navigation.EditCategoryScreen
import com.ivy.navigation.Screen
import com.ivy.ui.R
import com.ivy.ui.kit.component.KitTile
import com.ivy.ui.kit.frame.ConfirmPopup
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.input.AccountSheet
import com.ivy.ui.kit.input.AmountSheet
import com.ivy.ui.kit.input.BillSheet
import com.ivy.ui.kit.input.CategorySheet
import com.ivy.ui.kit.input.DateSheet
import com.ivy.ui.kit.input.DateTimeSheet
import com.ivy.ui.kit.input.IntervalSheet
import com.ivy.ui.kit.input.KitChoice
import com.ivy.ui.kit.input.ListSheet
import com.ivy.ui.kit.input.TagSheet
import com.ivy.ui.kit.input.TextSheet
import com.ivy.ui.kit.kitBillDay
import com.ivy.ui.kit.KitLogoTint
import com.ivy.ui.kit.kitLogoOf
import com.ivy.ui.kit.model.OptionUi
import com.ivy.ui.kit.model.TileUi

private val PopupTile = 60.dp

/** What lies open on one subscription. The Bill ones replace the sheet of the payment and come back to it. */
internal enum class SubSheet {
    Price, Name, Schedule, Date, Account, Category, Type, Note, Tags,
    Bill, BillAmount, BillDate, BillAccount, BillNote,
    SkipAsk, StopAsk,
}

/** What the sheets do. */
internal class SubActions(
    val onEvent: (EditPlannedScreenEvent) -> Unit,
    /** Null closes. */
    val show: (SubSheet?) -> Unit,
    /** Another screen, which can bring something back. */
    val open: (Screen) -> Unit,
    val onProblem: (PlannedProblem) -> Unit,
    val onSkip: () -> Unit,
    val onStop: () -> Unit,
    val onPay: () -> Unit,
) {
    fun change(change: PlannedChange) {
        show(null)
        onEvent(EditPlannedScreenEvent.OnChange(change, onProblem))
    }
}

@Composable
internal fun SubSheets(
    state: EditPlannedScreenState,
    sheet: SubSheet?,
    /** Of the DateSheet: "Berikutnya", or "Mulai" in the form. */
    dateTitle: String,
    actions: SubActions,
) {
    val close = { actions.show(null) }
    when (sheet) {
        SubSheet.Price -> PriceSheet(state, actions)
        SubSheet.Name -> TextSheet(
            title = stringResource(R.string.k3_common_name),
            value = state.title,
            onSave = { actions.change(PlannedChange.Title(it)) },
            onDismiss = close
        )

        SubSheet.Schedule -> IntervalSheet(
            title = stringResource(R.string.k3_common_schedule),
            interval = state.every,
            onPick = { actions.change(PlannedChange.Schedule(it)) },
            onDismiss = close
        )

        SubSheet.Date -> DateSheet(
            title = dateTitle,
            date = state.date,
            onSave = { actions.change(PlannedChange.Date(it)) },
            onDismiss = close,
            min = state.minDate,
            max = state.maxDate
        )

        SubSheet.Account -> PlannedAccountSheet(state, actions)
        SubSheet.Category -> PlannedCategorySheet(state, actions)
        SubSheet.Type -> TypeSheet(state, actions)
        SubSheet.Note -> TextSheet(
            title = stringResource(R.string.k3_common_note),
            value = state.note.orEmpty(),
            onSave = { actions.change(PlannedChange.Note(it)) },
            onDismiss = close,
            placeholder = stringResource(R.string.k3_input_note_hint),
            isOptional = true,
            isNote = true
        )

        SubSheet.Tags -> PlannedTagSheet(state, actions.onEvent, close)
        SubSheet.Bill, SubSheet.BillAmount, SubSheet.BillDate, SubSheet.BillAccount, SubSheet.BillNote ->
            BillSheets(state, sheet, actions)

        SubSheet.SkipAsk -> SkipPopup(state, actions)
        SubSheet.StopAsk -> StopPopup(state, actions)
        null -> Unit
    }
}

@Composable
private fun PriceSheet(state: EditPlannedScreenState, actions: SubActions) {
    AmountSheet(
        title = stringResource(R.string.k3_sub_price),
        entry = rememberKitEntry(
            state.amount,
            value = state.amount,
            currency = state.currency,
            replaces = true
        ),
        onSave = { actions.change(PlannedChange.Amount(it)) },
        onDismiss = { actions.show(null) }
    )
}

@Composable
private fun PlannedAccountSheet(state: EditPlannedScreenState, actions: SubActions) {
    AccountSheet(
        accounts = state.accounts,
        choice = KitChoice.One(state.account?.id) { id ->
            if (id != null) actions.change(PlannedChange.Account(id))
        },
        onDismiss = { actions.show(null) },
        onNew = { actions.open(EditAccountScreen(accountId = null)) },
        onEdit = { actions.open(EditAccountScreen(accountId = it)) }
    )
}

@Composable
private fun PlannedCategorySheet(state: EditPlannedScreenState, actions: SubActions) {
    CategorySheet(
        categories = state.categories,
        choice = KitChoice.One(state.category?.id) { actions.change(PlannedChange.Category(it)) },
        onDismiss = { actions.show(null) },
        onNew = { actions.open(EditCategoryScreen(categoryId = null, type = state.type, name = null)) },
        onEdit = { actions.open(EditCategoryScreen(categoryId = it, type = state.type, name = null)) }
    )
}

@Composable
private fun TypeSheet(state: EditPlannedScreenState, actions: SubActions) {
    val types = listOf(TransactionType.EXPENSE, TransactionType.INCOME)
    ListSheet(
        title = stringResource(R.string.k3_common_type),
        options = types.map { OptionUi(typeName(it)) },
        selected = types.indexOf(state.type),
        onPick = { actions.change(PlannedChange.Type(types[it])) },
        onDismiss = { actions.show(null) }
    )
}

@Composable
private fun PlannedTagSheet(
    state: EditPlannedScreenState,
    onEvent: (EditPlannedScreenEvent) -> Unit,
    onDismiss: () -> Unit,
) {
    TagSheet(
        tags = state.tags,
        selected = state.selectedTags + state.madeTags,
        onSave = { selected, newName ->
            onDismiss()
            onEvent(EditPlannedScreenEvent.OnTags(selected, newName))
        },
        onCreate = { onEvent(EditPlannedScreenEvent.OnCreateTag(it)) },
        onRename = { id, name -> onEvent(EditPlannedScreenEvent.OnRenameTag(id, name)) },
        onDelete = { onEvent(EditPlannedScreenEvent.OnDeleteTag(it)) },
        onDismiss = onDismiss
    )
}

/** The payment of the next date, as in Beranda. Only for this one. */
@Composable
private fun BillSheets(state: EditPlannedScreenState, sheet: SubSheet, actions: SubActions) {
    val draft = state.draft ?: return
    val bill = draft.bill
    val now = kitNow()
    val back = { actions.show(SubSheet.Bill) }
    fun change(change: PayChange) {
        back()
        actions.onEvent(EditPlannedScreenEvent.OnBill(change, actions.onProblem))
    }
    when (sheet) {
        SubSheet.BillAmount -> AmountSheet(
            title = stringResource(R.string.k3_common_amount),
            entry = rememberKitEntry(bill.id, value = bill.amount, currency = bill.currency, replaces = true),
            onSave = { change(PayChange.Amount(it)) },
            onDismiss = back
        )

        SubSheet.BillDate -> DateTimeSheet(
            dateTime = draft.time ?: now,
            onSave = { change(PayChange.Time(it)) },
            onDismiss = back
        )

        SubSheet.BillAccount -> AccountSheet(
            accounts = state.accounts,
            choice = KitChoice.One(draft.accountId) { id ->
                if (id != null) change(PayChange.Account(id))
            },
            onDismiss = back
        )

        SubSheet.BillNote -> TextSheet(
            title = stringResource(R.string.k3_common_note),
            value = draft.note.orEmpty(),
            onSave = { change(PayChange.Note(it)) },
            onDismiss = back,
            isNote = true
        )

        else -> BillSheet(
            bill = bill,
            date = draft.time ?: now,
            note = draft.note,
            onAmount = { actions.show(SubSheet.BillAmount) },
            onDate = { actions.show(SubSheet.BillDate) },
            onAccount = { actions.show(SubSheet.BillAccount) },
            onNote = { actions.show(SubSheet.BillNote) },
            onPay = {
                actions.show(null)
                actions.onPay()
            },
            onSkip = {
                actions.show(null)
                actions.onSkip()
            },
            onDismiss = {
                actions.show(null)
                actions.onEvent(EditPlannedScreenEvent.OnCloseBill)
            },
            onOpen = null
        )
    }
}

@Composable
private fun PopupItem(state: EditPlannedScreenState) {
    KitTile(TileUi.Service(state.displayName(), state.categoryIcon()), size = PopupTile)
}

@Composable
private fun SkipPopup(state: EditPlannedScreenState, actions: SubActions) {
    val due = state.bill?.due ?: return
    val text = if (state.every == null) {
        stringResource(R.string.k3_common_skip_text_once)
    } else {
        stringResource(R.string.k3_sub_skip_text, kitBillDay(due, state.today, kitLocale()))
    }
    ConfirmPopup(
        title = stringResource(R.string.k3_common_skip_title, state.displayName()),
        confirm = stringResource(R.string.k3_common_skip),
        onConfirm = {
            actions.show(null)
            actions.onSkip()
        },
        onDismiss = { actions.show(null) },
        text = text,
        item = { PopupItem(state) }
    )
}

@Composable
private fun StopPopup(state: EditPlannedScreenState, actions: SubActions) {
    val name = state.displayName()
    val logo = kitLogoOf(name)
    val text = when {
        state.type == TransactionType.INCOME -> stringResource(R.string.k3_sub_stop_text_income)
        // A logo in its own colors is a service that goes on to charge
        state.every == null || logo == null || logo.tint == KitLogoTint.On ->
            stringResource(R.string.k3_sub_stop_text_bill)

        else -> stringResource(R.string.k3_sub_stop_text_service, name)
    }
    ConfirmPopup(
        title = stringResource(R.string.k3_sub_stop_title, name),
        confirm = stringResource(R.string.k3_sub_stop),
        onConfirm = {
            actions.show(null)
            actions.onStop()
        },
        onDismiss = { actions.show(null) },
        text = text,
        item = { PopupItem(state) }
    )
}
