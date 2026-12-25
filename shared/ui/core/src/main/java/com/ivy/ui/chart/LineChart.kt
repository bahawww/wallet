package com.ivy.ui.chart

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.node.Ref
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ivy.ui.motion.MovementEasing
import com.ivy.ui.motion.holdToRead
import com.ivy.ui.motion.movement
import kotlinx.collections.immutable.ImmutableList

/** [x] goes from the start of the chart (0) to its end (1), [height] from the lowest place (0) to the highest (1). */
@Immutable
data class ChartPoint(val x: Float, val height: Float)

/** With more than one line, a point with the same index is the same day or month on each of them. */
@Immutable
data class ChartLine(val points: ImmutableList<ChartPoint>, val color: Color)

/** The dotted line of what is usual. */
@Immutable
data class DottedLine(val points: ImmutableList<ChartPoint>, val color: Color)

/** The area from the first line down. After the last point it goes on to [endHeight], or level when that is null. */
@Immutable
data class ChartFill(val color: Color, val endHeight: Float? = null)

/** The place that the lines have. [sides] is kept free at the start and the end, but the fill covers it. */
@Immutable
data class ChartPlot(val height: Dp, val top: Dp, val bottom: Dp, val sides: Dp = 0.dp)

/**
 * The chart of the app: smooth lines that can be read by holding a finger on them. [selected] is the
 * point with the dot, and the lines are pale after it. [onRead] gets the place of the finger from 0 to
 * 1, and null when it is lifted. What is [below] the plot, like the names of the months, is on the fill.
 */
@Composable
fun LineChart(
    lines: ImmutableList<ChartLine>,
    selected: Int,
    plot: ChartPlot,
    ring: Color,
    drawing: ChartDrawing,
    onRead: (x: Float?) -> Unit,
    modifier: Modifier = Modifier,
    dotted: DottedLine? = null,
    fill: ChartFill? = null,
    below: @Composable () -> Unit = {},
) {
    var held by remember { mutableStateOf(false) }
    var width by remember { mutableIntStateOf(1) }
    val latestOnRead by rememberUpdatedState(onRead)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    // The dot follows the finger along the line, and it has a longer way back to today
    val place = animateFloatAsState(
        targetValue = selected.toFloat(),
        animationSpec = movement(if (held) FollowMillis else ReturnMillis),
        label = "place"
    )
    val dotScale = animateFloatAsState(
        targetValue = if (held) HeldDotScale else 1f,
        animationSpec = movement(DotMillis),
        label = "dot"
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .drawWithCache {
                val chart = ChartShapes(this, lines, dotted, fill, plot)
                onDrawBehind {
                    val draw = { drawChart(chart, place.value, dotScale.value, drawing, ring) }
                    if (rtl) scale(scaleX = -1f, scaleY = 1f) { draw() } else draw()
                }
            }
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(plot.height)
                .onSizeChanged { width = it.width.coerceAtLeast(1) }
                .holdToRead { x ->
                    held = x != null
                    if (held) drawing.finish()
                    latestOnRead(x?.let { ((if (rtl) width - it else it) / width).coerceIn(0f, 1f) })
                }
        )
        below()
    }
}

/** The lines are drawn from their start to their end once, not on every return to the chart. */
@Stable
class ChartDrawing internal constructor(done: Boolean) {
    private val progress = Animatable(if (done) 1f else 0f)
    private var finished by mutableStateOf(done)

    /** How much of the lines is there. */
    internal val lines: Float
        get() = if (finished) 1f else DrawEasing.transform((progress.value * PlayMillis / LineMillis).coerceAtMost(1f))

    /** The dot comes just before the lines arrive. */
    internal val dot: Float
        get() {
            if (finished) return 1f
            val since = progress.value * PlayMillis - (PlayMillis - DotMillis)
            return MovementEasing.transform((since / DotMillis).coerceIn(0f, 1f))
        }

    /** Shows all of it at once, because somebody reads it. */
    internal fun finish() {
        finished = true
    }

    internal suspend fun play() {
        if (finished) return
        progress.animateTo(1f, tween(PlayMillis, easing = LinearEasing))
        finished = true
    }
}

private val DrawnCharts = mutableSetOf<String>()

/**
 * Plays when [chart] is shown for the first time since the start of the app and when [version] changes.
 * The version is null as long as there is nothing to draw.
 */
@Composable
fun rememberChartDrawing(chart: String, version: Any?): ChartDrawing {
    val still = LocalInspectionMode.current
    val drawn = remember { Ref<Any>() }
    // Decided before the first frame, which would show the whole line otherwise
    val drawing = remember(version) {
        val isOther = drawn.value != null && drawn.value != version
        ChartDrawing(done = still || chart in DrawnCharts && !isOther)
    }
    LaunchedEffect(drawing) {
        if (still || version == null) return@LaunchedEffect
        drawn.value = version
        DrawnCharts.add(chart)
        drawing.play()
    }
    return drawing
}

