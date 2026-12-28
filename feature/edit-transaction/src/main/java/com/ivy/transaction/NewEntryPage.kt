package com.ivy.transaction

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.navigation.EditPlannedScreen
import com.ivy.ui.R
import com.ivy.ui.kit.frame.LocalKitPane
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.component.BigNumber
import com.ivy.ui.kit.component.BigPlace
import com.ivy.ui.kit.component.BigUnit
import com.ivy.ui.kit.component.DetailRow
import com.ivy.ui.kit.component.Segmented
import com.ivy.ui.kit.component.bottom
import com.ivy.ui.kit.component.top
import com.ivy.ui.kit.frame.BarIcon
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.LocalAmountsHidden
import com.ivy.ui.kit.frame.kitBleed
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.input.KeypadPanel
import com.ivy.ui.kit.input.toggleCalculator
import com.ivy.ui.kit.kitFade
import com.ivy.ui.kit.model.KitEntry
import com.ivy.ui.kit.model.KitKey
import java.time.ZoneId
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay

private val CalculatorIcon = 23.dp
private val ScrollToLower = 14.dp
private val RowsTop = 16.dp
private val ShortRowsTop = 6.dp
private val LowNumberBottom = 10.dp
private val LowSlotTop = 14.dp
private val PaneNumberTop = 6.dp
private val PaneNumberBottom = 14.dp
private const val RowHeight = 38
private const val RowPerFont = 16
private const val SegmentCap = 4.2f
private const val TypeFadeMillis = 240
private const val AnnounceAfter = 900L

@Composable
internal fun NewEntryPage(
    state: EditTransactionViewState?,
    type: TransactionType,
    entry: KitEntry,
    actions: NewEntryActions,
    onBack: () -> Unit,
    onSave: () -> Unit,
) {
    val form = actions.form
    val alpha = rememberTypeFade(type)
    val rows = entryRows(state, type, actions.numbers, form.missing)
    val label = amountLabel(state, type, actions)
    val isLow = Kit.window.rendah
    val isInPane = LocalKitPane.current != null
    val rowsTop = if (Kit.window.pendek) ShortRowsTop else RowsTop
    val rowHeight = (RowHeight + RowPerFont * Kit.window.k).dp
    val segments = listOf(
        stringResource(R.string.k3_common_expense),
        stringResource(R.string.k3_common_income),
        stringResource(R.string.k3_common_transfer)
    ).toImmutableList()

    KitPage(
        bar = { EntryBar(entry, actions, isLoaded = state != null, onBack = onBack) },
        modifier = hardwareKeys(entry, onSave).then(lowerOnDrag(actions)),
        bottom = {
            KeypadPanel(
                entry = entry,
                state = form.keypad,
                button = stringResource(R.string.k3_common_save),
                onSave = onSave,
                enabled = state != null
            )
        }
    ) {
        if (isLow) {
            // In a dialog the number stands a little lower (07)
            val top = if (isInPane) PaneNumberTop else 0.dp
            val bottom = if (isInPane) PaneNumberBottom else LowNumberBottom
            item(key = "number") { Amount(entry, actions, label, bottom = bottom, top = top) }
            segment(segments, type, actions)
        } else {
            segment(segments, type, actions)
            item(key = "number") {
                Amount(entry, actions, label, top = BigPlace.Form.top(), bottom = BigPlace.Form.bottom())
            }
        }
        item(key = "slot") {
            NewEntrySlot(
                state = state,
                type = type,
                actions = actions,
                modifier = Modifier
                    .kitBleed()
                    .padding(top = if (isLow) LowSlotTop else 0.dp)
                    .graphicsLayer { this.alpha = alpha.value }
            )
        }
        item(key = "gap") { Spacer(Modifier.height(rowsTop)) }
        entryRowItems(rows, actions, state, Modifier.graphicsLayer { this.alpha = alpha.value }, rowHeight)
    }
}

private fun LazyListScope.segment(
    segments: ImmutableList<String>,
    type: TransactionType,
    actions: NewEntryActions,
) {
    item(key = "type") {
        Segmented(
            items = segments,
            selected = EntryTypes.indexOf(type),
            onSelect = { actions.onEvent(EditTransactionViewEvent.OnSetTransactionType(EntryTypes[it])) },
            cap = SegmentCap
        )
    }
}

private fun LazyListScope.entryRowItems(
    rows: ImmutableList<EntryRowUi>,
    actions: NewEntryActions,
    state: EditTransactionViewState?,
    modifier: Modifier,
    height: Dp,
) {
    items(rows, key = { it.field }) { row ->
        DetailRow(
            label = row.label,
            value = row.value,
            modifier = modifier,
            isValueQuiet = row.value == null || row.isQuiet,
            isStrong = row.isStrong,
            isOneLine = true,
            minHeight = height,
            onClick = state?.let { { actions.openRow(row.field, it) } }
        )
    }
}

