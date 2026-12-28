package com.ivy.budgets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.data.model.IntervalType
import com.ivy.legacy.datamodel.Budget
import com.ivy.legacy.ui.kit.rememberKitEntry
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.benda.NOTES_CHANGE_MS
import com.ivy.ui.kit.benda.NoteMotion
import com.ivy.ui.kit.benda.rememberObjectClock
import com.ivy.ui.kit.component.BigNumber
import com.ivy.ui.kit.component.BigPlace
import com.ivy.ui.kit.component.BigUnit
import com.ivy.ui.kit.component.DetailRow
import com.ivy.ui.kit.component.KitTile
import com.ivy.ui.kit.component.PlainTile
import com.ivy.ui.kit.component.Segmented
import com.ivy.ui.kit.component.SwitchRow
import com.ivy.ui.kit.component.bottom
import com.ivy.ui.kit.component.rememberDraftGuard
import com.ivy.ui.kit.component.top
import com.ivy.ui.kit.frame.BarIcon
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.rememberKitScroll
import com.ivy.ui.kit.input.KeypadPanel
import com.ivy.ui.kit.input.KeypadState
import com.ivy.ui.kit.input.NameRow
import com.ivy.ui.kit.input.keyHeight
import com.ivy.ui.kit.input.rememberKeypadState
import com.ivy.ui.kit.input.rememberMissingField
import com.ivy.ui.kit.input.toggleCalculator
import com.ivy.ui.kit.model.KitEntry
import com.ivy.ui.kit.model.KitKey
import com.ivy.ui.kit.model.TileUi
import com.ivy.wallet.domain.deprecated.logic.model.CreateBudgetData
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import java.util.UUID

private const val MissingLimit = "amount"
private val CalculatorIcon = 23.dp
private val ScrollToLower = 14.dp
private val SwitchHeight = 62.dp
private val DecoWidth = 216.dp
private val DecoFrom = 88.dp
private val DecoMost = 150.dp
private val DecoOver = 4.dp
private const val DecoSeed = 33
private const val KeyRows = 4
private val KeySpaces = 32.dp
private val Periods = listOf(IntervalType.MONTH, IntervalType.WEEK)

/** Where the switch ends and the keys begin, in pixels of the window. 0 = not measured. */
private class Room {
    var rowEnd by mutableFloatStateOf(0f)
    var keysTop by mutableFloatStateOf(0f)
}

