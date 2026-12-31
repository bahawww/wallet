package com.ivy.ui.kit.benda

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.zIndex
import com.ivy.ui.kit.linearSp

/** A day with payments. [tiles] = glyphs (logo .58, icon .55 of the mark: 35 dp, 33 when there are several), the front one last; at most 3 are drawn. */
@Immutable
class CalendarMark(val day: Int, val done: Boolean, val late: Boolean, val tiles: List<@Composable () -> Unit>)

/** [lead] = days of the previous month before the 1st (Monday first), [prevDays] = length of the previous month. [today] 0 = not in this month. */
@Immutable
class CalendarMonth(val name: String, val year: String, val days: Int, val lead: Int, val prevDays: Int, val today: Int, val marks: List<CalendarMark>) {
    val rows get() = maxOf(5, (lead + days + 6) / 7)
}

private val Tilt = floatArrayOf(5f, -4f, 6f, 3f, -6f, -5f, 4f)
fun markTilt(day: Int) = Tilt[(day + day / 7) % 7] // fixed per date
/** Paper above the week names. [compact] = window height under 850 dp. */
private fun top(compact: Boolean) = if (compact) 50f else 58f
/** Five weeks at font scale 1: 338 dp, [compact] 324. */
fun calendarHeight(rows: Int, fontScale: Float, compact: Boolean = false) = top(compact) + 12 + 14 * fontScale + 48 * rows + if (compact) 8 else 14

/**
 * Wall calendar on 11 wire rings. [current] month on top; earlier ones are flipped over the wire. Only current and its neighbours are composed.
 * [compact] = window height under 850 dp; hand the same value to calendarHeight and dayOffset.
 * Taps are the caller's: put a clickable of cell size over each marked day (dayOffset), and two fixed 44 dp month buttons at top 12 (compact 7), right 52 and 8, z above the rings.
 */
@Composable
fun TearCalendar(
    months: List<CalendarMonth>,
    current: Int,
    selected: Int,
    weekdays: List<String>,
    ink: PaperInk,
    text: TextStyle,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    still: Boolean = LocalInspectionMode.current,
    hideChrome: () -> Boolean = { false },
    contentModifier: Modifier = Modifier,
) {
    val fontScale = LocalDensity.current.fontScale
    val m = rememberTextMeasurer(96)
    val h = calendarHeight(months[current].rows, fontScale, compact)
    Box(modifier.fillMaxWidth().height(h.dp).paperPad(ink, show = { !hideChrome() })) {
        Box(contentModifier.fillMaxSize()) {
            for (i in (current - 1).coerceAtLeast(0)..(current + 1).coerceAtMost(months.lastIndex)) key(i) {
                val up = remember { Animatable(if (i < current) 1f else 0f) }
                LaunchedEffect(i < current) { val to = if (i < current) 1f else 0f; if (still) up.snapTo(to) else up.animateTo(to, tween(560, easing = PaperEase)) }
                val under by animateFloatAsState(if (i > current) 1f else 0f, tween(if (still) 0 else 400, easing = PaperEase), label = "")
                val seen by remember { derivedStateOf { up.value < .999f } }
                if (seen) Box(
                    Modifier.zIndex((months.size - i).toFloat()).fillMaxWidth().height((if (i > current) h else calendarHeight(months[i].rows, fontScale, compact)).dp)
                        .graphicsLayer {
                            transformOrigin = TransformOrigin(.5f, -2f * density / size.height); cameraDistance = 2600f * density / 72f // axis = the wire
                            rotationX = 128f * up.value
                            // Hide neighbour sheets during the shared calendar flight so they never bleed through
                            alpha = if (hideChrome() && i != current) 0f else ((1f - up.value) / .12f).coerceIn(0f, 1f)
                        }.sheetSides(ink, { up.value }, { under }, hideChrome),
                ) { MonthPage(months[i], if (i == current) selected else 0, i > 0, i < months.lastIndex, weekdays, ink, text, m, fontScale, compact, still) }
            }
        }
        Box(Modifier.zIndex(99f).fillMaxSize().wireRings(show = { !hideChrome() }))
    }
}

/** Front with its shade; past 90 degrees the blank back. */
private fun Modifier.sheetSides(ink: PaperInk, up: () -> Float, under: () -> Float, hideChrome: () -> Boolean) = drawWithContent {
    val r = CornerRadius(22f * density); val u = up(); val b = under(); val chrome = !hideChrome()
    if (u * 128f > 90f) {
        if (chrome) {
            drawRoundRect(Brush.verticalGradient(listOf(ink.paper2, ink.paper)), cornerRadius = r) // mirrored: seen from behind
            dpSpace { ring(1f, 1f, size.width / density - 1, size.height / density - 1, 21f, ink.edge) }
        }
    } else {
        if (chrome) drawRoundRect(ink.paper, cornerRadius = r)
        drawContent()
        if (chrome) {
            val s = Color(0xFF141418)
            if (u > 0f) { drawRoundRect(Brush.verticalGradient(listOf(s.copy(0f), s.copy(.1f))), cornerRadius = r, alpha = u); dpSpace { ring(0f, 0f, size.width / density, size.height / density, 22f, ink.edge.copy(ink.edge.alpha * u)) } }
            if (b > 0f) drawRoundRect(Brush.verticalGradient(listOf(s.copy(.16f), s.copy(.03f))), cornerRadius = r, alpha = b)
        }
    }
}

