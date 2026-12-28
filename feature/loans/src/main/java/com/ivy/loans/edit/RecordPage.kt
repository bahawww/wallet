package com.ivy.loans.edit

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.ivy.data.model.LoanType
import com.ivy.design.api.LocalTimeConverter
import com.ivy.legacy.datamodel.LoanRecord
import com.ivy.wallet.domain.deprecated.logic.model.CreateLoanRecordData
import com.ivy.legacy.ui.kit.rememberKitEntry
import com.ivy.loans.toKit
import com.ivy.loans.LoanMovePopup
import com.ivy.loans.LoanRecordDeletePopup
import com.ivy.ui.R
import com.ivy.ui.kit.component.BigPlace
import com.ivy.ui.kit.component.DetailRow
import com.ivy.ui.kit.component.Segmented
import com.ivy.ui.kit.component.SwitchRow
import com.ivy.ui.kit.component.rememberDraftGuard
import com.ivy.ui.kit.frame.LocalKitOverlay
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.WaitSheet
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.frame.kitTime
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.frame.rememberKitScroll
import com.ivy.ui.kit.input.AccountSheet
import com.ivy.ui.kit.input.AmountSheet
import com.ivy.ui.kit.input.DateTimeSheet
import com.ivy.ui.kit.input.KeypadState
import com.ivy.ui.kit.input.ListSheet
import com.ivy.ui.kit.input.MissingField
import com.ivy.ui.kit.input.TextSheet
import com.ivy.ui.kit.input.rememberKeypadState
import com.ivy.ui.kit.input.rememberMissingField
import com.ivy.ui.kit.kitDay
import com.ivy.ui.kit.kitNumber
import com.ivy.ui.kit.input.KitChoice
import com.ivy.ui.kit.model.KitEntry
import com.ivy.ui.kit.model.OptionUi
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDateTime
import java.util.UUID

/** What the form writes. */
sealed interface RecordSave {
    data class New(val data: CreateLoanRecordData) : RecordSave
    data class Record(val record: LoanRecord, val hasTransaction: Boolean) : RecordSave

    @Suppress("DataClassTypedIDs") // the ids of the pages
    data class Initial(val state: RecordState, val accountId: UUID?, val edit: InitialEdit) : RecordSave
}

/** "Edit pinjaman": [amount] is in the old currency when the account moves the loan. */
data class InitialEdit(
    val amount: Double,
    val note: String?,
    val dateTime: LocalDateTime?,
    val hasTransaction: Boolean,
    val isMoved: Boolean,
)

internal enum class RecordSheet { Account, Rate, RateAmount, Date, Note, Delete }

private const val RateDecimals = 4
private const val SmallRateDecimals = 8