/** "Budget baru" (layar/budget-baru.md). Nothing is saved before "Simpan". */
@Composable
internal fun NewBudgetPage(
    state: NewBudgetState,
    onEvent: (NewBudgetEvent) -> Unit,
    onBack: () -> Unit,
    onFinish: () -> Unit,
    onNewCategory: () -> Unit,
    made: String? = null,
    onUseNew: () -> Unit = {},
    /** What a picture starts with. */
    typed: KitEntry? = null,
    start: IntervalType = IntervalType.MONTH,
    startsOn: Boolean = false,
    startName: String = "",
    startCategory: UUID? = null,
) {
    var period by rememberSaveable { mutableStateOf(start) }
    var name by rememberSaveable { mutableStateOf(startName) }
    // Null = the category that the form suggests
    var chosen by rememberSaveable { mutableStateOf(startCategory?.toString()) }
    var rollover by rememberSaveable { mutableStateOf(startsOn) }
    var isPicking by rememberSaveable { mutableStateOf(false) }
    // The category that was just made, while several are being picked
    var isFromMany by rememberSaveable { mutableStateOf(false) }
    var marked by rememberSaveable { mutableStateOf<String?>(null) }

    val suggested = suggestedFor(state)
    val ids = chosen?.let(::idsOf) ?: suggested
    val automatic = autoNameOf(ids, state.categories)
    val entry = typed ?: rememberKitEntry(value = 0.0, currency = state.currency)
    val keypad = rememberKeypadState()
    val missing = rememberMissingField()
    val scroll = rememberKitScroll()
    val scope = rememberCoroutineScope()
    val toast = rememberFailToast()

    MadeCategory(state, made, onUseNew) {
        if (isFromMany) {
            marked = marked.with(it)
        } else {
            chosen = it
            isPicking = false
        }
    }
    LaunchedEffect(entry.text) {
        if (entry.text.isNotEmpty()) missing.clear()
    }

    fun save() {
        // "Pakai" of the calculator comes first
        if (state.isLoading || entry.isCalculating) return
        val amount = entry.value ?: 0.0
        if (amount <= 0) {
            missing.ask(MissingLimit)
            keypad.isUp = true
            scope.launch { scroll.animateScrollToItem(0) }
            return
        }
        val data = CreateBudgetData(
            name = name.trim().ifEmpty { automatic },
            amount = amount,
            categoryIdsSerialized = serialized(ids),
            accountIdsSerialized = "",
            period = period,
            rollover = rollover,
        )
        onEvent(NewBudgetEvent.OnSave(data, toast, onFinish))
    }

    fun lower() {
        if (entry.text.isNotEmpty()) keypad.isUp = false
    }

    val isChanged = listOf(
        entry.text.isNotEmpty(),
        name.isNotEmpty(),
        rollover != startsOn,
        period != start,
        chosen != null && ids != suggested,
    ).any { it }
    val guard = rememberDraftGuard(
        isChanged = isChanged,
        onLeave = onBack,
        title = stringResource(R.string.k3_budget_discard),
    )
    val room = remember { Room() }
    val keysHeight = keyHeight(isInSheet = false) * KeyRows + KeySpaces

    KitPage(
        bar = { FormBar(entry, keypad, onBack = { guard.leave() }) },
        modifier = hardwareKeys(entry, keypad, ::save).then(lowerOnDrag(keypad)),
        scroll = scroll,
        bottom = {
            KeypadPanel(
                entry = entry,
                state = keypad,
                button = stringResource(R.string.k3_common_save),
                onSave = ::save,
                hasFade = !room.hasDeco(LocalDensity.current),
                modifier = Modifier.onGloballyPositioned {
                    if (keypad.isUp) room.keysTop = it.positionInWindow().y
                },
            )
        }
    ) {
        item(key = "period") {
            Segmented(
                items = persistentListOf(
                    stringResource(R.string.k3_budget_monthly),
                    stringResource(R.string.k3_common_weekly),
                ),
                selected = Periods.indexOf(period),
                onSelect = { period = Periods[it] },
            )
        }
        item(key = "number") {
            Limit(entry, keypad, isMissing = missing.field == MissingLimit)
        }
        item(key = "name") {
            NameRow(
                value = name,
                onChange = { name = it },
                placeholder = automatic,
                tile = {
                    NameTile(ids, state)
                },
                max = NameMax,
                onFocus = { keypad.isUp = false },
            )
        }
        item(key = "category") {
            DetailRow(
                label = stringResource(R.string.k3_common_category),
                value = categoryValue(ids, state),
                isOneLine = true,
                onClick = {
                    lower()
                    isPicking = true
                },
            )
        }
        item(key = "rollover") {
            SwitchRow(
                title = stringResource(rolloverLabel(period.isWeek)),
                checked = rollover,
                onChange = {
                    lower()
                    rollover = it
                },
                minHeight = SwitchHeight,
            )
        }
        item(key = "deco") { Deco((entry.value ?: 0.0) * state.toRupiah, room, scroll) }
        // The page does not jump when the keys go down
        item(key = "end") { Spacer(Modifier.height(if (keypad.isUp) 0.dp else keysHeight)) }
    }

    if (isPicking) {
        BudgetCategorySheet(
            categories = state.categories,
            selected = withMarked(ids, marked),
            onPick = {
                chosen = it.joinToString(",")
                marked = null
                isPicking = false
            },
            onMark = { marked = it.joinToString(",") },
            onNew = {
                isFromMany = it
                onNewCategory()
            },
            onDismiss = {
                marked = null
                isPicking = false
            },
        )
    }
}

private fun idsOf(joined: String): ImmutableList<UUID> =
    joined.split(',').filter { it.isNotEmpty() }.map(UUID::fromString).toImmutableList()

private fun serialized(ids: List<UUID>): String =
    if (ids.isEmpty()) "" else Budget.serialize(ids)

/** The first category for expenses without a budget, else the first one. */
private fun suggestedFor(state: NewBudgetState): ImmutableList<UUID> {
    val free = state.categories.firstOrNull { it.id !in state.taken }
    return listOfNotNull((free ?: state.categories.firstOrNull())?.id).toImmutableList()
}

/** The marks as one text, with a category that was just made. */
internal fun String?.with(made: String): String = if (isNullOrEmpty()) made else "$this,$made"

internal fun withMarked(ids: ImmutableList<UUID>, marked: String?): ImmutableList<UUID> =
    marked?.split(",")?.filter { it.isNotEmpty() }?.map(UUID::fromString)?.toImmutableList() ?: ids

