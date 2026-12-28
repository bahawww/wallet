package com.ivy.ui.kit.benda

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.em
import com.ivy.ui.kit.linearSp
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** One instalment. [amount] is short (jt, rb) and only drawn on the big ticket. */
@Immutable
class Coupon(val day: String, val month: String, val amount: String)

const val TEAR_MS = 450; const val TEAR_DELAY = 420; const val TEAR_STEP = 70

/**
 * Loan slip: header paper and a row of coupons cut by real perforation holes. [paid] coupons are gone, their place shows the tray.
 * [small] = in the list (radius 18, dates only). [tear]: ms since the page opened after a payment; coupons [tearFrom] until [paid] come loose.
 * [header] is measured first; its content height decides A = max(72 or 88, content + 24 or 30). Give it no vertical padding, only 16 (14 when the screen is <= 380) or 20 dp at the sides.
 * All paid or no coupons (no due date) = no coupon row.
 * [onHeader] and [onCoupons] are the two buttons of the big ticket, read as [headerLabel] and [couponsLabel]; the small ticket is one button of the caller.
 */
@Composable
fun LoanTicket(coupons: List<Coupon>, paid: Int, small: Boolean, ink: PaperInk, text: TextStyle, modifier: Modifier = Modifier,
               tearFrom: Int = paid, tear: () -> Float = { Float.MAX_VALUE }, headerLabel: String = "", onHeader: (() -> Unit)? = null, couponsLabel: String = "",
               onCoupons: (() -> Unit)? = null, header: @Composable () -> Unit) {
    val clock = if (LocalInspectionMode.current) AtRest else tear
    val m = rememberTextMeasurer(24)
    val data = rememberTicket(coupons, paid, small, tearFrom)
    Layout({
        Box(if (onHeader == null) Modifier else Modifier.clearAndSetSemantics {}) { header() }; Box(Modifier.drawTicket(data, ink, text, m, clock)); TapArea(headerLabel, onHeader); TapArea(couponsLabel, onCoupons)
    }, modifier) { ms, c ->
        val k = fontScale; val h = ms[0].measure(Constraints(minWidth = c.maxWidth, maxWidth = c.maxWidth))
        val a = max(if (small) 72 else 88, (h.height / density + if (small) 24 else 30).roundToInt())
        val g = couponGrid(m, this, text, coupons, paid, tearFrom, small, c.maxWidth / density)
        data.a.floatValue = a.toFloat()
        val all = if (min(paid, tearFrom) >= coupons.size) a else a + couponHeight(small, g.stacked, k)
        val t = ms[1].measure(Constraints.fixed(c.maxWidth, (all * density).roundToInt()))
        val edge = (a * density).roundToInt()
        val taps = listOf(edge, t.height - edge).mapIndexed { i, high -> ms[i + 2].measure(Constraints.fixed(c.maxWidth, high)) }
        layout(c.maxWidth, t.height) { t.place(0, 0); h.place(0, ((a * density - h.height) / 2).roundToInt()); taps[0].place(0, 0); taps[1].place(0, edge) }
    }
}
@Composable private fun TapArea(label: String, onClick: (() -> Unit)?) =
    Box(if (onClick == null) Modifier else Modifier.semantics { contentDescription = label }.clickable(androidx.compose.runtime.remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onClick))

/** True = the dates are on two lines and only the next coupon has its amount: the page then shows a row for each later coupon. [widthDp] = width of the ticket. */
@Composable
fun rememberCouponsStacked(coupons: List<Coupon>, paid: Int, small: Boolean, text: TextStyle, widthDp: Float, tearFrom: Int = paid): Boolean {
    val m = rememberTextMeasurer(24); val d = LocalDensity.current
    return androidx.compose.runtime.remember(coupons, paid, tearFrom, small, text, widthDp, d) { couponGrid(m, d, text, coupons, paid, min(paid, tearFrom), small, widthDp).stacked }
}
fun couponHeight(small: Boolean, stacked: Boolean, k: Float) = (if (small) (if (stacked) 14 + 33 * k else 18 + 18 * k) else 30 + 44 * k).roundToInt()

private class TicketData(val list: List<Coupon>, val paid: Int, val small: Boolean, val from: Int) { val a = androidx.compose.runtime.mutableFloatStateOf(72f) }
@Composable private fun rememberTicket(l: List<Coupon>, p: Int, s: Boolean, f: Int) = androidx.compose.runtime.remember(l, p, s, f) { TicketData(l, p, s, f) }

