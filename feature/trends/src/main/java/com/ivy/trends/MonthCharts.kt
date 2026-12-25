package com.ivy.trends

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.ivy.design.system.divider
import com.ivy.legacy.ui.component.transaction.Minus
import com.ivy.legacy.utils.shortenAmount
import com.ivy.ui.R
import com.ivy.ui.motion.animatedLevel
import kotlinx.collections.immutable.ImmutableList
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.ceil

private val PlotHeight = 148.dp

/** The column of the selected month starts above the plot. */
private val ColumnRoom = 8.dp
private val ColumnRadius = 10.dp
private val MinColumnWidth = 8.dp
private val LabelGap = 6.dp
private val LabelSpace = 8.dp
private val AmountsWidth = 40.dp
private val AmountsGap = 8.dp
private val GridWidth = 1.dp
private val LineWidth = 2.dp
private val DotRadius = 6.dp
private val HaloRadius = 11.dp
private val MaxBarWidth = 12.dp
private val MaxBarGap = 2.dp
private val BarRadius = 4.dp
private const val BarPart = 0.32f
private const val BarGapPart = 0.08f
private const val ZeroAlpha = 0.22f
private const val AreaAlpha = 0.24f

/** The line gets to the dot in this part of its way. */
private const val LineOfGrowth = 0.8f

/** The total balance at the end of every month. */
@Composable
internal fun BalanceChart(
    chart: TrendsContent.Chart,
    selected: Int,
    description: String,
    onSelect: (month: Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val months = chart.months
    val scale = chart.balanceScale
    val color = MaterialTheme.colorScheme.primary
    val grown = animatedLevel("trends-balance-${months.size}", 1f)
    MonthChart(
        modifier = modifier,
        chart = chart,
        scale = scale,
        showAmounts = !chart.hideBalance,
        selected = selected,
        description = description,
        onSelect = onSelect
    ) { plot ->
        val levels = FloatArray(months.size) { plot.y(scale.part(months[it].balance)) }
        val zero = plot.y(scale.part(0.0))
        val line = Path().apply {
            moveTo(plot.x(0f), levels.first())
            for (month in 1..levels.lastIndex) lineTo(plot.x(month.toFloat()), levels[month])
        }
        val area = Path().apply {
            addPath(line)
            lineTo(plot.x(levels.lastIndex.toFloat()), zero)
            lineTo(plot.x(0f), zero)
            close()
        }
        val fill = areaBrush(top = minOf(levels.min(), zero), zero = zero, bottom = maxOf(levels.max(), zero))
        val stroke = Stroke(LineWidth.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val halo = color.copy(alpha = AreaAlpha)

        return@MonthChart { position ->
            val level = grown()
            clipRect(right = plot.width * (level / LineOfGrowth).coerceAtMost(1f)) {
                fill?.let { drawPath(area, it) }
                drawPath(line, color, style = stroke)
            }
            val dotLevel = ((level - LineOfGrowth) / (1 - LineOfGrowth)).coerceAtLeast(0f)
            if (dotLevel > 0f) {
                val month = position.toInt().coerceIn(0, levels.lastIndex)
                val next = (month + 1).coerceAtMost(levels.lastIndex)
                val center = Offset(plot.x(position), lerp(levels[month], levels[next], position - month))
                drawCircle(halo, HaloRadius.toPx() * dotLevel, center)
                drawCircle(color, DotRadius.toPx() * dotLevel, center)
            }
        }
    }
}

/** Fades towards zero from both sides. Null if everything is zero. */
@Composable
private fun rememberAreaColors() = MaterialTheme.colorScheme.primary.copy(alpha = AreaAlpha)

/** Income and expenses of every month next to each other. */
@Composable
internal fun FlowChart(
    chart: TrendsContent.Chart,
    selected: Int,
    description: String,
    onSelect: (month: Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
}