/** Takes the category that was just made, once it is in the list. */
@Composable
private fun MadeCategory(
    state: NewBudgetState,
    made: String?,
    onUseNew: () -> Unit,
    onTake: (String) -> Unit,
) {
    val take by rememberUpdatedState(onTake)
    val use by rememberUpdatedState(onUseNew)
    val isThere = state.categories.any { it.id.toString() == made }
    LaunchedEffect(made, isThere) {
        if (made != null && isThere) {
            take(made)
            use()
        }
    }
}

@Composable
private fun NameTile(ids: ImmutableList<UUID>, state: NewBudgetState) {
    if (ids.size == 1) {
        KitTile(TileUi.Icon(markOf(ids, state.categories).icon))
    } else {
        PlainTile(R.drawable.kit_budget)
    }
}

@Composable
private fun categoryValue(ids: ImmutableList<UUID>, state: NewBudgetState): String = when {
    ids.isEmpty() -> stringResource(R.string.k3_common_all)
    ids.size > 1 -> pluralStringResource(R.plurals.k3_budget_category_count, ids.size, ids.size)
    else -> state.categories.find { it.id == ids.single() }?.name.orEmpty()
}

@Composable
private fun FormBar(entry: KitEntry, keypad: KeypadState, onBack: () -> Unit) {
    KitBar(title = stringResource(R.string.k3_common_new_budget), onBack = onBack) {
        BarIcon(
            icon = R.drawable.kit_b_calc,
            description = stringResource(R.string.k3_input_calculator),
            onClick = {
                keypad.isUp = true
                entry.toggleCalculator()
            },
            size = CalculatorIcon,
            isOn = entry.isCalculating,
        )
    }
}

/** The number that is typed. It stays readable with Hide saldo. */
@Composable
private fun Limit(entry: KitEntry, keypad: KeypadState, isMissing: Boolean) {
    Box(
        Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { keypad.isUp = true }
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
    ) {
        BigNumber(
            value = entry.value ?: 0.0,
            label = stringResource(
                if (isMissing) R.string.k3_budget_need_limit else R.string.k3_budget_limit
            ),
            currency = entry.currency,
            unit = BigUnit.Symbol,
            place = BigPlace.Form,
            top = BigPlace.Form.top(),
            bottom = BigPlace.Form.bottom(),
            typed = entry.text,
            hasCursor = keypad.isUp,
            isStrong = isMissing,
        )
    }
}

private fun Room.gap(density: Density): Dp = with(density) { (keysTop - rowEnd).toDp() }

private fun Room.hasDeco(density: Density): Boolean = rowEnd > 0 && keysTop > 0 && gap(density) >= DecoFrom

/**
 * The envelope behind the keys that fills with what is typed. It takes no place in the list, and
 * is there only when enough of it can be seen.
 */
@Composable
private fun Deco(rupiah: Double, room: Room, scroll: LazyListState) {
    val density = LocalDensity.current
    val gap = room.gap(density)
    val isThere = room.hasDeco(density)
    Box(
        Modifier
            .fillMaxWidth()
            .onGloballyPositioned {
                val isAtTop = scroll.firstVisibleItemIndex == 0 &&
                    scroll.firstVisibleItemScrollOffset == 0
                if (isAtTop) room.rowEnd = it.positionInWindow().y
            }
            .layout { measurable, constraints ->
                val placed = measurable.measure(constraints.copy(minHeight = 0))
                val down = maxOf(gap - DecoMost, -DecoOver).roundToPx()
                layout(constraints.maxWidth, 0) {
                    placed.place((constraints.maxWidth - placed.width) / 2, down)
                }
            }
            .clearAndSetSemantics { },
        contentAlignment = Alignment.TopCenter,
    ) {
        if (isThere) {
            PaperEnvelope(
                left = rupiah,
                limit = rupiah,
                seed = DecoSeed,
                width = DecoWidth,
                motion = changeOf(rupiah),
            ) { }
        }
    }
}

/** The notes move from what was typed before. */
@Composable
private fun changeOf(rupiah: Double): NoteMotion? {
    val last = remember { arrayOf(rupiah) }
    val before = remember(rupiah) { last[0].also { last[0] = rupiah } }
    val isChange = before != rupiah
    val clock = rememberObjectClock(rupiah, NOTES_CHANGE_MS, play = isChange)
    return if (isChange && !Kit.calm) NoteMotion(clock, from = before to before) else null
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

/** A keyboard on the phone types the number too, while the keys are up. */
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