/** "Catat", "Edit catatan" and "Edit pinjaman" (layar/utang-baru.md). Nothing is saved before "Simpan". */
@Composable
@Suppress("CyclomaticComplexMethod", "LongMethod") // one form with its sheets
internal fun RecordPage(
    state: RecordState,
    onSave: (RecordSave, onFailed: () -> Unit) -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit,
    /** The form of a new account, or of the account with this id. */
    onEditAccount: (UUID?) -> Unit,
    pickedAccount: UUID? = null,
    /** For a snapshot. */
    initialSheet: RecordSheet? = null,
    initialMoveTo: UUID? = null,
    initial: RecordDraft = UntouchedRecord,
    typed: Double? = null,
) {
    var draft by rememberSaveable { mutableStateOf(initial) }
    var sheet by rememberSaveable { mutableStateOf(initialSheet) }
    var moveTo by rememberSaveable { mutableStateOf(initialMoveTo) }
    var isWaiting by rememberSaveable { mutableStateOf(false) }
    val calc = remember(state, draft) { RecordCalc(state, draft) }
    val entry = rememberKitEntry(
        draft.epoch,
        value = typed ?: calc.suggestion,
        currency = calc.currency,
        replaces = true,
    )
    val form = RecordFormState(
        keypad = rememberKeypadState(true),
        missing = rememberMissingField(null),
        scroll = rememberKitScroll(),
    )
    val guard = rememberDraftGuard(
        isChanged = draft != initial || entry.isTouched,
        onLeave = onBack,
        title = stringResource(
            if (state.edited != null || state.isInitial) {
                R.string.k3_common_draft_title_edit
            } else {
                R.string.k3_loan_draft_record
            }
        ),
    )
    val scope = rememberCoroutineScope()
    val converter = LocalTimeConverter.current
    val now = kitNow()
    val savedTime = when {
        state.edited != null -> with(converter) { state.edited.dateTime.toLocalDateTime() }
        state.isInitial -> state.loan.dateTime
        else -> now
    }
    val dateTime = draft.dateTime ?: savedTime
    val instant = with(converter) { (dateTime ?: now).toUTC() }

    fun applyMove(accountId: UUID) {
        val value = entry.value ?: 0.0
        val move = calc.moveTo(accountId, value)
        val isTyped = entry.isTouched || draft.amount != null
        val keepsNumber = move == null || state.edited == null && !state.isInitial && !isTyped
        draft = draft.copy(
            accountId = accountId,
            rate = null,
            amount = if (keepsNumber) draft.amount else move?.amount,
            epoch = if (keepsNumber) draft.epoch else draft.epoch + 1,
        )
        moveTo = null
    }

    val overlay = LocalKitOverlay.current
    val missingRate = stringResource(R.string.k3_loan_no_rate, "%s")

    fun pick(accountId: UUID) {
        val missing = calc.missingRate(accountId)
        val value = entry.value ?: 0.0
        when {
            state.isInitial && missing != null ->
                overlay.show(KitToast(missingRate.replace("%s", missing), isError = true))

            (state.isInitial || state.edited != null) && calc.moveTo(accountId, value) != null -> moveTo = accountId
            else -> applyMove(accountId)
        }
    }

    fun save() {
        // "Pakai" of the calculator comes first
        if (entry.isCalculating) return
        val amount = entry.value ?: 0.0
        when {
            amount <= 0.0 -> {
                form.missing.ask(MissingAmount)
                form.keypad.isUp = true
                scope.launch { form.scroll.animateScrollToItem(0) }
            }

            calc.account == null && state.accounts.isEmpty() -> onEditAccount(null)
            !calc.hasRate -> {
                form.keypad.isUp = false
                sheet = RecordSheet.RateAmount
            }

            else -> {
                isWaiting = calc.isMoved
                onSave(recordSave(state, calc, draft, amount, dateTime, instant)) { isWaiting = false }
            }
        }
    }

    LaunchedEffect(pickedAccount) {
        if (pickedAccount != null && pickedAccount != draft.accountId) pick(pickedAccount)
    }
    LaunchedEffect(entry.value) {
        if (form.missing.field == MissingAmount && (entry.value ?: 0.0) != 0.0) form.missing.clear()
    }

    RecordForm(
        state = state,
        calc = calc,
        draft = draft,
        entry = entry,
        form = form,
        dateTime = dateTime,
        rest = calc.rest(entry.value, instant),
        onChange = { draft = it },
        onSheet = {
            form.keypad.isUp = false
            when {
                it == RecordSheet.Account && state.accounts.isEmpty() -> onEditAccount(null)
                it == RecordSheet.Rate && calc.rateToday == null -> sheet = RecordSheet.RateAmount
                else -> sheet = it
            }
        },
        onBack = guard::leave,
        onSave = ::save,
    )
    RecordSheets(
        sheet = sheet,
        state = state,
        calc = calc,
        draft = draft,
        dateTime = dateTime ?: now,
        onChange = { draft = it },
        onSheet = { sheet = it },
        onPickAccount = ::pick,
        onDelete = onDelete,
        onEditAccount = {
            sheet = null
            onEditAccount(it)
        },
    )
    val target = moveTo
    if (target != null) {
        Move(state, calc, entry.value ?: 0.0, target, onMove = { applyMove(target) }) { moveTo = null }
    }
    if (isWaiting) WaitSheet(stringResource(R.string.k3_loan_wait))
}

