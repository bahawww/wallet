package com.ivy.loans.edit

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.ivy.data.model.LoanType
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.ui.kit.rememberKitEntry
import com.ivy.loans.toKit
import com.ivy.loans.loanTile
import com.ivy.ui.R
import com.ivy.ui.kit.component.BigPlace
import com.ivy.ui.kit.component.DetailRow
import com.ivy.ui.kit.component.KitTile
import com.ivy.ui.kit.component.PlainTile
import com.ivy.ui.kit.component.Segmented
import com.ivy.ui.kit.component.SwitchRow
import com.ivy.ui.kit.component.rememberDraftGuard
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.frame.kitTime
import com.ivy.ui.kit.frame.rememberKitScroll
import com.ivy.ui.kit.input.AccountSheet
import com.ivy.ui.kit.input.DateSheet
import com.ivy.ui.kit.input.DateTimeSheet
import com.ivy.ui.kit.input.KeypadState
import com.ivy.ui.kit.input.ListSheet
import com.ivy.ui.kit.input.MissingField
import com.ivy.ui.kit.input.NameRow
import com.ivy.ui.kit.input.TextSheet
import com.ivy.ui.kit.input.rememberKeypadState
import com.ivy.ui.kit.input.rememberMissingField
import com.ivy.ui.kit.kitBillDay
import com.ivy.ui.kit.kitDay
import com.ivy.ui.kit.input.KitChoice
import com.ivy.ui.kit.model.KitEntry
import com.ivy.ui.kit.model.OptionUi
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import java.io.Serializable
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

/** [currency] = that of the app. [defaultAccountId] = the last used account, else the first. */
@Immutable
@Suppress("DataClassTypedIDs") // the ids of the pages
data class NewLoanState(
    val isLoading: Boolean,
    val accounts: ImmutableList<Account>,
    val defaultAccountId: UUID?,
    val currency: String,
)

/** The fields of "Utang baru" except the number. Null = as it came. */
@Suppress("DataClassTypedIDs") // the ids of the pages
data class NewLoanDraft(
    val type: LoanType,
    val name: String,
    val installments: Int,
    val due: LocalDate?,
    val accountId: UUID?,
    val affectsBalance: Boolean,
    val dateTime: LocalDateTime?,
    val note: String?,
) : Serializable {
    companion object {
        private const val serialVersionUID = 1L
    }
}

internal fun emptyLoanDraft(type: LoanType): NewLoanDraft = NewLoanDraft(
    type = type,
    name = "",
    installments = 1,
    due = null,
    accountId = null,
    affectsBalance = true,
    dateTime = null,
    note = null,
)

/** What "Simpan" hands over: the draft with all defaults filled in. */
@Immutable
data class NewLoanSave(
    val draft: NewLoanDraft,
    val amount: Double,
    val account: Account,
    val due: LocalDate,
    val dateTime: LocalDateTime,
)

internal enum class NewLoanSheet { Installments, Due, Account, Date, Note }

private const val MaxName = 24
private const val MaxInstallments = 6
private const val MaxYears = 2L
private const val NameItem = 2

