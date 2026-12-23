package com.ivy.piechart

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.ivy.data.model.Category
import com.ivy.design.l0_system.toComposeColor
import kotlinx.collections.immutable.ImmutableList
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2

private val DonutMaxSize = 280.dp
private val RingWidth = 32.dp
private val SliceGap = 4.dp
private val SliceCorner = 6.dp
private val MinSliceWidth = 4.dp
private val TouchSlop = 12.dp
private const val UnselectedAlpha = 0.24f
private const val EnterMillis = 450
private const val TopDegrees = -90f
private const val HalfCircle = 180.0
private const val FullCircle = 360.0

/** The parts of a total as a ring. The largest slice starts at the top and the rest go clockwise. */
@Composable
fun PieChart(
    slices: ImmutableList<CategoryAmount>,
    selectedCategory: SelectedCategory?,
    description: String,
    onSliceClick: (Category?) -> Unit,
    modifier: Modifier = Modifier,
    centerContent: @Composable () -> Unit = {}
) {
    // The system "remove animations" setting makes Compose jump to the end of this
    val isPreview = LocalInspectionMode.current
    val enter = remember { Animatable(if (isPreview) 1f else 0f) }
    LaunchedEffect(Unit) {
        enter.animateTo(1f, tween(durationMillis = EnterMillis, easing = FastOutSlowInEasing))
    }
    val colors = slices.map { slice ->
        key(slice.category?.id) { sliceColor(slice.category, selectedCategory) }
    }
    val amounts = remember(slices) { slices.map { it.amount } }
    val latestOnClick by rememberUpdatedState(onSliceClick)

    Box(
        modifier = modifier
            .widthIn(max = DonutMaxSize)
            .fillMaxWidth()
            .aspectRatio(1f),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .semantics { contentDescription = description }
                .pointerInput(slices) {
                    detectTapGestures { tap ->
                        val ring = Ring(size.width / 2f, this)
                        ring.sliceAt(tap, amounts)?.let { latestOnClick(slices[it].category) }
                    }
                }
        ) {
            val ring = Ring(size.width / 2f, this)
            if (amounts.size == 1) {
                drawArc(
                    color = colors.first(),
                    startAngle = TopDegrees,
                    sweepAngle = FullCircle.toFloat() * enter.value,
                    useCenter = false,
                    topLeft = Offset(ring.width / 2, ring.width / 2),
                    size = size.copy(size.width - ring.width, size.height - ring.width),
                    style = Stroke(ring.width)
                )
            } else {
                var start = 0f
                ring.sweeps(amounts).forEachIndexed { index, fullSweep ->
                    val sweep = fullSweep.toFloat() * enter.value
                    drawSlice(ring, start, sweep, colors[index])
                    start += sweep
                }
            }
        }

        centerContent()
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun sliceColor(category: Category?, selected: SelectedCategory?): Color {
    val color = categoryColor(category)
    // Opaque, because a slice is drawn as a fill and an outline that overlap
    val target = if (selected == null || selected.category == category) {
        color
    } else {
        color.copy(alpha = UnselectedAlpha).compositeOver(MaterialTheme.colorScheme.surface)
    }
    return animateColorAsState(
        targetValue = target,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "Slice color"
    ).value
}

@Composable
internal fun categoryColor(category: Category?): Color =
    category?.color?.value?.toComposeColor() ?: MaterialTheme.colorScheme.outline

private class Ring(val outerRadius: Float, density: Density) {
    val width = with(density) { RingWidth.toPx() }
    val gap = with(density) { SliceGap.toPx() }
    val maxCorner = with(density) { SliceCorner.toPx() }
    val innerRadius = outerRadius - width
    private val minSlice = with(density) { MinSliceWidth.toPx() }
    private val touchSlop = with(density) { TouchSlop.toPx() }

    fun sweeps(amounts: List<Double>): List<Double> =
        sliceSweeps(amounts, minSweep = ((gap + minSlice) / innerRadius).toDegrees())

    fun sliceAt(tap: Offset, amounts: List<Double>): Int? {
        val fromCenter = tap - Offset(outerRadius, outerRadius)
        if (fromCenter.getDistance() !in innerRadius - touchSlop..outerRadius + touchSlop) return null
        val degrees = atan2(fromCenter.y, fromCenter.x).toDegrees() - TopDegrees
        return sliceAt((degrees + FullCircle) % FullCircle, sweeps(amounts))
    }
}

/**
 * A slice with parallel sides, so the gap is equally wide along the ring. The round corners come
 * from an outline with round joins around a smaller shape.
 */
private fun DrawScope.drawSlice(ring: Ring, start: Float, sweep: Float, color: Color) {
    val innerWidth = (sweep / HalfCircle * PI).toFloat() * ring.innerRadius - ring.gap
    if (innerWidth <= 0) return
    val corner = minOf(ring.maxCorner, innerWidth / 2 * MaxCornerPart)
    val side = ring.gap / 2 + corner
    val outer = ring.outerRadius - corner
    val inner = ring.innerRadius + corner
    val outerInset = asin(side / outer).toDegrees().toFloat()
    val innerInset = asin(side / inner).toDegrees().toFloat()
    val end = TopDegrees + start + sweep
    val path = Path().apply {
        arcTo(
            rect = Rect(center, outer),
            startAngleDegrees = TopDegrees + start + outerInset,
            sweepAngleDegrees = sweep - 2 * outerInset,
            forceMoveTo = true
        )
        arcTo(
            rect = Rect(center, inner),
            startAngleDegrees = end - innerInset,
            sweepAngleDegrees = -(sweep - 2 * innerInset),
            forceMoveTo = false
        )
        close()
    }
    drawPath(path, color)
    drawPath(path, color, style = Stroke(width = corner * 2, join = StrokeJoin.Round))
}

// Below 1, so the inner side of the narrowest slice does not collapse to a point
private const val MaxCornerPart = 0.9f

private fun Float.toDegrees(): Double = this * HalfCircle / PI
