package com.ivy.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList

/** [share] is the part of the whole, from 0 to 1. The [key] says which part it is after a change. */
@Immutable
data class StripPart(val key: String, val share: Float, val color: Color)

/** How a total is divided. The parts move when their shares change. */
@Composable
fun PartsStrip(parts: ImmutableList<StripPart>, modifier: Modifier = Modifier) {
    var from by remember { mutableStateOf<List<StripPart>>(parts) }
    var to by remember { mutableStateOf<List<StripPart>>(parts) }
    val progress = remember { Animatable(1f) }
    val spec = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(parts) {
        if (parts.toList() != to.toList()) {
            val shown = partsBetween(from, to, progress.value)
            progress.snapTo(0f)
            from = shown
            to = parts
            progress.animateTo(1f, spec)
        }
    }
    Spacer(
        modifier
            .fillMaxWidth()
            .height(StripHeight)
            .drawBehind {
                val shown = partsBetween(from, to, progress.value)
                val gap = StripGap.toPx()
                // A part that comes or goes brings its gap with it
                val gaps = shown.map { gap * (it.share / FullGapShare).coerceAtMost(1f) }
                val room = size.width + gap - gaps.sum()
                val inner = CornerRadius(3.dp.toPx())
                val outer = CornerRadius(size.height / 2)
                var start = 0f
                shown.forEachIndexed { index, part ->
                    val width = part.share * room
                    val isFirst = index == shown.indexOfFirst { it.share > 0f }
                    val isLast = index == shown.indexOfLast { it.share > 0f }
                    val left = if (layoutDirection == LayoutDirection.Rtl) size.width - start - width else start
                    val opensLeft = if (layoutDirection == LayoutDirection.Rtl) isLast else isFirst
                    val opensRight = if (layoutDirection == LayoutDirection.Rtl) isFirst else isLast
                    if (width > 0f) {
                        val shape = Path().apply {
                            addRoundRect(
                                RoundRect(
                                    rect = Rect(left, 0f, left + width, size.height),
                                    topLeft = if (opensLeft) outer else inner,
                                    topRight = if (opensRight) outer else inner,
                                    bottomRight = if (opensRight) outer else inner,
                                    bottomLeft = if (opensLeft) outer else inner
                                )
                            )
                        }
                        drawPath(shape, part.color)
                    }
                    start += width + gaps[index]
                }
            }
    )
}

/**
 * Shares that add up to 1. A part that would be too small to see gets a [minimum], which the others
 * give up. Amounts that are not positive have no part.
 */
fun visibleShares(amounts: List<Double>, minimum: Float = 0.03f): List<Float> {
    val total = amounts.filter { it > 0 }.sum()
    if (total <= 0) return amounts.map { 0f }
    val raised = amounts.map { if (it > 0) (it / total).toFloat().coerceAtLeast(minimum) else 0f }
    val sum = raised.sum()
    return raised.map { it / sum }
}

/** A new part grows from nothing. One that is gone shrinks at the end of the strip. */
internal fun partsBetween(from: List<StripPart>, to: List<StripPart>, progress: Float): List<StripPart> {
    if (progress == 1f) return to
    val old = from.associateBy { it.key }
    val moved = to.map { part ->
        val start = old[part.key]?.share ?: 0f
        part.copy(share = (start + (part.share - start) * progress).coerceAtLeast(0f))
    }
    val kept = to.mapTo(mutableSetOf()) { it.key }
    val gone = from
        .filter { it.key !in kept }
        .map { it.copy(share = (it.share * (1f - progress)).coerceAtLeast(0f)) }
        .filter { it.share > 0f }
    return moved + gone
}

private val StripHeight = 12.dp
private val StripGap = 3.dp
private const val FullGapShare = 0.02f