/** Left edges [x] (K + 1 values) and hole count [holes] per coupon, all on one pitch [q] so holes line up. */
internal class CouponGrid(val x: FloatArray, val holes: IntArray, val q: Float, val total: Int, val stacked: Boolean, val font: Float)

/** Unpaid coupons first grow into the room of the paid ones; if they still do not fit (font > 1) the date goes on two lines. */
internal fun couponGrid(m: TextMeasurer, d: Density, text: TextStyle, l: List<Coupon>, paid: Int, t0: Int, small: Boolean, w: Float): CouponGrid {
    if (l.isEmpty()) { val holes = max(1, (w / 8.4f).roundToInt()); return CouponGrid(FloatArray(1), IntArray(0), w / holes, holes, false, 0f) }
    val n = l.size; val k = d.fontScale; val per = max(1, (w / n / 8.4f).roundToInt()); val q = w / n / per; val total = per * n; val left = n - t0
    fun wd(s: String, big: Boolean) = m.measure(s, d.couponText(text, big), density = d, maxLines = 1, softWrap = false).size.width / d.density
    val u = IntArray(n); val pad = if (small) 6f else 8f; var stacked = false; var font = 12.5f * k
    if (left > 0) {
        val s = l.drop(t0)
        fun date(c: Coupon) = wd("${c.day} ${c.month}", false) + pad
        fun sum(c: Coupon) = wd(c.amount, true) + pad
        val need = s.maxOf { max(date(it), if (small) 0f else sum(it)) }
        stacked = k > 1 && need * left > w
        if (!stacked) { val v = min(max(per, ceil(need / q - .05f).toInt()), total / left); for (i in t0 until n) u[i] = v }
        else {
            fun narrow(c: Coupon) = max(wd(c.day, false), wd(c.month, false))
            val room = total - if (t0 > 0) 2 else 0; val small1 = s.maxOf { narrow(it) } + pad + 4
            val a = if (small) 0 else ceil(max(date(s[0]), sum(s[0])) / q).toInt(); val v = min(max(per, ceil(small1 / q).toInt()), (room - a) / max(1, if (small) left else left - 1))
            for (i in t0 until n) u[i] = v
            if (a > 0) u[t0] = max(a, if (t0 > 0) a else total - v * (left - 1))
            font = min(font, s.indices.minOf { (u[t0 + it] * q - 10) / narrow(s[it]) * font })
        }
    }
    val z = if (t0 > 0) (total - u.sum()) * q else 0f; val x = FloatArray(n + 1)
    for (i in 0 until n) x[i + 1] = if (i < t0) z * (i + 1) / t0 else x[i] + u[i] * q
    return CouponGrid(x, u, q, total, stacked, font)
}
private fun Density.couponText(t: TextStyle, big: Boolean): TextStyle = t.copy(fontSize = linearSp(if (big) 15f else 12.5f), letterSpacing = if (big) (-.025).em else (-.01).em, fontWeight = if (big) FontWeight.SemiBold else FontWeight.Medium)

private const val HOLE = 2.1f
private fun Path.bite(cx: Float, cy: Float, from: Float, sweep: Float) = arcTo(Rect(cx - HOLE, cy - HOLE, cx + HOLE, cy + HOLE), from, sweep, false)