/** 11 wire rings, 9 x 22 dp, 28 dp from the sides, 9 dp above the edge. */
fun Modifier.wireRings(count: Int = 11, show: () -> Boolean = { true }): Modifier = drawWithCache {
    val img = PaperCache.get("ring$density") {
        bake(17f, 32f) { withOrigin(4f, 3f) {
            drawRoundRect(Color(0xFF2A2A2D).copy(.82f), Offset(-2f, 14f), Size(13f, 11f), CornerRadius(5.5f))
            blurred(rrect(0f, 0f, 9f, 22f, 4.5f), PaperShade(1f, 1.5f, 0f, Color.Black.copy(.28f)))
            drawRoundRect(hGrad(0f, 9f, 0f to Color(0xFF77777C), .28f to Color(0xFFD9D9DD), .46f to Color.White, .66f to Color(0xFFB9B9BE), 1f to Color(0xFF6D6D72)), size = Size(9f, 22f), cornerRadius = CornerRadius(4.5f))
            drawRoundRect(vGrad(0f, 22f, 0f to Color.White.copy(.55f), .3f to Color.White.copy(0f), .62f to Color.Black.copy(0f), 1f to Color.Black.copy(.42f)), size = Size(9f, 22f), cornerRadius = CornerRadius(4.5f))
        } }
    }
    onDrawBehind {
        if (!show()) return@onDrawBehind
        val w = size.width / density
        for (i in 0 until count) drawImage(img, Offset((24f + i * (w - 65f) / (count - 1)) * density, -12f * density))
    }
}

/** Top left of a day cell in dp; cell = ((w - 24) / 7) x 48. */
fun CalendarMonth.dayOffset(day: Int, widthDp: Float, fontScale: Float, compact: Boolean = false): Offset {
    val i = lead + day - 1; return Offset(12 + (i % 7) * (widthDp - 24) / 7, top(compact) + 12 + 14 * fontScale + (i / 7) * 48)
}

