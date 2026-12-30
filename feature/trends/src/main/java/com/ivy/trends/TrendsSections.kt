package com.ivy.trends

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitCurve
import com.ivy.ui.kit.benda.DailyBars
import com.ivy.ui.kit.benda.PaperInk
import com.ivy.ui.kit.benda.SpiralPaper
import com.ivy.ui.kit.benda.TREND_DRAW_MS
import com.ivy.ui.kit.benda.indexAt
import com.ivy.ui.kit.benda.paperGrid
import com.ivy.ui.kit.benda.rememberObjectClock
import com.ivy.ui.kit.component.ChartScrubState
import com.ivy.ui.kit.component.KitPill
import com.ivy.ui.kit.component.KitRow
import com.ivy.ui.kit.component.PlainTile
import com.ivy.ui.kit.component.chartScrub
import com.ivy.ui.kit.frame.Skeleton
import com.ivy.ui.kit.frame.SkeletonRows
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.insightEnter
import com.ivy.ui.kit.kitFade

private val RowsTop = 30.dp
private val AverageTop = 22.dp
private val EmptyTop = 36.dp
private val RowHeight = 62.dp
private const val HoldFade = 160
private const val RangeFade = 280
private const val TileFade = 240
private const val MonthSheets = 2

private val PillTop = 36.dp
private val PillEnd = 12.dp
private val PillSide = 11.dp
private const val PillWidth = 22
private const val PillWidthPerScale = 58

private val MessageDown = 7.dp
private val ReasonTop = 4.dp
private val RetryTop = 16.dp

internal fun LazyListScope.charts(
    state: TrendsState,
    view: TrendsView,
    scrub: ChartScrubState,
    scroll: LazyListState,
    onEvent: (TrendsEvent) -> Unit,
) {
    item(key = "paper") {
        Box(Modifier.fillMaxWidth().insightEnter()) { TrendsPaper(state, view, scrub, onEvent) }
    }
    item(key = "rows") {
        Box(Modifier.fillMaxWidth().insightEnter()) {
            TrendsRows(view, rememberPickSheet(view.sheet, scroll, onEvent))
        }
    }
    val window = view.window
    val average = window?.averageExpense
    if (average != null) {
        item(key = "average") {
            KitRow(
                title = stringResource(R.string.k3_trend_average_expense),
                modifier = Modifier.insightEnter().padding(top = AverageTop),
                subtitle = pluralStringResource(
                    R.plurals.k3_input_period_last_months,
                    window.averagedMonths,
                    window.averagedMonths,
                ),
                value = money(average),
                minHeight = RowHeight,
            )
        }
    }
}

/** The paper with its four sheets. */
@Composable
private fun TrendsPaper(
    state: TrendsState,
    view: TrendsView,
    scrub: ChartScrubState,
    onEvent: (TrendsEvent) -> Unit,
) {
    val ink = PaperInk.of(Kit.colors.isDark)
    val hold = animateFloatAsState(if (scrub.index >= 0) 1f else 0f, kitFade(HoldFade), label = "hold")
    // The lines are drawn once, on the sheet that is on top at that time
    val drawnSheet = remember { view.sheet }
    val draw = rememberObjectClock(Unit, TREND_DRAW_MS, play = !state.isDrawn)
    val send by rememberUpdatedState(onEvent)
    LaunchedEffect(Unit) { send(TrendsEvent.Drawn) }

    val rangeFade = remember { Animatable(1f) }
    var fadedRange by remember { mutableStateOf(state.range) }
    LaunchedEffect(state.range) {
        if (state.range != fadedRange) {
            fadedRange = state.range
            rangeFade.snapTo(0f)
            rangeFade.animateTo(1f, tween(RangeFade, easing = KitCurve.Out)) // kit-ok: ease-out of layar/tren
        }
    }

    SpiralPaper(ink = ink, pages = view.sheets.size, current = view.sheet.ordinal) { index ->
        val sheet = view.sheets[index]
        val isOnTop = sheet.sheet == view.sheet
        val isByMonths = index >= MonthSheets
        Box(
            Modifier
                .fillMaxSize()
                .paperGrid(ink)
                .then(if (isOnTop) Modifier else Modifier.clearAndSetSemantics { })
        ) {
            DailyBars(
                sheet = sheet.chart,
                ink = ink,
                text = Kit.type.paint,
                modifier = Modifier
                    .graphicsLayer { alpha = if (isByMonths) rangeFade.value else 1f }
                    .chartScrub(
                        state = scrub,
                        points = sheet.points,
                        indexAt = { fraction, width -> sheet.chart.indexAt(fraction, width) },
                        read = { view.words.said(sheet, it) },
                    ),
                hold = { if (isOnTop) scrub.index else -1 },
                holdFade = { if (isOnTop) hold.value else 0f },
                draw = if (sheet.sheet == drawnSheet) draw else ({ Float.MAX_VALUE }),
            )
            if (isByMonths) {
                RangePill(
                    range = state.range,
                    onClick = { onEvent(TrendsEvent.NextRange) },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = PillTop, end = PillEnd),
                )
            }
        }
    }
}