private fun Modifier.drawTicket(d: TicketData, ink: PaperInk, text: TextStyle, m: TextMeasurer, tear: () -> Float) = drawWithCache {
    val w = size.width / density; val a = d.a.floatValue; val h = size.height / density; val hh = h - a; val n = d.list.size; val r = if (d.small) 18f else 22f; val k = fontScale
    val from = min(d.from, d.paid); val g = couponGrid(m, this, text, d.list, d.paid, from, d.small, w); val x = g.x; val q = g.q
    val rows = max(1, (hh / 8.4f).roundToInt()); val qv = hh / rows
    val body = Path().apply { // holes along the lower edge, right to left
        moveTo(0f, r); arcTo(Rect(0f, 0f, 2 * r, 2 * r), 180f, 90f, false); lineTo(w - r, 0f); arcTo(Rect(w - 2 * r, 0f, w, 2 * r), 270f, 90f, false); lineTo(w, a)
        for (j in 0 until g.total) { val c = w - (j + .5f) * q; lineTo(c + HOLE, a); bite(c, a, 0f, -180f) }
        lineTo(0f, a); close()
    }
    val parts = List(n) { i -> if (i < from || hh <= 0) null else Path().apply {
        val l = x[i]; val e = x[i + 1]; moveTo(l, a)
        for (j in 0 until g.holes[i]) { val c = l + (j + .5f) * q; lineTo(c - HOLE, a); bite(c, a, 180f, -180f) }
        lineTo(e, a)
        if (i == n - 1) { lineTo(e, h - r); arcTo(Rect(e - 2 * r, h - 2 * r, e, h), 0f, 90f, false) } else { for (j in 0 until rows) { val c = a + (j + .5f) * qv; lineTo(e, c - HOLE); bite(e, c, 270f, -180f) }; lineTo(e, h) }
        if (i == 0) { lineTo(l + r, h); arcTo(Rect(l, h - 2 * r, l + 2 * r, h), 90f, 90f, false) } else { lineTo(l, h); for (j in 0 until rows) { val c = h - (j + .5f) * qv; lineTo(l, c + HOLE); bite(l, c, 90f, -180f) } }
        close()
    } }
    val tray = if (d.paid in 1 until n) Path().apply { val e = x[d.paid] + 4; moveTo(0f, a - 4); lineTo(e, a - 4); lineTo(e, h); lineTo(r, h); arcTo(Rect(0f, h - 2 * r, 2 * r, h), 90f, 90f, false); close() } else null
    fun t(s: String, big: Boolean, small: Boolean = false) = m.measure(s, couponText(text, big).copy(color = if (big) ink.on else ink.on2).let { if (small) it.copy(fontSize = linearSp(g.font / k)) else it }, maxLines = 1, softWrap = false)
    class Line(val t: TextLayoutResult, val y: Float)
    val lines = List(n) { i -> if (i < from || hh <= 0) emptyList() else d.list[i].let { c ->
        val f = 12.5f * k
        if (d.small) { if (g.stacked) listOf(Line(t(c.day, false, true), hh / 2 - f * .2f), Line(t(c.month, false, true), hh / 2 + f * .95f)) else listOf(Line(t("${c.day} ${c.month}", false), hh / 2 + f * .38f)) }
        else if (g.stacked && i > from) (15 + 17 * k).let { y -> listOf(Line(t(c.day, false, true), y), Line(t(c.month, false, true), y + f * 1.2f)) }
        else listOf(Line(t("${c.day} ${c.month}", false), 15 + 17 * k), Line(t(c.amount, true), 15 + 38 * k))
    } }
    val soft = if (ink.dark) null else softShadow(w, h, r, listOf(if (d.small) PaperShade(6f, 16f, 0f, Color(0xFF151719).copy(.07f)) else PaperShade(11f, 26f, 0f, Color(0xFF151719).copy(.09f))), "karcis${d.small}")
    val shade = if (ink.dark) Color.White.copy(.55f) else Color(0xFF151719).copy(.4f)
    val sg = if (ink.dark) .6f else .8f; val dy = if (ink.dark) 0f else .5f
    onDrawBehind {
        val ms = tear()
        soft?.let { with(it) { draw(w, h) } }
        dpSpace { tray?.let { drawPath(it, if (ink.dark) Color(0xFF0E0E10) else Color(0xFFF0F0F2)); if (ink.dark) drawPath(it, Color.White.copy(.12f), style = Stroke(1f)) } }
        fun DrawScope.part(i: Int, alpha: Float) {
            parts[i]?.let { p -> dpSpace { drawPath(p, ink.paper, alpha) } }
            for (l in lines[i]) textBase(l.t, (x[i] + x[i + 1]) / 2, a + l.y, alpha = alpha)
        }
        dpSpace { for (i in d.paid until n) parts[i]?.let { halo(it, sg, shade, dy) }; halo(body, sg, shade, dy) } // all outlines first: they never fall on paper
        for (i in from until n) if (i >= d.paid) part(i, 1f)
        else { // coming loose: hinge at its upper right corner
            val p = PaperEase.transform(((ms - TEAR_DELAY - (i - from) * TEAR_STEP) / TEAR_MS).coerceIn(0f, 1f))
            if (p < 1f) { val px = density; val s = min(1f, p / .35f); val f = max(0f, (p - .35f) / .65f)
                withTransform({ translate(0f, (5 * s + 41 * f) * px); rotate(2.5f * s + 4.5f * f, Offset(x[i + 1] * px, a * px)) }) { if (f == 0f) parts[i]?.let { dpSpace { halo(it, sg, shade, dy) } }; part(i, 1 - f) } }
        }
        dpSpace { drawPath(body, ink.paper) }
    }
}
