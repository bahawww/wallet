package com.ivy.ui.kit.benda

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.ivy.ui.kit.familyFor
import com.ivy.ui.kit.linearSp
import kotlin.math.min
import kotlin.math.roundToInt

private val Black20 = Color(0xFF141418)
private val Ink15 = Color(0xFF151719)

/** The black bar with the paper slot. [h] 20 dp on Laporan, 18 dp in the export popup. */
fun Modifier.printerBar(h: Float = 20f): Modifier = drawWithCache {
    val w = size.width / density
    val sh = softShadow(w, h, h / 2, listOf(PaperShade(8f, 14f, -6f, Black20.copy(.28f))), "printer")
    val body = rrect(0f, 0f, w, h, h / 2)
    val clip = Path().set(body)
    val low = Path().apply { addPath(clip); op(this, Path().set(rrect(0f, -1f, w, h - 1f, h / 2)), androidx.compose.ui.graphics.PathOperation.Difference) }
    val high = Path().apply { addPath(clip); op(this, Path().set(rrect(0f, 1f, w, h + 1f, h / 2)), androidx.compose.ui.graphics.PathOperation.Difference) }
    val fill = vGrad(0f, h, 0f to Color(0xFF3B3B3F), .45f to Color(0xFF1B1B1D), 1f to Color(0xFF0C0C0D))
    onDrawBehind {
        with(sh) { draw(w, h) }
        dpSpace {
            drawPath(clip, fill)
            drawPath(high, Color.White.copy(.22f)); drawPath(low, Color.White.copy(.06f))
            drawRoundRect(Color.White.copy(.16f), Offset(10f, 8f), Size(w - 20f, 5f), CornerRadius(3f))
            drawRoundRect(Color.Black, Offset(10f, 7f), Size(w - 20f, 5f), CornerRadius(3f))
        }
    }
}

/** Receipt silhouette: 7 dp teeth on the bottom, on the top too for the folded slip. Draws the thin outline; the soft shadow is receiptShadow on the whole strip. */
fun Modifier.receiptPaper(ink: PaperInk, teethTop: Boolean = false, teethBottom: Boolean = true, bottomRadius: Float = 0f, fill: Color = ink.paper): Modifier = drawWithCache {
    val w = size.width / density; val h = size.height / density
    val n = (w / 7f).roundToInt().coerceAtLeast(1); val t = w / n; val d = t / 2
    val p = Path().apply {
        if (teethTop) { moveTo(0f, d); for (i in 0 until n) { lineTo(i * t + d, 0f); lineTo((i + 1) * t, d) } } else { moveTo(0f, 0f); lineTo(w, 0f) }
        if (teethBottom) { lineTo(w, h - d); for (i in n - 1 downTo 0) { lineTo(i * t + d, h); lineTo(i * t, h - d) } }
        else { val r = bottomRadius; lineTo(w, h - r); quadraticBezierTo(w, h, w - r, h); lineTo(r, h); quadraticBezierTo(0f, h, 0f, h - r) }
        close()
    }
    onDrawBehind {
        dpSpace {
            if (ink.dark) halo(p, .7f, Color.White.copy(.4f)) else { halo(p, 1.5f, Ink15.copy(.07f), 1f); halo(p, .7f, Ink15.copy(.34f)) }
            drawPath(p, fill)
        }
    }
}

private fun Modifier.receiptShadow(ink: PaperInk, dy: Float = 16f, blur: Float = 32f): Modifier = if (ink.dark) this else drawWithCache {
    val w = size.width / density; val h = size.height / density - 8
    val soft = if (h < 20) null else softShadow(w, h, 0f, listOf(PaperShade(dy, blur, 0f, Ink15.copy(.1f))), "struk$dy")
    onDrawBehind { soft?.let { with(it) { draw(w, h) } } }
}

