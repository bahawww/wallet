package com.ivy.exchangerates

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.ivy.legacy.ui.kit.rememberKitEntry
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.component.DayHeader
import com.ivy.ui.kit.frame.HideDock
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.LocalAmountsHidden
import com.ivy.ui.kit.frame.PageAdd
import com.ivy.ui.kit.frame.Skeleton
import com.ivy.ui.kit.frame.SkeletonRows
import com.ivy.ui.kit.kitDate
import com.ivy.ui.kit.frame.kitFlush
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.kitTween
import com.ivy.ui.kit.frame.rememberKitScroll
import com.ivy.ui.kit.input.KeypadPanel
import com.ivy.ui.kit.input.rememberKeypadState
import com.ivy.ui.kit.model.KitEntry
import com.ivy.ui.kit.model.KitKey

@Composable
fun BoxWithConstraintsScope.ExchangeRatesScreen() {
    val viewModel: ExchangeRatesViewModel = screenScopedViewModel()
    val nav = navigation()
    RatesPage(
        state = viewModel.uiState(),
        onEvent = viewModel::onEvent,
        onBack = { nav.back() },
    )
}

/** How the page opens; only snapshots open it differently. */
internal class RatesStart(
    val amount: Double = FirstAmount,
    val toBase: Boolean = true,
    val isTyping: Boolean = false,
    val popup: RatesPopup = RatesPopup.None,
)

@Composable
internal fun RatesPage(
    state: RatesState,
    onEvent: (RatesEvent) -> Unit,
    onBack: () -> Unit,
    start: RatesStart = remember { RatesStart() },
) {
    // These are rates, not money of the user: Hide saldo covers nothing here
    CompositionLocalProvider(LocalAmountsHidden provides false) {
        Rates(state, onEvent, onBack, start)
    }
}

@Composable
private fun Rates(state: RatesState, onEvent: (RatesEvent) -> Unit, onBack: () -> Unit, start: RatesStart) {
    var toBase by rememberSaveable { mutableStateOf(start.toBase) }
    var isTyping by rememberSaveable { mutableStateOf(start.isTyping) }
    var popup by rememberSaveable { mutableStateOf(start.popup) }
    var added by rememberSaveable { mutableStateOf<String?>(null) }
    var swaps by remember { mutableIntStateOf(0) }

    val row = state.rows.firstOrNull { it.code == state.selected }
    val input = if (toBase) state.selected.orEmpty() else state.base
    val typed = rememberKitEntry(value = start.amount, currency = input, decimals = 8, replaces = true)
    val entry = LimitedEntry(typed) { converted(it, row?.price, toBase) >= MaxResult }
    val result = converted(entry.value ?: 0.0, row?.price, toBase)
    val view = RatesView(
        input = input,
        output = if (toBase) state.base else state.selected.orEmpty(),
        typed = entry.text.ifEmpty { "0" },
        result = result,
        resultText = numberText(resultNumber(result), kitLocale()),
        isTyping = isTyping,
    )
    val actions = RatesActions(
        onType = {
            if (!isTyping) entry.value?.let(entry::set)
            isTyping = true
        },
        onSwap = {
            entry.set(swappedAmount(result))
            toBase = !toBase
            swaps++
        },
        onSelect = { onEvent(RatesEvent.Select(it)) },
        onEdit = { popup = RatesPopup.Rate(it, isNew = false) },
        onRetry = { onEvent(RatesEvent.Retry) },
    )
    val scroll = rememberKitScroll()
    ShowAdded(state, added, scroll) { added = null }
    HideDock(isHidden = isTyping)
    PageAdd { popup = RatesPopup.Add }

    RatesList(state, view, actions, onBack, scroll, rememberSwapProgress(swaps), entry) { isTyping = false }
    RatesPopups(
        state = state,
        popup = popup,
        onOpen = { popup = it },
        onEvent = {
            if (it is RatesEvent.Add) added = it.code
            onEvent(it)
        },
    )
}