private fun NewEntryActions.openRow(field: EntryField, state: EditTransactionViewState) {
    val sheet = when (field) {
        EntryField.Rate -> NewEntrySheet.Rate
        EntryField.Name -> NewEntrySheet.Name
        EntryField.Date -> NewEntrySheet.Date
        EntryField.Note -> NewEntrySheet.Note
        EntryField.Tags -> NewEntrySheet.Tags
        EntryField.Fee -> NewEntrySheet.Fee
        EntryField.Category -> NewEntrySheet.Category
        EntryField.Repeat -> null
    }
    if (sheet != null) form.open(sheet) else repeat(state)
}

/** "Ulangi": the form of a planned payment, filled with what is here. */
private fun NewEntryActions.repeat(state: EditTransactionViewState) {
    open(
        EditPlannedScreen(
            plannedPaymentRuleId = null,
            type = state.transactionType,
            amount = numbers.value.takeIf { it != 0.0 },
            accountId = state.account?.id,
            categoryId = state.category?.id?.value,
            title = state.title,
            description = state.description,
            startDate = state.dateTime?.atZone(ZoneId.systemDefault())?.toLocalDate(),
            tagIds = state.transactionAssociatedTags.map { it.value },
            fromEntry = true
        )
    )
}

@Composable
private fun EntryBar(
    entry: KitEntry,
    actions: NewEntryActions,
    isLoaded: Boolean,
    onBack: () -> Unit,
) {
    val form = actions.form
    KitBar(title = stringResource(R.string.k3_entry_title), onBack = onBack) {
        BarIcon(
            icon = R.drawable.kit_b_calc,
            description = stringResource(R.string.k3_input_calculator),
            onClick = {
                form.keypad.isUp = true
                entry.toggleCalculator()
            },
            size = CalculatorIcon,
            isOn = entry.isCalculating
        )
        BarIcon(
            icon = R.drawable.kit_b_template,
            description = stringResource(R.string.k3_common_templates),
            onClick = { form.open(NewEntrySheet.Templates) },
            enabled = isLoaded
        )
    }
}

/** "Jumlah", or what the number makes: what is missing, what is left, what arrives. */
@Composable
private fun amountLabel(
    state: EditTransactionViewState?,
    type: TransactionType,
    actions: NewEntryActions,
): AmountLabel {
    val numbers = actions.numbers
    val isMissing = actions.form.missing.field == MissingAmount
    val base = state?.baseCurrency.orEmpty()
    val left = numbers.left?.takeIf { type != TransactionType.INCOME }?.let { left ->
        val account = numbers.from
        stringResource(
            R.string.k3_entry_left,
            account?.name.orEmpty(),
            money(left, account?.currency ?: base)
        )
    }
    Announce(left)
    return when {
        isMissing -> AmountLabel(stringResource(R.string.k3_input_need_amount), isStrong = true)
        left != null -> AmountLabel(left, isStrong = true)
        numbers.received != null -> AmountLabel(
            stringResource(
                R.string.k3_entry_becomes,
                money(numbers.received, numbers.to?.currency ?: base)
            ),
            isStrong = false
        )

        else -> AmountLabel(stringResource(R.string.k3_common_amount), isStrong = false)
    }
}

private data class AmountLabel(val text: String, val isStrong: Boolean)

/** What is left is read aloud once the typing has stopped. */
@Composable
private fun Announce(text: String?) {
    val view = LocalView.current
    LaunchedEffect(text) {
        if (text != null) {
            delay(AnnounceAfter)
            @Suppress("DEPRECATION")
            view.announceForAccessibility(text)
        }
    }
}

@Composable
private fun Amount(
    entry: KitEntry,
    actions: NewEntryActions,
    label: AmountLabel,
    top: Dp,
    bottom: Dp,
) {
    val form = actions.form
    val value = actions.numbers.value
    // A number that came filled stays covered until the first key
    val isCovered = LocalAmountsHidden.current && !entry.isTouched && value != 0.0
    val typed = entry.text.takeUnless { isCovered }
    Box(
        Modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { form.keypad.isUp = true }
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
    ) {
        BigNumber(
            value = value,
            label = label.text,
            currency = entry.currency,
            unit = BigUnit.Symbol,
            place = BigPlace.Form,
            top = top,
            bottom = bottom,
            typed = typed,
            hasCursor = typed != null && form.keypad.isUp,
            isStrong = label.isStrong
        )
    }
}

/** A change of the type lets the new slot and rows come in. */
@Composable
private fun rememberTypeFade(type: TransactionType): Animatable<Float, *> {
    val alpha = remember { Animatable(1f) }
    var shown by remember { mutableStateOf(type) }
    LaunchedEffect(type) {
        if (shown != type) {
            shown = type
            alpha.snapTo(0f)
            alpha.animateTo(1f, kitFade(TypeFadeMillis))
        }
    }
    return alpha
}

/** Scrolling the content on by more than 14 lowers the keypad. */
@Composable
private fun lowerOnDrag(actions: NewEntryActions): Modifier {
    val keypad = actions.form.keypad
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

/** A keyboard on the phone types the number too: digits, comma, Backspace, Enter. */
@Composable
private fun hardwareKeys(entry: KitEntry, onSave: () -> Unit): Modifier {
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
            if (isDown) {
                if (press != null) entry.press(press)
                if (isEnter) onSave()
            }
            press != null || isEnter
        }
        .focusable()
}