@Composable
private fun MonthPage(mo: CalendarMonth, sel: Int, left: Boolean, right: Boolean, dow: List<String>, ink: PaperInk, text: TextStyle, m: TextMeasurer, k: Float, compact: Boolean, still: Boolean) {
    val kb = 1 + (k - 1) * .3f; val z = kb / k; val y0 = top(compact) // title and days grow slower than the font
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().drawWithCache {
        val w = size.width / density; val cw = (w - 24) / 7
        val num = text.copy(fontSize = linearSp(16 * z), letterSpacing = (-.02).em, fontWeight = FontWeight.Medium, fontFeatureSettings = TNUM, color = ink.on)
        fun t(s: AnnotatedString, st: TextStyle) = m.measure(s, st, maxLines = 1, softWrap = false)
        fun t(s: String, st: TextStyle) = t(AnnotatedString(s), st)
        val head = t(buildAnnotatedString { append(mo.name); append(" "); withStyle(SpanStyle(ink.on2, fontWeight = FontWeight.Medium)) { append(mo.year) } }, text.copy(fontSize = linearSp(19 * z), letterSpacing = (-.03).em, fontWeight = FontWeight.SemiBold, color = ink.on))
        val week = dow.map { t(it, text.copy(fontSize = linearSp(minOf(12f, (w + 40) * .041f / k)), letterSpacing = (-.01).em, fontWeight = FontWeight.Medium, color = ink.on2)) }
        val marked = mo.marks.map { it.day }.toSet()
        val cells = List(mo.rows * 7) { i -> val d = i - mo.lead + 1
            if (d in marked) null else if (d < 1) t("${mo.prevDays + d}", num.copy(color = ink.on3)) else if (d > mo.days) t("${d - mo.days}", num.copy(color = ink.on3))
            else t("$d", if (d == mo.today) num.copy(color = ink.onpri, fontWeight = FontWeight.SemiBold) else num) }
        onDrawBehind {
            textMid(head, 20f, if (compact) 30f else 36f, 0f)
            val ay = if (compact) 19f else 24f
            dpSpace { arrow(w - 84, ay, true, if (left) ink.on else ink.on3); arrow(w - 40, ay, false, if (right) ink.on else ink.on3) }
            week.forEachIndexed { i, l -> textMid(l, 12 + cw * (i + .5f), y0 + 6 + 7 * k) }
            cells.forEachIndexed { i, l -> if (l != null) { val x = 12 + cw * (i % 7 + .5f); val y = y0 + 36 + 14 * k + 48 * (i / 7)
                if (mo.today > 0 && i - mo.lead + 1 == mo.today) drawCircle(ink.pri, 17 * density, Offset(x * density, y * density)); textMid(l, x, y) } }
        }
    }) {
        val w = maxWidth.value; val cw = (w - 24) / 7
        val any = sel > 0
        for (q in mo.marks) key(q.day) { val o = mo.dayOffset(q.day, w, k, compact); DayMark(q, any, q.day == sel, ink, text, m, k, still, Modifier.offset(o.x.dp, o.y.dp).size(cw.dp, 48.dp), w) }
    }
}
private fun androidx.compose.ui.graphics.drawscope.DrawScope.arrow(x: Float, y: Float, left: Boolean, c: Color) { // 20 dp box, Phosphor caret
    val s = if (left) -1 else 1; val p = Path().apply { moveTo(x + 10 - s * 2.5f, y + 3.75f); lineTo(x + 10 + s * 3.75f, y + 10f); lineTo(x + 10 - s * 2.5f, y + 16.25f) }
    drawPath(p, c, style = Stroke(1.875f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Logo tile, slightly turned, with the date badge at its lower right. Two or three on one day fan out like held cards. */
@Composable
private fun DayMark(q: CalendarMark, anySel: Boolean, sel: Boolean, ink: PaperInk, text: TextStyle, m: TextMeasurer, k: Float, still: Boolean, modifier: Modifier, screen: Float) {
    val kb = 1 + (k - 1) * .3f
    val n = q.tiles.size.coerceAtMost(3)
    val open by animateFloatAsState(if (sel) 1f else 0f, tween(if (still) 0 else 360, easing = PaperEase), label = "")
    Box(modifier.drawWithContent {
        drawContent()
        val dark = sel || (q.late && !anySel)
        val t = m.measure("${q.day}", text.copy(fontSize = linearSp(11 * (kb / k)), letterSpacing = (-.02).em, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TNUM, color = if (dark) ink.onpri else ink.on), maxLines = 1, softWrap = false)
        val tw = t.size.width / density; val bh = 6 + 10 * kb; val bw = tw + 8 + if (q.done) 10 else 0
        val r = size.width / density / 2 + 24; val l = r - bw; val b = size.height / density - 1; val top = b - bh
        if (!dark) { with(softShadow(bw, bh, 6f, listOf(PaperShade(1f, 3f, 0f, Color(0xFF141418).copy(.14f))), "badge")) { draw(bw, bh, l, top) }; dpSpace { ring(l, top, r, b, 6f, ink.edge, .5f) } }
        dpSpace {
            drawRoundRect(if (dark) ink.pri else if (ink.dark) Color(0xFF3A3A3F) else ink.paper, Offset(l, top), Size(bw, bh), CornerRadius(6f))
            if (q.done) { val y = top + bh / 2; drawPath(Path().apply { moveTo(l + 4.6f, y + .5f); lineTo(l + 6.75f, y + 2.7f); lineTo(l + 11.75f, y - 2.2f) }, if (dark) ink.onpri else ink.on, style = Stroke(1.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)) }
        }
        textMid(t, r - 4 - tw, top + bh / 2, 0f)
    }) {
        val fan = if (n == 1) floatArrayOf(0f) else if (n == 2) floatArrayOf(-.8f, .6f) else floatArrayOf(-1f, 1f, 0f)
        for (i in 0 until n) {
            val front = i == n - 1; val inset = if (n > 1) 1f else 0f; val s = 35 - 2 * inset; val a = fan[i]
            Box(Modifier.offset(((screen - 24) / 7 / 2 - 18.5f + inset).dp, (4.5f + inset).dp).size(s.dp).graphicsLayer {
                if (n == 1) rotationZ = markTilt(q.day)
                else { transformOrigin = TransformOrigin(.5f, 1f); translationX = a * minOf(6 + 1.5f * open, (screen + 40) * (.0135f + .002f * open)) * density; rotationZ = a * (13 + 3 * open) }
            }.drawBehind {
                val rad = if (n > 1) 9.5f else 10f; val c = Color(0xFF141418)
                val sh = if (n > 1 && front) listOf(PaperShade(3f, 8f, 0f, c.copy(.24f))) else if (n > 1) listOf(PaperShade(2f, 5f, 0f, c.copy(.16f))) else listOf(PaperShade(5f, 9f, -2f, c.copy(.26f)), PaperShade(1f, 2f, 0f, c.copy(.16f)))
                with(softShadow(s, s, rad, sh, "tile$n$front")) { draw(s, s) }
                dpSpace {
                    if (n > 1 && front) drawRoundRect(ink.paper, Offset(-1.5f, -1.5f), Size(s + 3, s + 3), CornerRadius(rad + 1.5f)) else ring(0f, 0f, s, s, rad, Color.Black.copy(.14f), .5f)
                    drawRoundRect(if (front) ink.tile else if (ink.dark) Color(0xFF3A3A3F) else Color(0xFFE9E9EC), size = Size(s, s), cornerRadius = CornerRadius(rad))
                }
            }, androidx.compose.ui.Alignment.Center) { if (front) Box(Modifier.offset((-1.5).dp, (-2).dp)) { q.tiles.last()() } }
        }
    }
}