@Composable
private fun RatesList(
    state: RatesState,
    view: RatesView,
    actions: RatesActions,
    onBack: () -> Unit,
    scroll: LazyListState,
    swap: () -> Float,
    entry: KitEntry,
    onLower: () -> Unit,
) {
    val panel = remember { MutableTransitionState(view.isTyping) }
    panel.targetState = view.isTyping
    val keys: (@Composable () -> Unit)? = if (panel.currentState || panel.targetState) {
        { RatesKeys(panel, entry) }
    } else {
        null
    }
    val date = state.date?.let { kitDate(it, kitNow().toLocalDate(), kitLocale()) }
    val heading = stringResource(R.string.k3_common_currencies)
    KitPage(
        bar = {
            KitBar(
                title = stringResource(R.string.k3_common_rates),
                onBack = onBack,
                mini = view.resultText.takeIf { state.status == RatesStatus.Ready },
            )
        },
        modifier = Modifier
            .nestedScroll(rememberLowerOnDrag(onLower))
            .pointerInput(onLower) { detectTapGestures { onLower() } },
        scroll = scroll,
        bottom = keys,
    ) {
        when (state.status) {
            RatesStatus.Loading -> item { Skeleton { SkeletonRows(SkeletonCount, minHeight = RowHeight) } }
            RatesStatus.Offline -> item { RatesOffline(actions.onRetry) }
            RatesStatus.Ready -> {
                item { RatesHero(view, actions, swap) }
                item { InputPill(view, actions, swap) }
                item { DayHeader(heading, value = date, top = HeadingTop) }
                rateRows(state, actions)
            }
        }
    }
}

private fun LazyListScope.rateRows(state: RatesState, actions: RatesActions) {
    items(state.rows, key = { it.code }) { row ->
        RateRow(
            rate = row,
            isSelected = row.code == state.selected,
            onClick = {
                when {
                    row.code != state.selected -> actions.onSelect(row.code)
                    row.price == null -> actions.onEdit(row.code)
                }
            },
            onPrice = {
                if (row.code == state.selected) actions.onEdit(row.code) else actions.onSelect(row.code)
            },
        )
    }
}

@Composable
private fun RatesKeys(panel: MutableTransitionState<Boolean>, entry: KitEntry) {
    AnimatedVisibility(
        visibleState = panel,
        modifier = Modifier
            .kitFlush()
            // A tap between the keys is not a tap outside of them
            .pointerInput(Unit) { detectTapGestures { } },
        enter = slideInVertically(kitTween(PanelMillis)) { it },
        exit = slideOutVertically(kitTween(PanelMillis)) { it },
    ) {
        Box { KeypadPanel(entry, rememberKeypadState(), button = null, onSave = {}) }
    }
}

/** Scrolling the content on by more than 14 lowers the keypad. */
@Composable
private fun rememberLowerOnDrag(onLower: () -> Unit): NestedScrollConnection {
    val line = with(LocalDensity.current) { ScrollToLower.toPx() }
    return remember(onLower, line) {
        object : NestedScrollConnection {
            private var dragged = 0f

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) {
                    dragged = (dragged - available.y).coerceAtLeast(0f)
                    if (dragged > line) onLower()
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                dragged = 0f
                return Velocity.Zero
            }
        }
    }
}

/** 0 to 1 after each swap. */
@Composable
private fun rememberSwapProgress(swaps: Int): () -> Float {
    val progress = remember { Animatable(1f) }
    val calm = Kit.calm
    val move = kitTween<Float>(SwapMillis)
    LaunchedEffect(swaps) {
        if (swaps > 0 && !calm) {
            progress.snapTo(0f)
            progress.animateTo(1f, move)
        }
    }
    return { progress.value }
}

/** An added currency is scrolled to when its row is there. */
@Composable
private fun ShowAdded(state: RatesState, added: String?, scroll: LazyListState, onShow: () -> Unit) {
    val show by rememberUpdatedState(onShow)
    LaunchedEffect(added, state.rows) {
        val index = state.rows.indexOfFirst { it.code == added }
        if (index >= 0) {
            val item = RowsStart + index
            val layout = scroll.layoutInfo
            val isSeen = layout.visibleItemsInfo.any {
                it.index == item && it.offset + it.size <= layout.viewportEndOffset - layout.afterContentPadding
            }
            if (!isSeen) scroll.animateScrollToItem(item)
            show()
        }
    }
}

/** A key that would take the result to [isTooBig] does nothing. */
private class LimitedEntry(
    private val entry: KitEntry,
    private val isTooBig: (Double) -> Boolean,
) : KitEntry by entry {
    override fun press(key: KitKey) {
        entry.press(key)
        if (key is KitKey.Digits && entry.value?.let(isTooBig) == true) {
            repeat(key.text.length) { entry.press(KitKey.Backspace) }
        }
    }
}

private const val FirstAmount = 100.0
private const val SkeletonCount = 5
private const val RowsStart = 3
private const val PanelMillis = 360
private const val SwapMillis = 340
private val HeadingTop = 24.dp
private val ScrollToLower = 14.dp
