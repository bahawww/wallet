package com.ivy.ui.kit.benda

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em
import com.ivy.ui.kit.linearSp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * One sheet of the trend block. Indexes run 0 until [n] (days or months); values exist for [first]..[last]; [rest] is the point shown at rest.
 * [lines]: one list = one ink line, or the bars; two lists = the first in on4 behind, the second in ink.
 * [topRows]: grid row of the highest value. Large = font scale > 1.4.
 *   per day, spending: 4 (large 5). balance: 6 (large 7). difference: always 7.
 */
@Immutable
class TrendSheet(
    val bars: Boolean, val n: Int, val last: Int, val rest: Int, val lines: List<List<Double>>, val topRows: Int,
    val axis: List<Pair<Int, String>>, val dayName: (Int) -> String, val describe: String,
    val first: Int = 0,
    val average: Double? = null,          // bars: flat dashed line
    val usual: List<Double>? = null,      // "Biasanya": dashed curve over all n
    val peakText: String? = null,         // short amount above the highest point of a single line / the bars
    val tags: ((Int) -> List<Pair<String, String>>)? = null, // name and short amount at the right end, one per tagged line; -1 = rest
    val tagUsual: Boolean = false,        // the tag belongs to [usual], not to [lines]
)

const val TREND_DRAW_MS = 1100
private const val PX = 22f
internal const val BASE = 13 * GRID - .5f
private val DrawEase = CubicBezierEasing(.45f, 0f, .15f, 1f)

/**
 * Chart on a SpiralPaper page: bars (Per hari) or lines. Fills 262 dp.
 * [hold] = index under the finger, -1 at rest. [holdFade] 0..1 = hold look (160 ms). [draw] = ms since the first draw (0..TREND_DRAW_MS), MAX = done.
 */