private fun recordSave(
    state: RecordState,
    calc: RecordCalc,
    draft: RecordDraft,
    amount: Double,
    dateTime: LocalDateTime?,
    instant: Instant,
): RecordSave {
    val edited = state.edited
    val affects = draft.affectsBalance ?: (!state.isInitial && edited == null || state.hasTransaction)
    val note = if (draft.note != null) {
        draft.note.ifBlank { null }
    } else if (state.isInitial) {
        state.loan.note
    } else {
        edited?.note
    }
    return when {
        state.isInitial -> RecordSave.Initial(
            state,
            calc.accountId,
            InitialEdit(calc.loanAmountToSave(amount), note, dateTime, affects, calc.isMoved),
        )

        edited != null -> RecordSave.Record(
            edited.copy(
                amount = amount,
                note = note,
                dateTime = if (draft.dateTime != null) instant else edited.dateTime,
                interest = calc.isInterest,
                accountId = calc.accountId,
                convertedAmount = calc.convertedToSave(amount),
                loanRecordType = calc.recordType,
            ),
            affects,
        )

        else -> RecordSave.New(
            CreateLoanRecordData(
                note = note,
                amount = amount,
                dateTime = instant,
                interest = calc.isInterest,
                account = calc.account,
                createLoanRecordTransaction = affects,
                convertedAmount = calc.convertedToSave(amount),
                loanRecordType = calc.recordType,
            )
        )
    }
}

internal class RecordFormState(
    val keypad: KeypadState,
    val missing: MissingField,
    val scroll: LazyListState,
)

@Composable
private fun RecordForm(
    state: RecordState,
    calc: RecordCalc,
    draft: RecordDraft,
    entry: KitEntry,
    form: RecordFormState,
    dateTime: LocalDateTime?,
    rest: BigDecimal,
    onChange: (RecordDraft) -> Unit,
    onSheet: (RecordSheet) -> Unit,
    onBack: () -> Unit,
    onSave: () -> Unit,
) {
    val title = when {
        state.isInitial -> stringResource(R.string.k3_loan_first_edit)
        state.edited != null -> stringResource(R.string.k3_loan_record_edit)
        else -> state.loan.name
    }
    val delete = { onSheet(RecordSheet.Delete) }
    LoanFormPage(
        title = title,
        entry = entry,
        keypad = form.keypad,
        scroll = form.scroll,
        onBack = onBack,
        onSave = onSave,
        onDelete = delete.takeIf { state.edited != null },
    ) {
        if (calc.hasSegment) {
            item(key = "type") {
                Segmented(
                    items = persistentListOf(
                        stringResource(R.string.k3_loan_record_pay),
                        stringResource(R.string.k3_loan_record_more),
                    ),
                    selected = if (calc.isMore) 1 else 0,
                    onSelect = { onChange(draft.copy(isMore = it == 1)) },
                    description = stringResource(R.string.k3_loan_record_type_a11y),
                )
            }
        }
        item(key = "number") {
            val isMissing = form.missing.field == MissingAmount
            FormAmount(
                entry = entry,
                keypad = form.keypad,
                label = if (isMissing) stringResource(R.string.k3_input_need_amount) else restLabel(state, calc, rest),
                place = if (calc.hasSegment) BigPlace.Form else BigPlace.FormTop,
                isStrong = isMissing,
                isFilled = calc.suggestion != 0.0,
            )
        }
        item(key = "account") {
            Row(stringResource(R.string.k3_common_account), accountName(state, calc)) {
                onSheet(RecordSheet.Account)
            }
        }
        if (calc.showsRate) {
            item(key = "rate") {
                Row(stringResource(R.string.k3_common_rate), calc.rate?.let { rateLine(calc, it) }) {
                    onSheet(RecordSheet.Rate)
                }
            }
        }
        item(key = "date") {
            Row(stringResource(R.string.k3_common_date), dateTime?.let { dayAndTime(it) }) {
                onSheet(RecordSheet.Date)
            }
        }
        item(key = "note") {
            val saved = if (state.isInitial) state.loan.note else state.edited?.note
            Row(stringResource(R.string.k3_common_note), (draft.note ?: saved)?.ifBlank { null }) {
                onSheet(RecordSheet.Note)
            }
        }
        item(key = "balance") {
            SwitchRow(
                title = stringResource(R.string.k3_loan_affects_balance),
                checked = draft.affectsBalance ?: (state.edited == null && !state.isInitial || state.hasTransaction),
                onChange = { onChange(draft.copy(affectsBalance = it)) },
                minHeight = FormRowHeight,
                isQuiet = true,
            )
        }
        if (calc.hasSegment) {
            item(key = "interest") {
                // In "Pinjam lagi" its place stays, unseen and off
                SwitchRow(
                    title = stringResource(R.string.k3_loan_is_interest),
                    checked = calc.isInterest,
                    onChange = { onChange(draft.copy(isInterest = it)) },
                    modifier = if (calc.isMore) Modifier.alpha(0f).clearAndSetSemantics {} else Modifier,
                    minHeight = FormRowHeight,
                    isQuiet = true,
                    enabled = !calc.isMore,
                )
            }
        }
    }
}