/**
 * Bar on top, paper hanging out of its slot. [hidden]: part of the paper still inside, 1 = nothing out, 0 = all out (read in the layer, no recomposition).
 * [old]: the receipt being replaced; it stays under the new one and fades with [oldAlpha].
 * [paper] = Column of receiptPaper blocks. [screenWidth] in dp, for the side gaps.
 */
@Composable
fun PrinterReceipt(ink: PaperInk, screenWidth: Float, modifier: Modifier = Modifier, hidden: () -> Float = { 0f },
                   old: (@Composable ColumnScope.() -> Unit)? = null, oldAlpha: () -> Float = { 1f }, paper: @Composable ColumnScope.() -> Unit) {
    val side = (screenWidth * .28f - 100f).coerceIn(10f, 16f)
    Box(modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(20.dp).printerBar())
        Box(Modifier.padding(top = 10.dp, start = side.dp, end = side.dp).fillMaxWidth().fromSlot(ink)) {
            if (old != null) Column(Modifier.graphicsLayer { alpha = oldAlpha() }.receiptShadow(ink), content = old)
            // a new receipt slides at most 900 dp
            Column(Modifier.graphicsLayer { val part = hidden(); translationY = -part * if (old != null) min(size.height, 900.dp.toPx()) else size.height }.receiptShadow(ink), content = paper)
        }
    }
}
fun receiptPadding(screenWidth: Float) = (screenWidth * .28f - 97f).coerceIn(14f, 18f)

/** Clips at the slot (shadows may leave on the other sides) and lays the slot's own shade on the paper. */
private fun Modifier.fromSlot(ink: PaperInk) = drawWithContent {
    clipRect(-40f * density, 0f, size.width + 40f * density, size.height + 60f * density) { this@drawWithContent.drawContent() }
    val c = if (ink.dark) Color.Black else Color(0xFF0A0A0E)
    val a = if (ink.dark) .6f else .3f; val b = if (ink.dark) .2f else .07f
    drawRect(vGrad(0f, 20f * density, 0f to c.copy(a), .35f to c.copy(b), 1f to c.copy(0f)), size = Size(size.width, 20f * density))
}

private const val DotStep = 5.01f

/** Dots between name and amount: 1.5 dp round, 5 dp apart, last one 2.5 dp before the amount gap, sitting on the text baseline. */
fun Modifier.receiptDots(ink: PaperInk): Modifier = drawWithCache {
    val w = size.width / density
    // Points and not a dashed line: a page has dozens of these, and dashes are slow to draw
    val dots = if (w > 14) List(((w - 2.5f) / DotStep).toInt() + 1) { Offset(w - 2.5f - DotStep * it, size.height / density / 2) } else emptyList()
    onDrawBehind { dpSpace { drawPoints(dots, PointMode.Points, ink.on3, 1.8f, StrokeCap.Round) } }
}

/** Dashed line above the totals (5 on, 4 off, 1 dp). */
fun Modifier.receiptDash(ink: PaperInk): Modifier = drawBehind {
    val w = size.width / density; val n = ((w + 4) / 9f).roundToInt().coerceAtLeast(1); val t = (w + 4) / n
    dpSpace { for (i in 0 until n) drawRect(ink.on3, Offset(i * t, 0f), Size(t - 4f * t / 9f, 1f)) }
}

/** Text looks of the receipt. [base] carries the font family, [density] = LocalDensity.current. */
class ReceiptText(private val base: TextStyle, ink: PaperInk, private val density: Density) {
    // Letters of the design are drawn for their size
    private fun family(size: Float) = if (base.fontFamily == familyFor(16f)) familyFor(size * density.fontScale) else base.fontFamily
    val row = base.copy(fontFamily = family(15f), fontSize = density.linearSp(15f), lineHeight = 1.35.em, lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None), letterSpacing = (-.016f).em, fontWeight = FontWeight.Medium, fontFeatureSettings = TNUM, color = ink.on)
    val small = row.copy(fontFamily = family(13f), fontSize = density.linearSp(13f), letterSpacing = (-.0185f).em, color = ink.on2)
    val sub = row.copy(color = ink.on2)
    val total = row.copy(fontFamily = family(17f), fontSize = density.linearSp(17f), letterSpacing = (-.02).em, fontWeight = FontWeight.SemiBold)
}

