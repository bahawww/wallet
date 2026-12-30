package com.ivy.trends

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.navigation.DayScreen
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.MonthSummaryScreen
import com.ivy.navigation.PaneDefault
import com.ivy.navigation.Screen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.frame.KitLayout
import com.ivy.ui.kit.frame.KitSide
import com.ivy.ui.kit.frame.LocalKitPane
import com.ivy.ui.kit.frame.kitPaneLayout
import com.ivy.ui.kit.insightEnter
import com.ivy.ui.kit.KitSign
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.component.BigNumber
import com.ivy.ui.kit.component.BigPlace
import com.ivy.ui.kit.component.ChartScrubState
import com.ivy.ui.kit.component.chartScrubEnd
import com.ivy.ui.kit.component.rememberChartScrub
import com.ivy.ui.kit.filter.FilterChips
import com.ivy.ui.kit.filter.InsightActions
import com.ivy.ui.kit.frame.BarIcon
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.frame.rememberKitScroll
import com.ivy.ui.kit.input.PeriodSheet
import com.ivy.ui.kit.input.periodName
import com.ivy.ui.kit.kitFade
import com.ivy.ui.kit.model.KitPeriod
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** A page that is scrolled further than this goes back to the top when another sheet is chosen. */
private val ScrolledFar = 60.dp

private const val Dimmed = .2f
private const val NumberFade = 260
private val ChipsBottom = 6.dp
private const val PaneHold = 120L

/** The second page of Insight: how spending, the balance and the difference change over time. */
@Composable
fun TrendsPage(pages: @Composable () -> Unit, actions: InsightActions = InsightActions()) {
    val model: TrendsViewModel = screenScopedViewModel()
    val viewModel = remember(model) { model.apply { open() } }
    val navigation = navigation()
    val state = viewModel.uiState()
    var held by remember { mutableStateOf(-1) }
    PaneDefault(
        screen = trendPane(state, held),
        emptyIcon = null,
    )
    TrendsUi(
        state = state,
        onEvent = viewModel::onEvent,
        pages = pages,
        actions = actions,
        onAdd = {
            navigation.navigateTo(
                EditTransactionScreen(initialTransactionId = null, type = TransactionType.EXPENSE)
            )
        },
        onHold = { held = it },
    )
}

/** [held] reads a point as if a finger was on it, for screenshots. */
@Composable
fun TrendsUi(
    state: TrendsState,
    onEvent: (TrendsEvent) -> Unit,
    pages: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    actions: InsightActions = InsightActions(),
    onAdd: () -> Unit = {},
    held: Int = -1,
    onHold: (Int) -> Unit = {},
) {
    var isPickingPeriod by remember { mutableStateOf(false) }
    val scroll = rememberKitScroll()
    // Another sheet, range or period is not read yet
    val scrub = key(state.sheet, state.range, state.period) { rememberChartScrub(held) }
    val view = trendsView(state)
    val twoPane = kitPaneLayout() == KitLayout.TwoPane
    val hold = rememberUpdatedState(onHold)
    LaunchedEffect(scrub.index, scrub.isFingerDown, twoPane) {
        if (twoPane && scrub.isFingerDown) delay(PaneHold)
        hold.value(scrub.index)
    }

    KitPage(
        bar = {
            TrendsBar(
                state = state,
                view = view,
                scrub = scrub,
                actions = actions,
                onEvent = onEvent,
                onPickPeriod = {
                    val year = (state.period as? KitPeriod.Month)?.name?.year ?: state.firstYear
                    onEvent(TrendsEvent.LoadSpending(year))
                    isPickingPeriod = true
                },
            )
        },
        modifier = modifier.chartScrubEnd(scrub),
        scroll = scroll,
    ) {
        item(key = "pages") { pages() }
        item(key = "number") {
            Box(Modifier.fillMaxWidth().insightEnter()) { TrendsNumber(state, view, scrub) }
        }
        item(key = "chips") {
            FilterChips(
                actions.chips,
                actions.onRemoveChip,
                Modifier.insightEnter().padding(bottom = ChipsBottom),
            )
        }
        when (val content = state.content) {
            TrendsContent.Loading -> loading()
            is TrendsContent.Failed -> failed(content.isOutOfMemory) { onEvent(TrendsEvent.Retry) }
            is TrendsContent.Shown -> if (view.sheets.isEmpty()) {
                empty(onAdd)
            } else {
                charts(state, view, scrub, scroll, onEvent)
            }
        }
    }

    if (isPickingPeriod) {
        PeriodSheet(
            period = state.period,
            startDay = state.startDay,
            onPick = { onEvent(TrendsEvent.SelectPeriod(it)) },
            onDismiss = { isPickingPeriod = false },
            firstYear = state.firstYear,
            spending = state.monthlySpending,
            onYear = { onEvent(TrendsEvent.LoadSpending(it)) },
        )
    }
}

/** What the state shows, in the words and formats of the app. */
internal class TrendsView(
    val words: TrendWords,
    /** The sheet on top: the one of the balance is not there without a balance. */
    val sheet: TrendsSheet,
    /** Empty while there is nothing to draw. */
    val sheets: List<SheetUi>,
    val window: MonthWindow?,
    /** Under the big number when there is nothing to draw. */
    val restLabel: String,
    val hasBalance: Boolean,
) {
    val top: SheetUi? = sheets.getOrNull(sheet.ordinal)
}