/** "Utang baru" (layar/utang-baru.md). Nothing is saved before "Simpan". */
@Composable
@Suppress("CyclomaticComplexMethod", "LongMethod") // one form with its sheets
internal fun NewLoanPage(
    state: NewLoanState,
    type: LoanType,
    onSave: (NewLoanSave) -> Unit,
    onBack: () -> Unit,
    /** The form of a new account, or of the account with this id. */
    onEditAccount: (UUID?) -> Unit,
    /** The account that the form of an account made. */
    pickedAccount: UUID? = null,
    /** For a snapshot. */
    initialSheet: NewLoanSheet? = null,
    isKeypadUp: Boolean = true,
    initial: NewLoanDraft = emptyLoanDraft(type),
    initialAmount: Double = 0.0,
) {
    var draft by rememberSaveable { mutableStateOf(initial) }
    var sheet by rememberSaveable { mutableStateOf(initialSheet) }
    LaunchedEffect(pickedAccount) {
        if (pickedAccount != null) draft = draft.copy(accountId = pickedAccount)
    }
    val account = state.accounts.firstOrNull { it.id == (draft.accountId ?: state.defaultAccountId) }
    val currency = account?.currency ?: state.currency
    val now = kitNow()
    val due = draft.due ?: now.toLocalDate().plusMonths(1)
    val dateTime = draft.dateTime ?: now
    val entry = rememberKitEntry(value = initialAmount, currency = currency)
    val form = Form(
        keypad = rememberKeypadState(isKeypadUp),
        missing = rememberMissingField(null),
        scroll = rememberKitScroll(),
        name = remember { FocusRequester() },
    )
    val guard = rememberDraftGuard(
        isChanged = draft != emptyLoanDraft(type) || (entry.value ?: 0.0) != initialAmount,
        onLeave = onBack,
        title = stringResource(R.string.k3_loan_draft_new),
    )
    val scope = rememberCoroutineScope()

    fun ask(field: String) {
        form.missing.ask(field)
        form.keypad.isUp = field == MissingAmount
        if (field == MissingName) form.name.requestFocus()
        val item = if (field == MissingName) NameItem else 0
        scope.launch {
            val middle = if (item == 0) 0 else form.scroll.layoutInfo.viewportSize.height / 2
            form.scroll.animateScrollToItem(item, -middle)
        }
    }

    fun save() {
        // "Pakai" of the calculator comes first
        if (state.isLoading || entry.isCalculating) return
        val amount = entry.value ?: 0.0
        when {
            amount <= 0.0 -> ask(MissingAmount)
            draft.name.isBlank() -> ask(MissingName)
            account == null -> onEditAccount(null)
            else -> onSave(NewLoanSave(draft, amount, account, due, dateTime))
        }
    }

    LaunchedEffect(entry.value) {
        if (form.missing.field == MissingAmount && (entry.value ?: 0.0) != 0.0) form.missing.clear()
    }

    NewLoanForm(
        draft = draft,
        rows = rows(draft, due, dateTime, state, account),
        entry = entry,
        form = form,
        onChange = { draft = it },
        onSheet = {
            form.keypad.isUp = false
            if (it == NewLoanSheet.Account && state.accounts.isEmpty()) onEditAccount(null) else sheet = it
        },
        onBack = guard::leave,
        onSave = ::save,
    )
    NewLoanSheets(
        sheet = sheet,
        draft = draft,
        due = due,
        dateTime = dateTime,
        accounts = state.accounts,
        accountId = account?.id,
        currency = state.currency,
        onChange = { draft = it },
        onDismiss = { sheet = null },
        onEditAccount = {
            sheet = null
            onEditAccount(it)
        },
    )
}

private class Form(
    val keypad: KeypadState,
    val missing: MissingField,
    val scroll: LazyListState,
    val name: FocusRequester,
)

private data class Row(val label: String, val value: String?, val sheet: NewLoanSheet)

@Composable
private fun rows(
    draft: NewLoanDraft,
    due: LocalDate,
    dateTime: LocalDateTime,
    state: NewLoanState,
    account: Account?,
): ImmutableList<Row> {
    val locale = kitLocale()
    val today = kitNow().toLocalDate()
    val noAccount = !state.isLoading && state.accounts.isEmpty()
    val day = kitDay(
        date = dateTime.toLocalDate(),
        now = today,
        locale = locale,
        today = stringResource(R.string.k3_common_today),
        yesterday = stringResource(R.string.k3_common_yesterday),
    )
    return persistentListOf(
        Row(
            stringResource(R.string.k3_loan_installments),
            installmentsName(draft.installments),
            NewLoanSheet.Installments,
        ),
        Row(stringResource(R.string.k3_loan_due), kitBillDay(due, today, locale), NewLoanSheet.Due),
        Row(
            stringResource(R.string.k3_common_account),
            if (noAccount) stringResource(R.string.k3_common_new_account) else account?.name.orEmpty(),
            NewLoanSheet.Account,
        ),
        Row(
            stringResource(R.string.k3_loan_date),
            stringResource(R.string.k3_common_pair, day, kitTime(dateTime.toLocalTime())),
            NewLoanSheet.Date,
        ),
        Row(stringResource(R.string.k3_common_note), draft.note, NewLoanSheet.Note),
    )
}

@Composable
private fun installmentsName(count: Int): String =
    if (count == 1) {
        stringResource(R.string.k3_common_once)
    } else {
        pluralStringResource(R.plurals.k3_loan_times, count, count)
    }

