package com.ivy.planned.edit

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.ui.R
import com.ivy.ui.kit.component.BigNumber
import com.ivy.ui.kit.component.BigPlace
import com.ivy.ui.kit.component.BigUnit
import com.ivy.ui.kit.component.DetailRow
import com.ivy.ui.kit.component.KitTile
import com.ivy.ui.kit.component.PlainTile
import com.ivy.ui.kit.component.Segmented
import com.ivy.ui.kit.component.bottom
import com.ivy.ui.kit.component.top
import com.ivy.ui.kit.frame.BarIcon
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.LocalAmountsHidden
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.input.KeypadPanel
import com.ivy.ui.kit.input.KeypadState
import com.ivy.ui.kit.input.MissingField
import com.ivy.ui.kit.input.NameRow
import com.ivy.ui.kit.input.QuickNames
import com.ivy.ui.kit.input.intervalName
import com.ivy.ui.kit.input.keyHeight
import com.ivy.ui.kit.input.toggleCalculator
import com.ivy.ui.kit.kitBillDay
import com.ivy.ui.kit.model.KitEntry
import com.ivy.ui.kit.model.KitKey
import com.ivy.ui.kit.model.TileUi
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.filterNotNull

/** Names of [MissingField]. */
internal const val MissingAmount = "amount"
internal const val MissingName = "name"
internal const val MissingAccount = "account"

private val CalculatorIcon = 23.dp
private val ScrollToLower = 14.dp
private val RowsTop = 10.dp
private val NamesTop = 4.dp
private val RowHeight = 54.dp
private const val SegmentCap = 4.2f
private const val KeyRows = 4
private val KeySpaces = 32.dp
private const val NameItem = 2
private const val AccountItem = 7
private val Types = listOf(TransactionType.EXPENSE, TransactionType.INCOME)

/** What the form of a new one keeps apart from what is saved. */
internal class NewPlannedForm(
    val keypad: KeypadState,
    val missing: MissingField,
    val scroll: LazyListState,
    val name: FocusRequester,
)

/** A row under the names. [sheet] null = a tap adds the first account. */
private data class FormRow(
    val label: String,
    val value: String?,
    val isStrong: Boolean,
    val isQuiet: Boolean,
    val sheet: SubSheet?,
)

/** "Langganan baru" (layar/langganan-baru.md). Nothing of it is saved before "Simpan". */
@Composable
internal fun NewPlannedPage(
    state: EditPlannedScreenState,
    entry: KitEntry,
    form: NewPlannedForm,
    onEvent: (EditPlannedScreenEvent) -> Unit,
    onSheet: (SubSheet) -> Unit,
    onAddAccount: () -> Unit,
    onBack: () -> Unit,
    onSave: () -> Unit,
) {
    val segments = Types.map { typeName(it) }.toImmutableList()
    val rows = formRows(state, form.missing)
    val keysHeight = keyHeight(isInSheet = false) * KeyRows + KeySpaces
    KitPage(
        bar = { FormBar(entry, form.keypad, onBack) },
        modifier = hardwareKeys(entry, form.keypad, onSave).then(lowerOnDrag(form.keypad)),
        scroll = form.scroll,
        bottom = {
            KeypadPanel(
                entry = entry,
                state = form.keypad,
                button = stringResource(R.string.k3_common_save),
                onSave = onSave
            )
        }
    ) {
        item(key = "type") {
            Segmented(
                items = segments,
                selected = Types.indexOf(state.type),
                onSelect = {
                    val change = PlannedChange.Type(Types[it])
                    onEvent(EditPlannedScreenEvent.OnChange(change) {})
                },
                cap = SegmentCap
            )
        }
        item(key = "number") { Amount(state, entry, form) }
        item(key = "name") { Name(state, form, onEvent) }
        item(key = "names") { Names(state.type, form.missing, onEvent) }
        item(key = "gap") { Spacer(Modifier.height(RowsTop)) }
        items(rows, key = { it.label }) { row ->
            DetailRow(
                label = row.label,
                value = row.value,
                isValueQuiet = row.isQuiet,
                isStrong = row.isStrong,
                isOneLine = true,
                minHeight = RowHeight,
                onClick = {
                    form.keypad.isUp = false
                    if (row.sheet == null) onAddAccount() else onSheet(row.sheet)
                }
            )
        }
        // The page does not jump when the keys go down: what they leave free can still be scrolled
        item(key = "end") { Spacer(Modifier.height(if (form.keypad.isUp) 0.dp else keysHeight)) }
    }
    FormEffects(state, entry, form, onEvent)
}