@Composable
private fun trendsView(state: TrendsState): TrendsView {
    val shown = state.content as? TrendsContent.Shown
    val trends = shown?.trends
    val today = trends?.days?.today ?: kitNow().toLocalDate()
    val words = trendWords(shown?.currency.orEmpty(), today)
    val hasBalance = trends?.hasBalance ?: true
    val isMissing = trends?.isRecorded == false || !hasBalance && state.sheet == TrendsSheet.Balance
    val sheet = if (isMissing) TrendsSheet.PerDay else state.sheet
    val window = remember(trends, state.range) { trends?.window(state.range) }
    val width = (Kit.window.size.width - KitSize.Side - KitSize.Side).value
    val sheets = if (trends != null && window != null && trends.isRecorded) {
        words.sheets(
            trends,
            state.period,
            window,
            width,
            omitLastDay = LocalKitPane.current?.side == KitSide.Left,
        )
    } else {
        emptyList()
    }
    return TrendsView(
        words = words,
        sheet = sheet,
        sheets = sheets,
        window = window,
        restLabel = words.restLabel(sheet, state.period),
        hasBalance = hasBalance,
    )
}

/** The point that is read on the sheet on top, or null. */
private fun SheetUi.read(scrub: ChartScrubState): Int? = scrub.index.takeIf { it in 0 until points }

@Composable
private fun TrendsBar(
    state: TrendsState,
    view: TrendsView,
    scrub: ChartScrubState,
    actions: InsightActions,
    onEvent: (TrendsEvent) -> Unit,
    onPickPeriod: () -> Unit,
) {
    val top = view.top
    val mini = top?.let { sheet ->
        money(sheet.read(scrub)?.let(sheet.valueAt) ?: sheet.value, sign = sheet.sign)
    }
    val swipe = (state.period as? KitPeriod.Month)?.let { month ->
        {
                isNext: Boolean ->
            val other = KitPeriod.Month(month.name.plusMonths(if (isNext) 1L else -1L))
            onEvent(TrendsEvent.SelectPeriod(other))
        }
    }
    KitBar(
        title = periodName(state.period, state.startDay, kitNow().toLocalDate(), kitLocale()),
        left = {
            BarIcon(
                icon = R.drawable.kit_filter,
                description = stringResource(R.string.k3_common_filter),
                onClick = actions.onFilter,
            )
        },
        mini = mini,
        onTitle = onPickPeriod,
        onSwipeTitle = swipe,
        right = {
            BarIcon(
                icon = R.drawable.kit_export,
                description = stringResource(R.string.k3_common_export),
                onClick = actions.onExport,
            )
        },
    )
}

@Composable
private fun TrendsNumber(state: TrendsState, view: TrendsView, scrub: ChartScrubState) {
    val top = view.top
    val read = top?.read(scrub)
    val fade = remember { Animatable(1f) }
    var faded by remember { mutableStateOf(view.sheet) }
    LaunchedEffect(view.sheet) {
        if (view.sheet != faded) {
            faded = view.sheet
            fade.snapTo(Dimmed)
            fade.animateTo(1f, kitFade(NumberFade))
        }
    }
    val isLoading = state.content == TrendsContent.Loading
    val value = when {
        top != null -> read?.let(top.valueAt) ?: top.value
        state.content is TrendsContent.Shown -> 0.0
        else -> null
    }
    BigNumber(
        value = value,
        label = if (top == null) view.restLabel else read?.let(top.labelAt) ?: top.label,
        modifier = Modifier.graphicsLayer { alpha = fade.value },
        sign = top?.sign ?: KitSign.Minus,
        place = BigPlace.UnderSegment,
        isFailed = !isLoading && value == null,
    )
}

/** Brings the chosen sheet to the top, and the page back up when it is far down. */
@Composable
internal fun rememberPickSheet(
    current: TrendsSheet,
    scroll: LazyListState,
    onEvent: (TrendsEvent) -> Unit,
): (TrendsSheet) -> Unit {
    val scope = rememberCoroutineScope()
    val far = with(LocalDensity.current) { ScrolledFar.toPx() }
    return { sheet ->
        if (sheet != current) {
            onEvent(TrendsEvent.SelectSheet(sheet))
            if (scroll.firstVisibleItemIndex > 0 || scroll.firstVisibleItemScrollOffset > far) {
                scope.launch { scroll.animateScrollToItem(0) }
            }
        }
    }
}

/** The day, the days, or the month that the right pane of Tren shows. */
internal fun trendPane(state: TrendsState, held: Int): Screen? {
    val trends = (state.content as? TrendsContent.Shown)?.trends?.takeIf { it.isRecorded } ?: return null
    val window = trends.window(state.range)
    return when (state.sheet) {
        TrendsSheet.PerDay -> dayOf(trends.days.perDay.points, held, lastDay = false)
        TrendsSheet.Spending -> dayOf(trends.days.cumulative.points, held, lastDay = true)
        TrendsSheet.Balance, TrendsSheet.Difference -> monthOf(window, held)
    }
}

private fun monthOf(window: MonthWindow, held: Int): Screen? {
    val at = if (held >= 0) held else window.rest
    return window.months.getOrNull(at)?.month?.let(::MonthSummaryScreen)
}

private fun dayOf(points: List<DayPoint>, held: Int, lastDay: Boolean): Screen? {
    if (points.isEmpty()) return null
    val point = points.getOrNull(held) ?: points.last()
    return if (lastDay || point.from == point.to) DayScreen(point.to) else DayScreen(point.from, point.to)
}