@Composable
fun DailyBars(
    sheet: TrendSheet, ink: PaperInk, text: TextStyle, modifier: Modifier = Modifier,
    hold: () -> Int = { -1 }, holdFade: () -> Float = { 0f }, draw: () -> Float = { Float.MAX_VALUE }, hideAmounts: Boolean = false,
    measurer: TextMeasurer = rememberTextMeasurer(48),
) {
    val clock = if (LocalInspectionMode.current) AtRest else draw
    val small = text.copy(fontSize = LocalDensity.current.linearSp(12.5f), letterSpacing = (-.0192f).em, fontWeight = FontWeight.Medium, fontFeatureSettings = TNUM, color = ink.on2)
    Spacer(modifier.fillMaxSize().semantics { contentDescription = sheet.describe }.drawWithCache {
        val w = size.width / density
        val k = fontScale; val big = k > 1.4f
        fun mm(s: String, st: TextStyle = small) = measurer.measure(s, st, maxLines = 1, softWrap = false)
        val strong = small.copy(color = ink.on, fontWeight = FontWeight.SemiBold)
        val step = (w - 2 * PX) / max(1, sheet.n - 1)
        fun x(i: Int) = PX + i * step
        val all = sheet.lines.flatten() + listOfNotNull(sheet.usual?.lastOrNull())
        val hi = max(1.0, all.maxOrNull() ?: 0.0); val lo = if (sheet.bars) 0.0 else min(0.0, all.minOrNull() ?: 0.0)
        val top = sheet.topRows * GRID - .5f
        fun y(v: Double) = BASE - ((v - lo) / (hi - lo)).toFloat() * (BASE - top)
        val ys = sheet.lines.map { l -> FloatArray(l.size) { y(l[it]) } }
        val any = sheet.last >= sheet.first

        // bars: width = half a step, 1.5 to 7 dp, round ends
        val bw = max(1.5f, min(7f, step * .5f)); val bh = bw / 2
        fun barTop(i: Int) = min(BASE - bh - .1f, ys[0][i] + bh)
        val bars = Path().also { p -> if (sheet.bars && any) for (i in sheet.first..sheet.last) if (ys[0][i] <= BASE - .5f) { p.moveTo(x(i), BASE - bh); p.lineTo(x(i), barTop(i)) } }
        val curves = if (sheet.bars || !any) emptyList() else ys.map { a -> smooth((sheet.first..sheet.last).map { Offset(x(it), a[it]) }) }
        val measures = curves.map { PathMeasure().apply { setPath(it, false) } }
        val dash = Stroke(1.5f, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 5f)))
        val dashed = when {
            sheet.average != null && sheet.last > 0 && sheet.average > 0 -> Path().apply { moveTo(x(0), y(sheet.average)); lineTo(x(sheet.n - 1), y(sheet.average)) }
            sheet.usual != null -> smooth(sheet.usual.mapIndexed { i, v -> Offset(x(i), y(v)) })
            else -> null
        }
        val barStroke = Stroke(bw, cap = StrokeCap.Round); val lineStroke = Stroke(2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val seg = Path()

        // axis names: kept from the right, one that would touch its neighbour is dropped
        val axisY = 246.6f - 6.25f * k
        class Lab(val t: androidx.compose.ui.text.TextLayoutResult, val x: Float, val half: Float)
        val labs = ArrayList<Lab>()
        var right = 1e9f
        for ((i, s) in sheet.axis.asReversed()) { val t = mm(s); val h = t.size.width / density / 2; val cx = x(i).coerceIn(8 + h, max(8 + h, w - 8 - h)); if (cx + h + 7 <= right) { labs += Lab(t, cx, h); right = cx - h } }
        val names = arrayOfNulls<androidx.compose.ui.text.TextLayoutResult>(sheet.n)
        fun name(i: Int) = names[i] ?: mm(sheet.dayName(i), strong).also { names[i] = it }

        // peak amount: above the highest point; beside it when that is the resting dot of a line
        val pi = if (sheet.peakText == null || !any) -1 else (sheet.first..sheet.last).maxByOrNull { sheet.lines[0][it] * (1 + it * 1e-12) } ?: -1
        val pk = if (pi >= 0 && sheet.lines[0][pi] > 0) mm(sheet.peakText!!) else null
        val pkh = (pk?.size?.width ?: 0) / density / 2
        val pkx = if (pk == null) 0f else (x(pi) + if (!sheet.bars && pi == sheet.rest) (if (x(pi) > 2 * pkh + 20) -12 - pkh else 12 + pkh) else 0f).coerceIn(8 + pkh, w - 8 - pkh)
        val pky = if (pk == null) 0f else ys[0][pi] - if (big) GRID * .8f else GRID / 2

        // tags at the right end, moved up or down until they touch no line and no other tag
        fun tagText(q: Int, i: Int) = sheet.tags!!(i)[q].let { (name, v) -> buildAnnotatedString {
            val second = sheet.tagUsual || (sheet.lines.size > 1 && q == 0)
            withStyle(SpanStyle(if (second) ink.on2 else ink.on, fontWeight = FontWeight.SemiBold)) { append(name) }
            append(" "); if (!hideAmounts) withStyle(SpanStyle(ink.on2)) { append(v) }
        } }
        val tagY = if (sheet.tags == null || !any && !sheet.tagUsual) emptyList() else {
            val ends = if (sheet.tagUsual) listOf(y(sheet.usual!!.last())) else ys.map { it[sheet.last] }
            val lines = ys.map { a -> (sheet.first..sheet.last).map { Offset(x(it), a[it]) } } + (if (sheet.tagUsual) listOf(sheet.usual!!.mapIndexed { i, v -> Offset(x(i), y(v)) }) else emptyList())
            placeTags(w, k, if (sheet.tagUsual) 28f else 74f, lines, sheet.tags.invoke(-1).mapIndexed { q, (a, b) -> Tag((a.length + b.length + 1) * 6.9f * k, ends[q], if (ends.size < 2 || ends[q] < ends[1 - q]) -1 else if (q == 0 && ends[0] == ends[1]) 1 else if (ends[q] == ends[1 - q]) -1 else 1) })
        }

        onDrawBehind {
            val ms = clock(); val hf = holdFade(); val at = hold(); val i = if (at in sheet.first..sheet.last) at else sheet.rest
            val late = ((ms - 850f) / 250f).coerceIn(0f, 1f)
            dpSpace {
                if (lo < 0) drawLine(ink.on4, Offset(PX, y(0.0)), Offset(w - PX, y(0.0)), 1f)
                dashed?.let { drawPath(it, ink.on4, style = dash) }
                if (any && sheet.bars) {
                    val g = PaperEase.transform(((ms - 100f) / 560f).coerceIn(0f, 1f))
                    if (g >= 1f) {
                        drawPath(bars, ink.on, alpha = 1f - .72f * hf, style = barStroke)
                        if (hf > 0f && ys[0][i] <= BASE - .5f) drawLine(ink.on, Offset(x(i), BASE - bh), Offset(x(i), barTop(i)), bw, StrokeCap.Round)
                    } else withTransform({ scale(1f, g, Offset(0f, BASE)) }) { drawPath(bars, ink.on, style = barStroke) }
                } else if (any) {
                    val g = DrawEase.transform(((ms - 120f) / 900f).coerceIn(0f, 1f))
                    curves.forEachIndexed { q, c ->
                        val col = if (curves.size > 1 && q == 0) ink.on4 else ink.on
                        if (g >= 1f) drawPath(c, col, style = lineStroke)
                        else { seg.reset(); measures[q].getSegment(0f, measures[q].length * g, seg, true); drawPath(seg, col, style = lineStroke) }
                    }
                    if (hf > 0f) drawLine(ink.on, Offset(x(i), HoldTop), Offset(x(i), BASE + 8), 1f, StrokeCap.Round, alpha = .5f * hf)
                    ys.forEachIndexed { q, a -> val o = Offset(x(i), a[i]); drawCircle(ink.paper, 8f, o, late); drawCircle(if (ys.size > 1 && q == 0) ink.on4 else ink.on, 5f, o, late) }
                }
            }
            if (late > 0f) {
                val c = drawContext.canvas // coloured spans ignore the alpha of drawText, so fade a layer
                if (late < 1f) c.saveLayer(Rect(0f, 0f, size.width, size.height), Paint().apply { alpha = late })
                tagY.forEachIndexed { q, ty -> textMid(mm2(measurer, tagText(q, if (sheet.tagUsual) -1 else at), small), w - PX, ty, 1f) }
                if (late < 1f) c.restore()
            }
            if (pk != null && !hideAmounts && !(at >= 0 && abs(x(i) - pkx) < pkh + 3)) textMid(pk, pkx, pky, alpha = late)
            if (any) {
                val t = name(i); val h = t.size.width / density / 2; val cx = x(i).coerceIn(8 + h, max(8 + h, w - 8 - h))
                for (l in labs) if (abs(l.x - cx) >= h + l.half + 7) textMid(l.t, l.x, axisY)
                textMid(t, cx, axisY)
            } else for (l in labs) textMid(l.t, l.x, axisY)
        }
    })
}
private fun mm2(m: TextMeasurer, s: androidx.compose.ui.text.AnnotatedString, st: TextStyle) = m.measure(s, st, maxLines = 1, softWrap = false)