@Composable
private fun FormBar(entry: KitEntry, keypad: KeypadState, onBack: () -> Unit) {
    KitBar(title = stringResource(R.string.k3_common_new_subscription), onBack = onBack) {
        BarIcon(
            icon = R.drawable.kit_b_calc,
            description = stringResource(R.string.k3_input_calculator),
            onClick = {
                keypad.isUp = true
                entry.toggleCalculator()
            },
            size = CalculatorIcon,
            isOn = entry.isCalculating
        )
    }
}

@Composable
private fun Amount(state: EditPlannedScreenState, entry: KitEntry, form: NewPlannedForm) {
    // A number that came filled stays covered until the first key
    val isCovered = LocalAmountsHidden.current && !entry.isTouched && state.amount != 0.0
    val typed = entry.text.takeUnless { isCovered }
    val isMissing = form.missing.field == MissingAmount
    Box(
        Modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { form.keypad.isUp = true }
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
    ) {
        BigNumber(
            value = state.amount,
            label = stringResource(
                if (isMissing) R.string.k3_input_need_amount else R.string.k3_common_amount
            ),
            currency = entry.currency,
            unit = BigUnit.Symbol,
            place = BigPlace.Form,
            top = BigPlace.Form.top(),
            bottom = BigPlace.Form.bottom(),
            typed = typed,
            hasCursor = typed != null && form.keypad.isUp,
            isStrong = isMissing
        )
    }
}

@Composable
private fun Name(
    state: EditPlannedScreenState,
    form: NewPlannedForm,
    onEvent: (EditPlannedScreenEvent) -> Unit,
) {
    NameRow(
        value = state.title,
        onChange = {
            if (form.missing.field == MissingName) form.missing.clear()
            onEvent(EditPlannedScreenEvent.OnChange(PlannedChange.Title(it)) {})
        },
        placeholder = stringResource(R.string.k3_common_name),
        tile = {
            if (state.title.isBlank()) {
                PlainTile(R.drawable.kit_edit)
            } else {
                KitTile(TileUi.Service(state.title, state.categoryIcon()))
            }
        },
        modifier = Modifier.focusRequester(form.name).focusGroup(),
        isMissing = form.missing.field == MissingName,
        onFocus = { form.keypad.isUp = false }
    )
}

@Composable
private fun Names(
    type: TransactionType,
    missing: MissingField,
    onEvent: (EditPlannedScreenEvent) -> Unit,
) {
    val names = stringArrayResource(
        if (type == TransactionType.INCOME) {
            R.array.k3_input_quick_subscription_income
        } else {
            R.array.k3_input_quick_subscription_expense
        }
    ).toList()
    // Another type starts its names at the left again
    key(type) {
        QuickNames(
            names = names,
            onPick = {
                if (missing.field == MissingName) missing.clear()
                onEvent(EditPlannedScreenEvent.OnChange(PlannedChange.Title(it)) {})
            },
            modifier = Modifier.padding(top = NamesTop)
        )
    }
}

@Composable
private fun formRows(state: EditPlannedScreenState, missing: MissingField): ImmutableList<FormRow> {
    val hasNoAccount = !state.isLoading && state.accounts.isEmpty()
    val isAccountMissing = missing.field == MissingAccount
    val selected = state.tags.filter { it.id in state.selectedTags }.joinToString { it.name }
    val date = state.date?.let { kitBillDay(it, state.today, kitLocale()) }
    val account = when {
        isAccountMissing -> stringResource(R.string.k3_subnew_need_account)
        hasNoAccount -> stringResource(R.string.k3_common_new_account)
        else -> state.account?.name.orEmpty()
    }
    fun row(label: String, value: String?, sheet: SubSheet) =
        FormRow(label, value, isStrong = false, isQuiet = value == null, sheet = sheet)
    return listOf(
        row(stringResource(R.string.k3_common_schedule), intervalName(state.every), SubSheet.Schedule),
        row(dateTitle(state), date, SubSheet.Date),
        FormRow(
            label = stringResource(R.string.k3_common_account),
            value = account,
            isStrong = isAccountMissing,
            isQuiet = hasNoAccount,
            sheet = SubSheet.Account.takeUnless { hasNoAccount }
        ),
        row(stringResource(R.string.k3_common_category), state.category?.name, SubSheet.Category),
        row(stringResource(R.string.k3_common_note), state.note, SubSheet.Note),
        row(stringResource(R.string.k3_common_tag), selected.ifEmpty { null }, SubSheet.Tags)
    ).toImmutableList()
}