/** One transaction. [day] only on the first row of a day. [note] / [other]: second line (note and tags, amount in the other currency). Min 44 dp; caller adds the click and the pressed look (sel, radius 10, 10 dp wider on both sides). */
@Composable
fun ReceiptRow(day: String, name: String, amount: String, ink: PaperInk, t: ReceiptText, modifier: Modifier = Modifier, note: String = "", other: String = "") {
    val k = LocalDensity.current.fontScale; val dayW = if (k >= 1.5f) (8 + 16 * k).dp else (12 + 18 * (1 + (k - 1) * .3f)).dp
    Column(modifier.fillMaxWidth().heightIn(min = 44.dp).padding(top = 12.dp, bottom = 10.dp), Arrangement.Center) {
        Row(Modifier.fillMaxWidth()) {
            BasicText(day, Modifier.width(dayW).alignBy(FirstBaseline), t.small, maxLines = 1)
            LeaderRow(name, amount, t.row, t.row, ink, Modifier.weight(1f).alignBy(FirstBaseline))
        }
        if (note.isNotEmpty() || other.isNotEmpty()) Row(Modifier.fillMaxWidth().padding(start = dayW)) {
            BasicText(note, Modifier.weight(1f), t.small); BasicText(other, Modifier.padding(start = 12.dp), t.small)
        }
    }
}

/** name ..... amount. The name wraps, the amount never does; dots need 10 dp. [drop] and font 1.5 or more: no dots, and an amount that does not fit beside the whole name goes below it. */
@Composable
private fun LeaderRow(name: String, amount: String, a: TextStyle, b: TextStyle, ink: PaperInk, modifier: Modifier, dots: Boolean = true, drop: Boolean = true) {
    val large = drop && LocalDensity.current.fontScale >= 1.5f
    androidx.compose.ui.layout.Layout({
        BasicText(name, style = a); BasicText(amount, style = b, maxLines = 1, softWrap = false)
        Box(if (dots && !large) Modifier.receiptDots(ink) else Modifier)
    }, modifier) { m, c ->
        val v = m[1].measure(androidx.compose.ui.unit.Constraints())
        if (large) {
            val below = m[0].maxIntrinsicWidth(androidx.compose.ui.unit.Constraints.Infinity) + v.width > c.maxWidth
            val n = m[0].measure(androidx.compose.ui.unit.Constraints(maxWidth = if (below) c.maxWidth else c.maxWidth - v.width))
            val nb = n[FirstBaseline]; val vb = v[FirstBaseline]; val base = if (below) nb else maxOf(nb, vb); val y = if (below) n.height else base - vb
            return@Layout layout(c.maxWidth, maxOf(n.height + base - nb, y + v.height), mapOf(FirstBaseline to base)) { n.place(0, base - nb); v.place(c.maxWidth - v.width, y) }
        }
        val n = m[0].measure(androidx.compose.ui.unit.Constraints(maxWidth = (c.maxWidth - v.width - 22.dp.roundToPx()).coerceAtLeast(40.dp.roundToPx())))
        val gap = 6.dp.roundToPx()
        val nb = n[FirstBaseline]; val vb = v[FirstBaseline]; val base = maxOf(nb, vb)
        val dw = (c.maxWidth - v.width - n.width - 2 * gap).coerceAtLeast(0); val dh = 2.dp.roundToPx()
        val d = m[2].measure(androidx.compose.ui.unit.Constraints.fixed(dw, dh))
        layout(c.maxWidth, maxOf(n.height + base - nb, v.height + base - vb), mapOf(FirstBaseline to base)) {
            n.place(0, base - nb); v.place(c.maxWidth - v.width, base - vb); d.place(n.width + gap, base - dh)
        }
    }
}

