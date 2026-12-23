package com.ivy.piechart

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.runtime.State
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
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
import androidx.compose.ui.util.lerp
import com.ivy.data.model.Category
import com.ivy.design.l0_system.toComposeColor
import com.ivy.design.system.userColor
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
private val SelectedGrow = 6.dp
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
    entrance: Animatable<Float, AnimationVector1D> = remember { Animatable(0f) },
    centerContent: @Composable () -> Unit = {}
) {
    // The system "remove animations" setting makes Compose jump to the end of these
    val isPreview = LocalInspectionMode.current
    val motion = MaterialTheme.motionScheme
    val enterSpec = motion.slowSpatialSpec<Float>()
    LaunchedEffect(entrance) {
        entrance.animateTo(1f, enterSpec)
    }
    // Where each slice was drawn last, so new data morphs from there
    val drawn = remember { LinkedHashMap<Any?, DrawnSlice>() }
    val morph = remember(slices) {
        drawn.toMap().let { from -> from to Animatable(if (from.isEmpty()) 1f else 0f) }
    }
    val (from, progress) = morph
    val morphSpec = motion.defaultSpatialSpec<Float>()
    LaunchedEffect(morph) {
        progress.animateTo(1f, morphSpec)
    }
    val current = slices.map { it.category?.id }
    val categories = slices.map { it.category } +
        from.filterKeys { it !in current }.values.map { it.category }
    val looks = categories.map { category ->
        key(category?.id) { sliceLook(category, selectedCategory) }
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
            var end = 0f
            val targets = ring.sweeps(amounts).map { sweep ->
                val start = end
                end += sweep.toFloat()
                start to sweep.toFloat()
            }
            val enter = if (isPreview) 1f else entrance.value.coerceIn(0f, 1f)
            val step = progress.value
            drawn.clear()
            categories.forEachIndexed { index, category ->
                val old = from[category?.id]
                // A new slice opens at its place and a removed one closes where it was
                val target = targets.getOrNull(index) ?: ((old?.start ?: 0f) to 0f)
                val start = lerp(old?.start ?: target.first, target.first, step)
                val sweep = lerp(old?.sweep ?: 0f, target.second, step).coerceAtLeast(0f)
                if (index < targets.size || step < 1f) {
                    drawn[category?.id] = DrawnSlice(category, start, sweep)
                }
                val (color, grow) = looks[index]
                val extra = SelectedGrow.toPx() * grow.value
                if (sweep >= FullCircle - 1) {
                    val width = ring.width + extra
                    val inset = (ring.width - extra) / 2
                    drawArc(
                        color = color.value,
                        startAngle = TopDegrees,
                        sweepAngle = sweep * enter,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - inset * 2, size.height - inset * 2),
                        style = Stroke(width)
                    )
                } else {
                    drawSlice(ring, start * enter, sweep * enter, color.value, extra)
                }
            }
        }

        centerContent()
    }
}

private class DrawnSlice(val category: Category?, val start: Float, val sweep: Float)

/** The color of a slice and how far it stands out. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun sliceLook(
    category: Category?,
    selected: SelectedCategory?
): Pair<State<Color>, State<Float>> {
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
    ) to animateFloatAsState(
        targetValue = if (selected != null && selected.category == category) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "Slice grow"
    )
}

@Composable
internal fun categoryColor(category: Category?): Color =
    userColor(category?.color?.value?.toComposeColor() ?: MaterialTheme.colorScheme.outline)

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
private fun DrawScope.drawSlice(
    ring: Ring,
    start: Float,
    sweep: Float,
    color: Color,
    grow: Float
) {
    val innerWidth = (sweep / HalfCircle * PI).toFloat() * ring.innerRadius - ring.gap
    if (innerWidth <= 0) return
    val corner = minOf(ring.maxCorner, innerWidth / 2 * MaxCornerPart)
    val side = ring.gap / 2 + corner
    val outer = ring.outerRadius + grow - corner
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