@Composable
private fun Row(label: String, value: String?, onClick: () -> Unit) {
    DetailRow(
        label = label,
        value = value,
        isOneLine = true,
        minHeight = FormRowHeight,
        onClick = onClick,
    )
}

/** "Tambah" for a saved one without account. */
private fun accountName(state: RecordState, calc: RecordCalc): String? =
    calc.account?.name.takeIf { state.accounts.isNotEmpty() }

@Composable
private fun restLabel(state: RecordState, calc: RecordCalc, rest: BigDecimal): String {
    val left = money(rest.abs().toDouble(), calc.restCurrency)
    return when {
        rest.signum() == 0 -> stringResource(R.string.k3_loan_paid_off)
        rest.signum() < 0 -> stringResource(R.string.k3_loan_after_more, left)
        else -> stringResource(
            R.string.k3_common_joined,
            stringResource(
                if (state.loan.type == LoanType.LEND) {
                    R.string.k3_loan_left_lent
                } else {
                    R.string.k3_loan_left_borrowed
                }
            ),
            left,
        )
    }
}

/** "16.700", or "EUR 0,92" when neither side has the currency of the app. */
@Composable
private fun rateNumber(rate: BigDecimal): String = kitNumber(
    value = rate.toDouble(),
    locale = kitLocale(),
    maxDecimals = if (rate < BigDecimal.ONE) SmallRateDecimals else RateDecimals,
)

@Composable
private fun rateLine(calc: RecordCalc, rate: BigDecimal): String =
    stringResource(R.string.k3_common_rate_line, calc.ratedCurrency, rateNumber(rate))

/** "Hari ini, 17.20". */
@Composable
private fun dayAndTime(at: LocalDateTime): String {
    val day = kitDay(
        date = at.toLocalDate(),
        now = kitNow().toLocalDate(),
        locale = kitLocale(),
        today = stringResource(R.string.k3_common_today),
        yesterday = stringResource(R.string.k3_common_yesterday),
    )
    return stringResource(R.string.k3_common_pair, day, kitTime(at.toLocalTime()))
}

