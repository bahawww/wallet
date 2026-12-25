package com.ivy.trends

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.ivy.legacy.ui.component.transaction.shortDate
import com.ivy.ui.motion.animatedLevel
import java.time.format.DateTimeFormatter

private val PlotHeight = 120.dp
private val LabelGap = 6.dp
private val LabelSpace = 8.dp
private val BarWidth = 6.dp
private val DotRadius = 1.5.dp
private val LineWidth = 1.dp
private val Dash = 3.dp
private val DashGap = 2.dp

/** A day without spending still has a bar, because it is over. */
private const val LowestBar = 0.03f
private const val RestAlpha = 0.5f
private const val FadedAlpha = 0.36f
private const val DotAlpha = 0.5f
private const val AverageAlpha = 0.38f

/** A bar for every day of the month until today, and a dot for every day to come. */
@Composable
internal fun DayChart(
    days: DayTrend,
    held: Int?,
    description: String,
    onRead: (day: Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val barColor = colors.dayBar
    val textColor = colors.onSurface
    val detailColor = colors.onSurfaceVariant
    val style = MaterialTheme.typography.chartLabel
    val measurer = rememberTextMeasurer()
    val dateFormat = shortDate()
    val labelHeight = with(LocalDensity.current) { style.lineHeight.toDp() }

    val grown = animatedLevel("trends-days", 1f)
    val restAlpha = animateFloatAsState(if (held == null) RestAlpha else FadedAlpha, label = "Other days")
    val strong by rememberUpdatedState(held ?: days.today)
    var width by remember { mutableIntStateOf(0) }

    Spacer(
        modifier
            .fillMaxWidth()
            .height(PlotHeight + LabelGap + labelHeight)
            .onSizeChanged { width = it.width }
            .semantics {
                contentDescription = description
                role = Role.Image
            }
            .holdToReadParts(
                partAt = { x -> (x / width * days.count).toInt().coerceIn(0, days.today) },
                onRead = onRead
            )
            .drawWithCache {
                val slot = size.width / days.count
                val bottom = PlotHeight.toPx()
                val highest = days.expenses[days.highest].takeIf { it > 0 } ?: 1.0
                val levels = FloatArray(days.expenses.size) {
                    maxOf((days.expenses[it] / highest).toFloat(), LowestBar)
                }
                val barWidth = minOf(BarWidth.toPx(), slot)
                val radius = barWidth / 2
                val lineWidth = LineWidth.toPx()
                val average = bottom - (days.average / highest).toFloat() * bottom - lineWidth / 2
                val dashes = PathEffect.dashPathEffect(floatArrayOf(Dash.toPx(), DashGap.toPx()))
                val averageColor = textColor.copy(alpha = AverageAlpha)
                val dotColor = detailColor.copy(alpha = DotAlpha)
                val labels = dayLabels(days, slot, measurer, style, dateFormat)
                val labelTop = bottom + LabelGap.toPx()

                onDrawBehind {
                    val level = grown()
                    clipRect(bottom = bottom) {
                        for (day in levels.indices) {
                            drawBar(
                                color = if (day == strong) barColor else barColor.copy(alpha = restAlpha.value),
                                left = slot * day + (slot - barWidth) / 2,
                                width = barWidth,
                                top = bottom - bottom * levels[day] * level,
                                bottom = bottom,
                                radius = radius
                            )
                        }
                    }
                    for (day in levels.size until days.count) {
                        val dot = DotRadius.toPx()
                        drawCircle(dotColor, dot, Offset(slot * day + slot / 2, bottom - dot))
                    }
                    if (days.average > 0) {
                        drawLine(
                            color = averageColor,
                            start = Offset(0f, average),
                            end = Offset(size.width, average),
                            strokeWidth = lineWidth,
                            pathEffect = dashes
                        )
                    }
                    labels.forEach { label ->
                        drawText(
                            textLayoutResult = label.text,
                            color = if (label.strong) textColor else detailColor,
                            topLeft = Offset(label.left, labelTop)
                        )
                    }
                }
            }
    )
}

private class DayLabel(val text: TextLayoutResult, val left: Float, val strong: Boolean)

/** Today, and the first and the last day of the month if there is room next to it. */
private fun CacheDrawScope.dayLabels(
    days: DayTrend,
    slot: Float,
    measurer: TextMeasurer,
    style: TextStyle,
    dateFormat: DateTimeFormatter,
): List<DayLabel> {
    val lastDay = days.count - 1
    val firstText = days.from.format(dateFormat)
    // The month of the first label counts for the others if it is the same one
    val lastText = if (days.to.month == days.from.month) {
        days.to.dayOfMonth.toString()
    } else {
        days.to.format(dateFormat)
    }
    val today = measurer.measure(
        text = when (days.today) {
            0 -> firstText
            lastDay -> lastText
            else -> days.date(days.today).dayOfMonth.toString()
        },
        style = style.copy(fontWeight = FontWeight.SemiBold)
    )
    val todayLeft = (slot * days.today + slot / 2 - today.size.width / 2f)
        .coerceAtMost(size.width - today.size.width)
        .coerceAtLeast(0f)
    val first = measurer.measure(firstText, style)
    val last = measurer.measure(lastText, style)
    val lastLeft = size.width - last.size.width
    val space = LabelSpace.toPx()
    return listOfNotNull(
        DayLabel(first, 0f, strong = false).takeIf { first.size.width + space <= todayLeft },
        DayLabel(today, todayLeft, strong = true),
        DayLabel(last, lastLeft, strong = false)
            .takeIf { todayLeft + today.size.width + space <= lastLeft }
    )
}