/** What stays the same while the chart is read. */
private class ChartShapes(
    scope: CacheDrawScope,
    lines: List<ChartLine>,
    dotted: DottedLine?,
    fill: ChartFill?,
    plot: ChartPlot,
) {
    private val top = with(scope) { plot.top.toPx() }
    private val room = with(scope) { (plot.height - plot.top - plot.bottom).toPx() }
    private val sides = with(scope) { plot.sides.toPx() }
    private val size = scope.size

    val lines: List<LineShape> = lines.mapIndexed { index, line ->
        LineShape(line.points.map(::place), line.color, end = fill?.takeIf { index == 0 }?.let(::endOf))
    }
    val dotted: Path? = dotted?.let { line -> smoothLine(line.points.map(::place)) }
    val dottedColor: Color = dotted?.color ?: Color.Unspecified
    val fill: Path? = this.lines.firstOrNull()?.takeIf { fill != null }?.let { line ->
        smoothLine(line.all, line.slopes).apply {
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
    }
    val fillColor: Color = fill?.color ?: Color.Unspecified
    val stroke = with(scope) { Stroke(LineWidth.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round) }
    val dots = with(scope) {
        Stroke(
            width = DottedWidth.toPx(),
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.1f, DottedGap.toPx()))
        )
    }

    private fun place(point: ChartPoint) = Offset(
        x = sides + point.x * (size.width - 2 * sides),
        y = top + (1f - point.height) * room
    )

    private fun endOf(fill: ChartFill): (Offset) -> Offset = { last ->
        Offset(size.width, fill.endHeight?.let { top + (1f - it) * room } ?: last.y)
    }
}

/** One line. It starts at the edge of the chart, also when its first point has a distance to it. */
private class LineShape(points: List<Offset>, val color: Color, end: ((Offset) -> Offset)?) {
    private val before = if (points.isNotEmpty() && points.first().x > 0f) 1 else 0
    private val last = points.lastIndex + before

    /** The points, and those at the two edges of the chart that only the fill needs. */
    val all: List<Offset> = buildList {
        if (before == 1) add(Offset(0f, points.first().y))
        addAll(points)
        val edge = points.lastOrNull()?.let { end?.invoke(it) }
        if (edge != null && edge.x > points.last().x) add(edge)
    }
    val slopes: List<Float> = smoothSlopes(all)
    val path: Path = smoothLine(all, slopes, until = last)
    private val measure = PathMeasure().apply { setPath(path, forceClosed = false) }
    private val part = Path()

    fun isAtEnd(place: Float): Boolean = place + before >= last

    fun at(place: Float): Offset = placeOnLine(all, slopes, (place + before).coerceIn(0f, last.toFloat()))

    fun upTo(progress: Float): Path {
        if (progress >= 1f) return path
        part.reset()
        measure.getSegment(0f, measure.length * progress, part, startWithMoveTo = true)
        return part
    }
}

private fun DrawScope.drawChart(
    chart: ChartShapes,
    place: Float,
    dotScale: Float,
    drawing: ChartDrawing,
    ring: Color,
) {
    chart.fill?.let { drawPath(it, chart.fillColor) }
    chart.dotted?.let { drawPath(it, chart.dottedColor, style = chart.dots) }
    // The first line is the most important one, so it is on top
    val lines = chart.lines.filter { it.all.isNotEmpty() }.asReversed()
    lines.forEach { line ->
        val shown = line.upTo(drawing.lines)
        if (line.isAtEnd(place)) {
            drawPath(shown, line.color, style = chart.stroke)
        } else {
            drawPath(shown, line.color, alpha = AfterPlaceAlpha, style = chart.stroke)
            val beyond = LineWidth.toPx()
            clipRect(left = -beyond, top = -beyond, right = line.at(place).x, bottom = size.height + beyond) {
                drawPath(shown, line.color, style = chart.stroke)
            }
        }
    }
    val dot = drawing.dot
    if (dot == 0f) return
    lines.forEach { line ->
        val radius = DotRadius.toPx() * dotScale * dot
        // The whole dot stays on the display on the first day
        val center = line.at(place).let { it.copy(x = it.x.coerceIn(DotRadius.toPx(), size.width - DotRadius.toPx())) }
        drawCircle(ring, radius = radius + RingWidth.toPx() * dotScale * dot, center = center, alpha = dot)
        drawCircle(line.color, radius = radius, center = center, alpha = dot)
    }
}

private val LineWidth = 3.5.dp
private val DottedWidth = 2.2.dp
private val DottedGap = 7.dp
private val DotRadius = 6.75.dp
private val RingWidth = 3.25.dp
private const val AfterPlaceAlpha = 0.24f
private const val HeldDotScale = 1.2f

private const val FollowMillis = 140
private const val ReturnMillis = 320
private const val LineMillis = 1000
private const val DotMillis = 300
private const val PlayMillis = 1150
private val DrawEasing = CubicBezierEasing(0.45f, 0f, 0.15f, 1f)
