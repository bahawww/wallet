package com.ivy.trends

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ivy.design.system.income
import com.ivy.design.system.tabularNumbers
import com.ivy.legacy.utils.shortenAmount
import com.ivy.ui.R
import com.ivy.ui.motion.animatedLevel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.ceil

private val PlotHeight = 160.dp
private val TopPadding = 8.dp
private val LabelGap = 8.dp
private val MinScrollSlot = 40.dp
private val MaxBarWidth = 12.dp
private val BarGap = 2.dp
private val HighlightCorner = 12.dp
private val HighlightInset = 1.dp
private val LineWidth = 3.dp
private val PointRadius = 6.dp
private val PointCore = 3.dp
private const val BarPart = 0.32f
private const val AreaAlpha = 0.16f

/** What the two charts share, so their months line up. */
internal class ChartFrame(
    val months: ImmutableList<MonthTrend>,
    val selected: Int,
    val scroll: ScrollState,
    val axisWidth: Dp,
    val currency: String,
    val onSelect: (Int) -> Unit,
)

@Composable
internal fun FlowChart(
    frame: ChartFrame,
    scale: ChartScale,
    hideIncome: Boolean,
    description: String,
    modifier: Modifier = Modifier,
) {
    val expenseColor = MaterialTheme.colorScheme.tertiary
    val incomeColor = MaterialTheme.colorScheme.income
    val bars = frame.months.map { month ->
        key(month.month) {
            val earned = animatedLevel("trends-income-${month.month}", scale.part(month.income))
            val spent = animatedLevel("trends-expense-${month.month}", scale.part(month.expense))
            earned to spent
        }
    }
    MonthChart(
        frame = frame,
        scale = scale,
        showAmounts = true,
        description = description,
        modifier = modifier,
    ) { plot ->
        val width = minOf(MaxBarWidth.toPx(), plot.slot * BarPart)
        val gap = BarGap.toPx()
        val corner = CornerRadius(width / 2)

        fun DrawScope.bar(left: Float, level: Float, color: Color) {
            if (level <= 0f) return
            // A small amount stays a dot
            val height = maxOf(level * plot.height, width)
            drawRoundRect(color, Offset(left, plot.bottom - height), Size(width, height), corner)
        }

        return@MonthChart {
            bars.forEachIndexed { index, (earned, spent) ->
                val center = plot.x(index)
                if (hideIncome) {
                    bar(center - width / 2, spent(), expenseColor)
                } else {
                    bar(center - gap / 2 - width, earned(), incomeColor)
                    bar(center + gap / 2, spent(), expenseColor)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun BalanceChart(
    frame: ChartFrame,
    scale: ChartScale,
    hideBalance: Boolean,
    description: String,
    modifier: Modifier = Modifier,
) {
    val color = MaterialTheme.colorScheme.primary
    val pointCore = MaterialTheme.colorScheme.surfaceContainerLow
    val balances = remember(frame.months) { frame.months.map { it.balance } }
    val settled = LocalInspectionMode.current
    val grow = remember(balances) { Animatable(if (settled) 1f else 0f) }
    val spec = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(grow) { grow.animateTo(1f, spec) }
    val selected by rememberUpdatedState(frame.selected)

    MonthChart(
        frame = frame,
        scale = scale,
        showAmounts = !hideBalance,
        description = description,
        modifier = modifier,
    ) { plot ->
        val points = balances.mapIndexed { index, balance ->
            Offset(plot.x(index), plot.y(scale.part(balance)))
        }
        val zero = plot.y(scale.part(0.0))
        val line = Path().apply {
            points.forEachIndexed { index, point ->
                if (index == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
            }
        }
        val area = Path().apply {
            addPath(line)
            lineTo(points.last().x, zero)
            lineTo(points.first().x, zero)
            close()
        }
        val stroke = Stroke(LineWidth.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

        return@MonthChart {
            val level = grow.value
            scale(scaleX = 1f, scaleY = level, pivot = Offset(0f, zero)) {
                drawPath(area, color.copy(alpha = AreaAlpha))
                drawPath(line, color, style = stroke)
            }
            points.getOrNull(selected)?.let {
                val center = Offset(it.x, zero + (it.y - zero) * level)
                drawCircle(color, PointRadius.toPx(), center)
                drawCircle(pointCore, PointCore.toPx(), center)
            }
        }
    }
}

/** Where the months and amounts are on a chart, in pixels. */
internal class Plot(val slot: Float, val height: Float, val top: Float) {
    val bottom = top + height

    fun x(index: Int): Float = slot * index + slot / 2

    fun y(part: Float): Float = bottom - height * part
}

/** The widest amount label of the two charts. */
@Composable
internal fun axisWidth(ticks: ImmutableList<Double>, currency: String): Dp {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelSmall.tabularNumbers()
    val density = LocalDensity.current
    return remember(ticks, currency, style, density) {
        val widest = ticks
            .maxOfOrNull { measurer.measure(shortenAmount(it, currency), style).size.width } ?: 0
        with(density) { widest.toDp() }
    }
}

/**
 * Amounts on the left and one slot per month, with the name of the month under it. Months that do
 * not fit scroll, the current one first.
 */
@Composable
private fun MonthChart(
    frame: ChartFrame,
    scale: ChartScale,
    showAmounts: Boolean,
    description: String,
    modifier: Modifier = Modifier,
    series: CacheDrawScope.(Plot) -> (DrawScope.() -> Unit),
) {
    val months = frame.months
    val colors = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.labelSmall.tabularNumbers()
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val labels = remember(months, style, density) {
        val locale = Locale.getDefault()
        months.map {
            val name = it.month.month.getDisplayName(TextStyle.SHORT, locale)
            val text = if (it.month.month == Month.JANUARY) "$name\n${it.month.year}" else name
            measurer.measure(text, style.copy(textAlign = TextAlign.Center))
        }
    }
    val amounts = remember(scale, frame.currency, style, density) {
        scale.ticks.map { it to measurer.measure(shortenAmount(it, frame.currency), style) }.toImmutableList()
    }
    val labelHeight = with(density) { labels.maxOf { it.size.height }.toDp() }
    val height = TopPadding + PlotHeight + LabelGap + labelHeight
    val selected by rememberUpdatedState(frame.selected)
    val previous = stringResource(R.string.trends_previous_month)
    val next = stringResource(R.string.trends_next_month)

    // Time runs from left to right in every language
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {
                    contentDescription = description
                    liveRegion = LiveRegionMode.Polite
                    customActions = listOf(
                        CustomAccessibilityAction(previous) {
                            frame.onSelect(frame.selected - 1)
                            true
                        },
                        CustomAccessibilityAction(next) {
                            frame.onSelect(frame.selected + 1)
                            true
                        },
                    )
                }
        ) {
            AmountAxis(
                amounts = if (showAmounts) amounts else persistentListOf(),
                scale = scale,
                modifier = Modifier.size(frame.axisWidth, height)
            )
            Spacer(Modifier.width(LabelGap))
            BoxWithConstraints(Modifier.weight(1f)) {
                val viewport = maxWidth
                // Up to a year is seen at once, and a drag selects there
                val scrolls = months.size > Year && MinScrollSlot * months.size > viewport
                // Whole months, so the first one on the screen is not cut at the start
                val width = if (scrolls) {
                    viewport / (viewport / MinScrollSlot).toInt().coerceAtLeast(1) * months.size
                } else {
                    viewport
                }
                MonthSlots(
                    frame = frame,
                    draggable = !scrolls,
                    modifier = Modifier
                        .horizontalScroll(frame.scroll, reverseScrolling = true)
                        .width(width)
                        .height(height)
                        .drawWithCache {
                            val plot = Plot(
                                slot = size.width / months.size,
                                height = PlotHeight.toPx(),
                                top = TopPadding.toPx()
                            )
                            val drawSeries = series(plot)
                            val labelStep = ceil(
                                (labels.maxOf { it.size.width } + BarGap.toPx()) / plot.slot
                            ).toInt().coerceAtLeast(1)
                            val corner = CornerRadius(HighlightCorner.toPx())
                            val inset = HighlightInset.toPx()
                            onDrawBehind {
                                drawRoundRect(
                                    color = colors.surfaceContainerHighest,
                                    topLeft = Offset(plot.slot * selected + inset, 0f),
                                    size = Size(plot.slot - inset * 2, size.height),
                                    cornerRadius = corner
                                )
                                if (showAmounts) {
                                    scale.ticks.forEach {
                                        val y = plot.y(scale.part(it))
                                        drawLine(
                                            colors.outlineVariant,
                                            Offset(0f, y),
                                            Offset(size.width, y)
                                        )
                                    }
                                }
                                drawSeries()
                                labels.forEachIndexed { index, label ->
                                    // The current month always has its name
                                    if ((months.lastIndex - index) % labelStep == 0) {
                                        drawText(
                                            textLayoutResult = label,
                                            color = if (index == selected) {
                                                colors.onSurface
                                            } else {
                                                colors.onSurfaceVariant
                                            },
                                            topLeft = Offset(
                                                (plot.x(index) - label.size.width / 2f)
                                                    .coerceAtMost(size.width - label.size.width)
                                                    .coerceAtLeast(0f),
                                                plot.bottom + LabelGap.toPx()
                                            )
                                        )
                                    }
                                }
                            }
                        }
                )
            }
        }
    }
}

/** Takes the taps, and the drags if the chart does not need them to scroll. */
@Composable
private fun MonthSlots(frame: ChartFrame, draggable: Boolean, modifier: Modifier = Modifier) {
    val count = frame.months.size
    val onSelect by rememberUpdatedState(frame.onSelect)

    fun monthAt(x: Float, width: Int): Int = (x / width * count).toInt().coerceIn(0, count - 1)

    val taps = Modifier.pointerInput(count) {
        detectTapGestures { onSelect(monthAt(it.x, size.width)) }
    }
    val drags = if (draggable) {
        Modifier.pointerInput(count) {
            detectHorizontalDragGestures(
                onDragStart = { onSelect(monthAt(it.x, size.width)) }
            ) { change, _ ->
                change.consume()
                onSelect(monthAt(change.position.x, size.width))
            }
        }
    } else {
        Modifier
    }
    Spacer(modifier.then(taps).then(drags))
}

@Composable
private fun AmountAxis(
    amounts: ImmutableList<Pair<Double, TextLayoutResult>>,
    scale: ChartScale,
    modifier: Modifier = Modifier,
) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Spacer(
        modifier.drawWithCache {
            val plot = Plot(slot = 0f, height = PlotHeight.toPx(), top = TopPadding.toPx())
            onDrawBehind {
                amounts.forEach { (value, label) ->
                    drawText(
                        textLayoutResult = label,
                        color = color,
                        topLeft = Offset(
                            size.width - label.size.width,
                            plot.y(scale.part(value)) - label.size.height / 2f
                        )
                    )
                }
            }
        }
    )
}