@Composable
private fun NewLoanForm(
    draft: NewLoanDraft,
    rows: ImmutableList<Row>,
    entry: KitEntry,
    form: Form,
    onChange: (NewLoanDraft) -> Unit,
    onSheet: (NewLoanSheet) -> Unit,
    onBack: () -> Unit,
    onSave: () -> Unit,
) {
    val types = persistentListOf(LoanType.LEND, LoanType.BORROW)
    LoanFormPage(
        title = stringResource(R.string.k3_common_new_debt),
        entry = entry,
        keypad = form.keypad,
        scroll = form.scroll,
        onBack = onBack,
        onSave = onSave,
        onDelete = null,
    ) {
        item(key = "type") {
            Segmented(
                items = persistentListOf(
                    stringResource(R.string.k3_loan_lent),
                    stringResource(R.string.k3_loan_borrowed),
                ),
                selected = types.indexOf(draft.type),
                onSelect = { onChange(draft.copy(type = types[it])) },
                description = stringResource(R.string.k3_loan_type_a11y),
            )
        }
        item(key = "number") {
            val isMissing = form.missing.field == MissingAmount
            FormAmount(
                entry = entry,
                keypad = form.keypad,
                label = stringResource(
                    if (isMissing) R.string.k3_input_need_amount else R.string.k3_common_amount
                ),
                place = BigPlace.Form,
                isStrong = isMissing,
                isFilled = false,
            )
        }
        item(key = "name") { Name(draft, form, onChange) }
        rows.take(Above).forEach { row -> item(key = row.label) { FormRow(row, onSheet) } }
        item(key = "balance") {
            SwitchRow(
                title = stringResource(R.string.k3_loan_affects_balance),
                checked = draft.affectsBalance,
                onChange = { onChange(draft.copy(affectsBalance = it)) },
                minHeight = FormRowHeight,
                isQuiet = true,
            )
        }
        rows.drop(Above).forEach { row -> item(key = row.label) { FormRow(row, onSheet) } }
    }
}

/** The rows above the switch. */
private const val Above = 3

@Composable
private fun FormRow(row: Row, onSheet: (NewLoanSheet) -> Unit) {
    DetailRow(
        label = row.label,
        value = row.value,
        isOneLine = true,
        minHeight = FormRowHeight,
        onClick = { onSheet(row.sheet) },
    )
}

@Composable
private fun Name(draft: NewLoanDraft, form: Form, onChange: (NewLoanDraft) -> Unit) {
    val isMissing = form.missing.field == MissingName
    NameRow(
        value = draft.name,
        onChange = {
            if (isMissing) form.missing.clear()
            onChange(draft.copy(name = it))
        },
        placeholder = stringResource(
            if (isMissing) R.string.k3_input_need_name else R.string.k3_loan_person
        ),
        tile = {
            if (draft.name.isBlank()) {
                PlainTile(R.drawable.kit_user)
            } else {
                KitTile(loanTile(draft.name))
            }
        },
        modifier = Modifier.focusRequester(form.name).focusGroup(),
        max = MaxName,
        isMissing = isMissing,
        onFocus = { form.keypad.isUp = false },
    )
}

@Composable
private fun NewLoanSheets(
    sheet: NewLoanSheet?,
    draft: NewLoanDraft,
    due: LocalDate,
    dateTime: LocalDateTime,
    accounts: ImmutableList<Account>,
    accountId: UUID?,
    currency: String,
    onChange: (NewLoanDraft) -> Unit,
    onDismiss: () -> Unit,
    onEditAccount: (UUID?) -> Unit,
) {
    when (sheet) {
        NewLoanSheet.Installments -> ListSheet(
            title = stringResource(R.string.k3_loan_installments),
            options = (1..MaxInstallments).map { OptionUi(installmentsName(it)) },
            selected = draft.installments - 1,
            onPick = { onChange(draft.copy(installments = it + 1)) },
            onDismiss = onDismiss,
        )

        NewLoanSheet.Due -> DateSheet(
            title = stringResource(R.string.k3_loan_due),
            date = due,
            onSave = { onChange(draft.copy(due = it)) },
            onDismiss = onDismiss,
            min = kitNow().toLocalDate().withDayOfMonth(1),
            max = kitNow().toLocalDate().plusYears(MaxYears),
        )

        NewLoanSheet.Account -> AccountSheet(
            accounts = accounts.map { it.toKit(currency) },
            choice = KitChoice.One(accountId) { id ->
                if (id != null) onChange(draft.copy(accountId = id))
            },
            onDismiss = onDismiss,
            onNew = { onEditAccount(null) },
            onEdit = { onEditAccount(it) },
        )

        NewLoanSheet.Date -> DateTimeSheet(
            dateTime = dateTime,
            onSave = { onChange(draft.copy(dateTime = it)) },
            onDismiss = onDismiss,
            title = stringResource(R.string.k3_loan_date),
            max = kitNow(),
        )

        NewLoanSheet.Note -> TextSheet(
            title = stringResource(R.string.k3_common_note),
            value = draft.note.orEmpty(),
            onSave = { onChange(draft.copy(note = it.ifBlank { null })) },
            onDismiss = onDismiss,
            placeholder = stringResource(R.string.k3_input_note_hint),
            isOptional = true,
            isNote = true,
        )

        null -> Unit
    }
}