@Composable
private fun RecordSheets(
    sheet: RecordSheet?,
    state: RecordState,
    calc: RecordCalc,
    draft: RecordDraft,
    dateTime: LocalDateTime,
    onChange: (RecordDraft) -> Unit,
    onSheet: (RecordSheet?) -> Unit,
    onPickAccount: (UUID) -> Unit,
    onDelete: () -> Unit,
    onEditAccount: (UUID?) -> Unit,
) {
    val close = { onSheet(null) }
    val rateTitle = stringResource(R.string.k3_loan_rate_title, calc.ratedCurrency)
    when (sheet) {
        RecordSheet.Account -> AccountSheet(
            accounts = state.accounts.map { it.toKit(state.rates.base) },
            choice = KitChoice.One(calc.accountId) { id -> if (id != null) onPickAccount(id) },
            onDismiss = close,
            onNew = { onEditAccount(null) },
            onEdit = { onEditAccount(it) },
        )

        RecordSheet.Rate -> {
            val today = calc.rateToday
            ListSheet(
                title = rateTitle,
                options = persistentListOf(
                    OptionUi(
                        title = stringResource(R.string.k3_common_today),
                        value = today?.let { rateNumber(it) },
                    ),
                    OptionUi(title = stringResource(R.string.k3_loan_rate_type)),
                ),
                selected = if (today != null && calc.rate?.compareTo(today) == 0) 0 else 1,
                onPick = {
                    if (it == 0) onChange(draft.copy(rate = today)) else onSheet(RecordSheet.RateAmount)
                },
                onDismiss = {
                    // "Ketik sendiri" closes this one and opens the number
                    if (sheet == RecordSheet.Rate) close()
                },
            )
        }

        RecordSheet.RateAmount -> AmountSheet(
            title = rateTitle,
            entry = rememberKitEntry(
                calc.ratedCurrency,
                value = calc.rate?.toDouble() ?: 0.0,
                currency = state.rates.base,
                decimals = RateDecimals,
                replaces = true,
            ),
            onSave = {
                onChange(draft.copy(rate = it.toBigDecimal()))
                close()
            },
            onDismiss = close,
        )

        RecordSheet.Date -> DateTimeSheet(
            dateTime = dateTime,
            onSave = { onChange(draft.copy(dateTime = it)) },
            onDismiss = close,
            max = kitNow(),
        )

        RecordSheet.Note -> TextSheet(
            title = stringResource(R.string.k3_common_note),
            value = draft.note ?: (if (state.isInitial) state.loan.note else state.edited?.note).orEmpty(),
            onSave = { onChange(draft.copy(note = it)) },
            onDismiss = close,
            placeholder = stringResource(R.string.k3_input_note_hint),
            isOptional = true,
            isNote = true,
        )

        RecordSheet.Delete -> {
            val record = state.edited ?: return
            val account = state.accounts.firstOrNull { it.id == record.accountId }
            LoanRecordDeletePopup(
                kind = calc.kind,
                amount = money(record.amount, account?.currency ?: calc.loanCurrency),
                name = state.loan.name,
                account = account?.name?.takeIf { state.hasTransaction },
                onConfirm = {
                    close()
                    onDelete()
                },
                onDismiss = close,
            )
        }

        null -> Unit
    }
}

@Composable
private fun Move(
    state: RecordState,
    calc: RecordCalc,
    typed: Double,
    target: UUID,
    onMove: () -> Unit,
    onDismiss: () -> Unit,
) {
    val account = state.accounts.firstOrNull { it.id == target } ?: return
    val move = calc.moveTo(target, typed) ?: return
    val text = if (state.isInitial) R.string.k3_loan_move_text else R.string.k3_loan_move_record_text
    LoanMovePopup(
        account = account.name,
        text = stringResource(
            text,
            money(move.from.toDouble(), if (state.isInitial) calc.restCurrency else calc.currency),
            money(move.to.toDouble(), account.currency ?: calc.loanCurrency),
        ),
        name = state.loan.name,
        onMove = onMove,
        onDismiss = onDismiss,
    )
}