/** "Mulai", of what comes once "Tanggal". */
@Composable
internal fun dateTitle(state: EditPlannedScreenState): String = stringResource(
    if (state.every == null) R.string.k3_common_date else R.string.k3_subnew_start
)

/** The typed number goes to what is saved, and what is filled clears its "missing". */
@Composable
private fun FormEffects(
    state: EditPlannedScreenState,
    entry: KitEntry,
    form: NewPlannedForm,
    onEvent: (EditPlannedScreenEvent) -> Unit,
) {
    val send by rememberUpdatedState(onEvent)
    LaunchedEffect(entry) {
        // A calculation without a result keeps the number that was there
        snapshotFlow { entry.value.takeIf { entry.isTouched && !entry.isCalculating } }
            .filterNotNull()
            .collect {
                send(EditPlannedScreenEvent.OnChange(PlannedChange.Amount(it)) {})
            }
    }
    // An account with fewer decimals drops the others
    LaunchedEffect(state.currency) {
        val value = entry.value
        if (state.currency.isNotEmpty() && value != null && cut(value, state.currency) != value) {
            entry.set(cut(value, state.currency))
            send(EditPlannedScreenEvent.OnChange(PlannedChange.Amount(cut(value, state.currency))) {})
        }
    }
    LaunchedEffect(state.amount, state.account) {
        val isFilled = when (form.missing.field) {
            MissingAmount -> state.amount != 0.0
            MissingAccount -> state.account != null
            else -> false
        }
        if (isFilled) form.missing.clear()
    }
}

/** Scrolling the content on by more than 14 lowers the keypad. */
@Composable
private fun lowerOnDrag(keypad: KeypadState): Modifier {
    val line = with(LocalDensity.current) { ScrollToLower.toPx() }
    val connection = remember(keypad, line) {
        object : NestedScrollConnection {
            private var dragged = 0f

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) {
                    dragged = (dragged - available.y).coerceAtLeast(0f)
                    if (dragged > line) keypad.isUp = false
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                dragged = 0f
                return Velocity.Zero
            }
        }
    }
    return Modifier.nestedScroll(connection)
}

/** A keyboard on the phone types the number too, while the keys are up: digits, comma, Backspace, Enter. */
@Composable
private fun hardwareKeys(entry: KitEntry, keypad: KeypadState, onSave: () -> Unit): Modifier {
    val focus = remember { FocusRequester() }
    LaunchedEffect(focus) { focus.requestFocus() }
    return Modifier
        .focusRequester(focus)
        .onKeyEvent { event ->
            val isDown = event.type == KeyEventType.KeyDown
            val char = event.utf16CodePoint.toChar()
            val press: KitKey? = when {
                event.key == Key.Backspace -> KitKey.Backspace
                char.isDigit() -> KitKey.Digits(char.toString())
                char == ',' || char == '.' -> KitKey.Decimal
                else -> null
            }
            val isEnter = event.key == Key.Enter || event.key == Key.NumPadEnter
            val isKey = keypad.isUp && (press != null || isEnter)
            if (isKey && isDown) {
                if (press != null) entry.press(press)
                if (isEnter) onSave()
            }
            isKey
        }
        .focusable()
}

/** Where Simpan scrolls to for what is missing. */
internal suspend fun NewPlannedForm.show(field: String) {
    val index = when (field) {
        MissingAmount -> 0
        MissingName -> NameItem
        else -> AccountItem
    }
    // In the middle of the page, the amount at the top
    val middle = if (index == 0) 0 else scroll.layoutInfo.viewportSize.height / 2
    scroll.animateScrollToItem(index, -middle)
}
