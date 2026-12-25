package com.ivy.trends

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ivy.design.system.lineHeightOf
import com.ivy.design.system.rowDetail

/** What is written below a place of a chart, where [x] goes from 0 at its start to 1 at its end. */
@Immutable
internal data class AxisName(val x: Float, val text: String)

/**
 * The names below a chart. The [held] one is always there, and a name that it would touch is not.
 * They are drawn and not laid out, so nothing is measured again while a finger moves. [names] gets the
 * width between the [sides] and measures how much room a text needs.
 */
@Composable
internal fun ChartAxis(
    held: AxisName?,
    inset: Dp,
    names: (width: Float, roomOf: (String) -> Float) -> List<AxisName>,
    modifier: Modifier = Modifier,
    sides: Dp = 0.dp,
) {
    val color = MaterialTheme.colorScheme.onSurface
    val style = MaterialTheme.typography.rowDetail.copy(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        color = color.copy(alpha = NameAlpha)
    )
    val measurer = rememberTextMeasurer(cacheSize = MeasuredNames)
    val latestHeld by rememberUpdatedState(held)
    val lineHeight = with(LocalDensity.current) { lineHeightOf(style).toDp() }
    Spacer(
        modifier
            .fillMaxWidth()
            .height(lineHeight + 16.dp)
            .drawWithCache {
                val gap = MinGap.toPx()
                val width = size.width - 2 * sides.toPx()

                fun place(name: AxisName, text: TextLayoutResult): PlacedName {
                    val room = text.size.width.toFloat()
                    val center = sides.toPx() + name.x * width
                    val last = (size.width - inset.toPx() - room).coerceAtLeast(inset.toPx())
                    return PlacedName(text, start = (center - room / 2).coerceIn(inset.toPx(), last), room = room)
                }

                val placed = names(width) { measurer.measure(it, style).size.width + gap }
                    .map { place(it, measurer.measure(it.text, style)) }
                val heldStyle = style.copy(color = color, fontWeight = FontWeight.SemiBold)
                onDrawBehind {
                    val top = 2.dp.toPx()
                    val heldName = latestHeld?.let { place(it, measurer.measure(it.text, heldStyle)) }
                    val others = placed.filter { heldName == null || !it.touches(heldName, gap) }
                    (others + listOfNotNull(heldName)).forEach {
                        val isRtl = layoutDirection == LayoutDirection.Rtl
                        val x = if (isRtl) size.width - it.start - it.room else it.start
                        drawText(it.text, topLeft = Offset(x, top))
                    }
                }
            }
    )
}

private class PlacedName(val text: TextLayoutResult, val start: Float, val room: Float) {
    fun touches(other: PlacedName, gap: Float): Boolean =
        start < other.start + other.room + gap && other.start < start + room + gap
}

/** The names are on the fill of the chart, so they take a part of its color. */
private const val NameAlpha = 0.72f
private const val MeasuredNames = 32
private val MinGap = 6.dp