@Composable
private fun RangePill(range: TrendsRange, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val label = rangeLabel(range)
    KitPill(
        text = label,
        onClick = onClick,
        modifier = modifier,
        color = Kit.colors.sel,
        minWidth = (PillWidthPerScale * Kit.type.k + PillWidth).dp,
        name = stringResource(R.string.k3_trend_range_a11y, label),
        side = PillSide,
    )
}

@Composable
private fun TrendsRows(view: TrendsView, onPick: (TrendsSheet) -> Unit) {
    Column(Modifier.padding(top = RowsTop)) {
        view.sheets
            .filter { view.hasBalance || it.sheet != TrendsSheet.Balance }
            .forEach { sheet ->
                val isSelected = sheet.sheet == view.sheet
                KitRow(
                    title = sheet.row,
                    modifier = Modifier.semantics {
                        role = Role.Tab
                        selected = isSelected
                    },
                    tile = { SheetTile(sheet.icon, isSelected) },
                    value = money(sheet.rowValue, sign = sheet.sign),
                    minHeight = RowHeight,
                    onClick = { onPick(sheet.sheet) },
                )
            }
    }
}

/** The dark tile fades over the light one. */
@Composable
private fun SheetTile(@DrawableRes icon: Int, isSelected: Boolean) {
    val fade = animateFloatAsState(if (isSelected) 1f else 0f, kitFade(TileFade), label = "tile")
    Box {
        PlainTile(icon)
        PlainTile(icon, Modifier.graphicsLayer { alpha = fade.value }, selected = true)
    }
}

/** Paper with its grid and nothing on it. */
@Composable
private fun BlankPaper(content: @Composable () -> Unit = {}) {
    val ink = PaperInk.of(Kit.colors.isDark)
    SpiralPaper(ink = ink, pages = 1, current = 0) {
        Box(
            Modifier
                .fillMaxSize()
                .paperGrid(ink),
            contentAlignment = Alignment.Center,
        ) { content() }
    }
}

internal fun LazyListScope.loading() {
    item(key = "paper") { Box(Modifier.fillMaxWidth().insightEnter()) { BlankPaper() } }
    item(key = "rows") {
        Skeleton(Modifier.insightEnter().padding(top = RowsTop)) { SkeletonRows(count = TrendsSheet.entries.size) }
    }
}

internal fun LazyListScope.failed(isOutOfMemory: Boolean, onRetry: () -> Unit) {
    item(key = "paper") {
        Box(Modifier.fillMaxWidth().insightEnter()) {
        BlankPaper {
            Column(
                Modifier
                    .fillMaxWidth()
                    .offset(y = MessageDown),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                BasicText(
                    text = stringResource(R.string.k3_trend_failed),
                    style = Kit.type.row.copy(color = Kit.colors.on, textAlign = TextAlign.Center),
                )
                if (isOutOfMemory) {
                    Spacer(Modifier.height(ReasonTop))
                    BasicText(
                        text = stringResource(R.string.k3_trend_failed_memory),
                        style = Kit.type.meta.copy(color = Kit.colors.on2, textAlign = TextAlign.Center),
                    )
                }
                Spacer(Modifier.height(RetryTop))
                KitPill(
                    text = stringResource(R.string.k3_common_retry),
                    onClick = onRetry,
                    color = Kit.colors.sel,
                )
            }
        }
        }
    }
}

/** Nothing was ever recorded. */
internal fun LazyListScope.empty(onAdd: () -> Unit) {
    item(key = "paper") { Box(Modifier.fillMaxWidth().insightEnter()) { BlankPaper() } }
    item(key = "first") {
        KitRow(
            title = stringResource(R.string.k3_frame_first_transaction),
            modifier = Modifier.insightEnter().padding(top = EmptyTop),
            tile = { PlainTile(R.drawable.kit_plus) },
            minHeight = RowHeight,
            onClick = onAdd,
        )
    }
}