/** Index under the finger: [fraction] 0..1 of the sheet width. */
fun TrendSheet.indexAt(fraction: Float, widthDp: Float): Int =
    Math.round((fraction * widthDp - PX) / (widthDp - 2 * PX) * (n - 1)).coerceIn(first, max(first, last))

internal class Tag(val width: Float, val end: Float, val dir: Int)

/** The line of a hold starts at one height on every sheet, wherever its highest value is. */
private const val HoldTop = 3 * GRID - 14.5f

/** Y centre of each tag. Tries dir, then the other side, in 4 dp steps, first keeping the order of the lines. */
internal fun placeTags(w: Float, k: Float, top: Float, lines: List<List<Offset>>, tags: List<Tag>): List<Float> {
    val h = 8 * k; val r = w - PX; val used = ArrayList<Float>()
    fun at(g: List<Offset>, x: Float): Float? { for (i in 1 until g.size) if (x <= g[i].x && x >= g[i - 1].x) return g[i - 1].y + (g[i].y - g[i - 1].y) * (x - g[i - 1].x) / (g[i].x - g[i - 1].x); return null }
    tags.forEachIndexed { q, t ->
        val other = tags.getOrNull(1 - q)?.end
        fun free(y: Float, strict: Boolean): Boolean {
            if (y - h < top || y + h > BASE + 10 || used.any { abs(it - y) < 2 * h } || strict && other != null && (y - other) * (t.end - other) < 0) return false
            var x = r - t.width
            while (x <= r) { for (g in lines) { val l = at(g, x); if (l != null && abs(l - y) < h + 3) return false }; x += 4 }
            return true
        }
        var y: Float? = null
        for (strict in listOf(true, false)) { var d = 0; while (d < 140 && y == null) { for (s in intArrayOf(t.dir, -t.dir)) { val c = t.end + s * (h + 8 + d); if (y == null && free(c, strict)) y = c }; d += 4 } }
        used += y ?: max(top + h, t.end - h - 8)
    }
    return used
}

/** Monotone curve: never overshoots a value. */
internal fun smooth(p: List<Offset>): Path = Path().apply {
    if (p.isEmpty()) return@apply
    moveTo(p[0].x, p[0].y); if (p.size < 2) return@apply
    val s = FloatArray(p.size - 1) { (p[it + 1].y - p[it].y) / (p[it + 1].x - p[it].x) }
    val m = FloatArray(p.size) { i -> when { i == 0 -> s[0]; i == p.size - 1 -> s[i - 1]; s[i - 1] * s[i] > 0 -> 2 * s[i - 1] * s[i] / (s[i - 1] + s[i]); else -> 0f } }
    for (i in 1 until p.size) { val h = (p[i].x - p[i - 1].x) / 3; cubicTo(p[i - 1].x + h, p[i - 1].y + m[i - 1] * h, p[i].x - h, p[i].y - m[i] * h, p[i].x, p[i].y) }
}