/** Sum of a day with two or more rows. The height is rounded once: the text alone rounds up, which adds up over a month. [space] = under it: 4 before a row, 0 before the name of a month, -2 before the totals. */
@Composable
fun ReceiptDayTotal(amount: String, ink: PaperInk, t: ReceiptText, space: Dp = 4.dp) = Box(
    Modifier.fillMaxWidth().height(with(LocalDensity.current) { t.small.fontSize.toDp() } * 1.35f + 5.dp + space)
        .wrapContentHeight(Alignment.Top, unbounded = true),
    Alignment.TopEnd
) {
    BasicText(amount, Modifier.shiftUp().drawBehind { drawRect(ink.on3, size = Size(size.width, density)) }.padding(start = 14.dp, top = 5.dp), t.small, maxLines = 1)
}
private fun Modifier.shiftUp() = graphicsLayer { translationY = -2 * density }

/** Total block: dashed line, 12 dp, then lines of 34 dp. The last [lines] entry is the big one. */
@Composable
fun ReceiptTotals(lines: List<Pair<String, String>>, ink: PaperInk, t: ReceiptText) = Column(Modifier.padding(top = 12.dp).fillMaxWidth().receiptDash(ink).padding(top = 12.dp)) {
    lines.forEachIndexed { i, (a, b) -> val last = i == lines.lastIndex; val s = if (last) t.total else t.sub
        LeaderRow(a, b, s, s, ink, Modifier.heightIn(min = 34.dp).padding(vertical = 6.dp), !last) }
}

/** Folded slip head: Telat / Berikutnya. [chevron] = 18 dp icon slot, 4 dp over the edge, turns 180 in 300 ms when opened. */
@Composable
fun ReceiptFoldHead(name: String, amount: String, ink: PaperInk, t: ReceiptText, modifier: Modifier = Modifier, chevron: @Composable () -> Unit) =
    Row(modifier.fillMaxWidth().heightIn(min = 52.dp).padding(top = 12.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        val s = t.row.copy(fontWeight = FontWeight.SemiBold)
        LeaderRow(name, amount, s, s, ink, Modifier.weight(1f), drop = false); Box(Modifier.padding(start = 5.dp).size(14.dp, 18.dp).wrapContentSize(Alignment.CenterStart, unbounded = true)) { Box(Modifier.size(18.dp)) { chevron() } }
    }

/** Export popup: 168 x 136 dp printer; its blank paper comes out with [hidden] 1 to 0 in 1500 ms. Failed = stops, or .72. */
@Composable
fun MiniPrinter(ink: PaperInk, modifier: Modifier = Modifier, hidden: () -> Float = { 0f }) = Box(modifier.size(168.dp, 136.dp)) {
    Box(Modifier.fillMaxWidth().height(18.dp).printerBar(18f))
    Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 9.dp).fillMaxWidth().height(127.dp).fromSlot(ink)) {
        Box(Modifier.fillMaxWidth().height(120.dp).graphicsLayer { translationY = -hidden() * size.height }
            .receiptShadow(ink, 8f, 20f).receiptPaper(ink, fill = if (ink.dark) Color(0xFF2A2A2E) else ink.paper).drawBehind {
                val w = size.width / density - 32; val g = if (ink.dark) Color(0xFF47474D) else ink.sel
                dpSpace {
                    fun bar(x: Float, y: Float, l: Float, h: Float, c: Color) = drawRoundRect(c, Offset(16 + x, y), Size(l, h), CornerRadius(minOf(4f, h / 2)))
                    floatArrayOf(.58f, .42f, .58f).forEachIndexed { i, a -> val b = if (i == 1) .28f else .22f; bar(0f, 24f + i * 16, w * a, 5f, g); bar(w * (1 - b), 24f + i * 16, w * b, 5f, g) }
                    bar(0f, 76f, w * .26f, 7f, ink.on); bar(w * .66f, 76f, w * .34f, 7f, ink.on)
                }
            })
    }
}
