package com.ivy.ui.kit.benda

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.ivy.ui.kit.linearSp
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/* Goal jar, 200 x 238 units. Coins: radius 21, 5 thick, four viewing angles, three metals. */
private const val R = 21f
private const val T = 5f
private const val RJ = 80f
private const val LY = 199f
private val RY = floatArrayOf(.2f, .27f, .34f, .43f)

@Immutable
class JarCoin(val i: Int, val x: Float, val y: Float, val z: Float, val h: Float, val e: Int, val q: Int, val a: Float, val fill: Float) { val order get() = z * .5f + h }

/** The pile of a full jar, the same every time for a [slot]. Money only cuts it, so more money = more coins on top of the old ones. Built once: call warm() off the UI thread (2 to 8 ms per pile on a desktop). */
object CoinPile {
    private val cache = HashMap<Int, List<JarCoin>>()
    @Synchronized fun of(slot: Int): List<JarCoin> = cache.getOrPut(slot) {
        if (slot > 3) of((slot - 1) % 3 + 1).map { if ((slot - 1) / 3 and 1 == 1) JarCoin(it.i, -it.x, it.y, it.z, it.h, it.e, it.q, -it.a, it.fill) else it } else build(slot)
    }
    fun warm() { for (s in 1..3) of(s) }

    /** Coins for [part], full at 1 and above. At least 3 as soon as there is money. */
    fun count(slot: Int, part: Double): Int { if (part <= 0) return 0; val l = of(slot); return max(3, l.indexOfFirst { it.fill >= min(part, 1.0) - 1e-9 } + 1) }

    private class Spot(val x: Double, val z: Double, val h: Double, val gx: Double, val gz: Double)

    private fun build(q: Int): List<JarCoin> {
        val n = 33; val g = 2.0 * RJ / (n - 1); val hm = FloatArray(n * n) { -1f }; val r = R.toDouble()
        var seed = q * 7919 + 13
        fun rnd(): Double { // mulberry32: keep, the pile depends on it
            seed += 0x6D2B79F5; val s = seed
            var t = (s xor (s ushr 15)) * (1 or s)
            t = (t + (t xor (t ushr 7)) * (61 or t)) xor t
            return ((t xor (t ushr 14)).toLong() and 0xFFFFFFFFL) / 4294967296.0
        }
        for (j in 0 until n) for (i in 0 until n) if (hypot(i * g - RJ, j * g - RJ) <= RJ) hm[j * n + i] = 0f
        var vol = 0.0
        fun look(x: Double, z: Double, raise: Double): Spot {
            var m = 0.0; var s = 0.0; var c = 0; var l = 0.0; var rr = 0.0; var f = 0.0; var b = 0.0
            var j = max(0, ceil((z - r + RJ) / g).toInt())
            while (j < n) { val dz = j * g - RJ - z; val w = r * r - dz * dz; if (dz > r) break
                var i = max(0, ceil((x - r + RJ) / g).toInt())
                while (i < n) { val dx = i * g - RJ - x; val k = j * n + i; val h = hm[k].toDouble(); if (dx > r) break
                    if (h >= 0 && dx * dx <= w) {
                        if (raise > 0) { if (raise > h) { vol += raise - h; hm[k] = raise.toFloat() } }
                        else { if (h > m) m = h; s += h; c++; if (dx < 0) l += h else rr += h; if (dz < 0) b += h else f += h }
                    }; i++ }; j++ }
            return if (c == 0) Spot(x, z, Double.NaN, 0.0, 0.0) else Spot(x, z, m * .45 + s / c * .55, (rr - l) / (c / 2.0) / r, (f - b) / (c / 2.0) / r)
        }
        fun roof(d: Double) = if (d < 46) 152.0 else 152 - (d - 46) * 1.28
        class Raw(val s: Spot, val e: Int, val q: Int, val a: Float, val v: Double)
        val out = ArrayList<Raw>()
        for (i in 0 until 420) {
            var best: Spot? = null; var k = 0
            while (k < (if (best != null) 5 else 60)) { val a = rnd() * PI * 2; val d = (RJ - r * .92) * sqrt(rnd()); val c = look(d * cos(a), d * sin(a), 0.0); if (c.h + T <= roof(d + r * .5) && (best == null || c.h < best!!.h)) best = c; k++ }
            val b = best ?: break; look(b.x, b.z, b.h + T)
            val e = Math.floor(1.2 - b.gz * 3.2 + (rnd() - .5) * (if (b.h > 1) 2.6 else .8) + .5).toInt().coerceIn(0, 3)
            val m = (rnd() * 3).toInt()
            out += Raw(b, e, m, (-atan(b.gx) * 46 + (rnd() - .5) * (if (b.h > 1) 20 else 5)).coerceIn(-27.0, 27.0).toFloat(), vol)
        }
        return out.mapIndexed { i, c -> JarCoin(i, c.s.x.toFloat(), (LY - c.s.h + c.s.z * .2).toFloat(), c.s.z.toFloat(), c.s.h.toFloat(), c.e, c.q, c.a, (c.v / vol).toFloat()) }
    }

    /** Back to front, without coins that are fully covered. */
    fun visible(l: List<JarCoin>): List<JarCoin> {
        val s = l.sortedBy { it.order }; val w = 134; val o = BooleanArray(w * 160); val out = ArrayList<JarCoin>()
        for (c in s.asReversed()) { val e = R * RY[c.e]; val a = c.a * PI.toFloat() / 180; val cs = cos(a); val sn = sin(a); var v = 0
            var y = -R * .62f
            while (y <= R * .62f + T) { var x = -R; while (x <= R) { val u = x * cs + y * sn; val n = -x * sn + y * cs; val m = (if (n > 0) max(0f, n - T) else n) / e
                if (u * u / (R * R) + m * m <= 1) { val k = ((c.y - T + y) / 1.5f).toInt() * w + ((c.x + 100 + x) / 1.5f).toInt(); if (k in o.indices && !o[k]) { o[k] = true; v++ } }; x += 1.5f }; y += 1.5f }
            if (v > 9) out += c }
        return out.asReversed()
    }
}

/** Money going in or out. [fromPart] = part before. ms = time since the sheet closed; JAR_MS = whole run. */
@Immutable
class JarMotion(val fromPart: Double, val ms: () -> Float)
const val JAR_MS = 1050
private val Fall = CubicBezierEasing(.5f, .04f, .86f, .62f)
private val Leave = CubicBezierEasing(.3f, .1f, .6f, 1f)
private val LidUp = CubicBezierEasing(.2f, .7f, .2f, 1f)
private val LidDown = CubicBezierEasing(.6f, 0f, .3f, 1f)

/** [slot] = pile number of the goal, 1.., kept for life. [part] = saved / target, above 1 is full. [hidden] = Hide saldo: frosted glass, no coins. Sticker = JarSticker in [sticker]. */
@Composable
fun Jar(slot: Int, part: Double, ink: PaperInk, modifier: Modifier = Modifier, hidden: Boolean = false, motion: JarMotion? = null, sticker: @Composable (unit: Float) -> Unit) {
    val motion = motion.takeUnless { LocalInspectionMode.current }
    BoxWithConstraints(modifier.fillMaxWidth().aspectRatio(200f / 238f)) {
        val u = maxWidth.value / 200f
        Box(Modifier.fillMaxSize().drawWithCache {
            val unit = size.width / 200f; val dark = ink.dark
            val glassB = plate("toples$dark", unit, 0f, 30f, 208f, 210f) { glassBack(dark) }
            val glassF = plate("kaca$dark", unit, 10f, 32f, 180f, 197f) { glassFront(dark) }
            val lid = plate("tutup", unit, 40f, 2f, 120f, 46f) { lid() }
            val frost = if (hidden) plate("buram$dark", unit, 18f, 38f, 164f, 180f) { val p = pt(INNER); drawPath(p, if (dark) Color(0xFF2A2A2E).copy(.96f) else Color(0xFFECEEF1).copy(.94f)); drawPath(p, if (dark) Color.White.copy(.12f) else Color(0xFF1E2028).copy(.1f), style = Stroke(1f)) } else null
            val pile = if (hidden) emptyList() else CoinPile.of(slot)
            val now = if (hidden) 0 else CoinPile.count(slot, part); val was = if (hidden || motion == null) now else CoinPile.count(slot, motion.fromPart)
            val takes = motion != null && (part < motion.fromPart)
            val again = motion != null && !takes && was >= now && now > 0 // too little for a new coin: the top one drops once more
            val oldN = if (again) now - 1 else was
            // drawn coins, back to front; moving = its turn 0..1, or -1
            val falling = !takes && motion != null
            val list = if (hidden) emptyList() else (CoinPile.visible(pile.take(now)) + (if (falling && oldN < now) CoinPile.visible(pile.take(oldN)) else emptyList()) + (if (again) listOf(pile[now - 1]) else emptyList())).distinct().sortedBy { it.order }
            val news = if (falling) list.filter { it.i >= oldN }.sortedBy { it.i } else emptyList()
            val turn = FloatArray(list.size) { val k = news.indexOf(list[it]); if (k < 0) -1f else k / max(8, news.size).toFloat() }
            val leaving = if (takes) CoinPile.visible(pile.take(was)).filter { it.i >= min(now, was - 1) }.sortedByDescending { it.i } else emptyList()
            val coins = Array(12) { k -> coinBitmap(k / 3, k % 3, dark, unit) }
            fun wall(l: List<JarCoin>): Plate? { if (l.isEmpty()) return null
                fun side(s: Int) = l.filter { it.x * s > 50 }.minOfOrNull { it.y - it.e * 2 } ?: 200f
                val y = min(200f, max(side(1), side(-1))); return plate("dinding$dark${y.toInt()}", unit, 13f, y - 6, 174f, 232 - y) { wallShade(y, dark) } }
            val wallNew = wall(list); val wallOld = if (falling && !again) wall(list.filter { it.i < oldN }) else null
            val inside = Path().apply { addPath(pt(INNER)); addRect(Rect(54f, -60f, 146f, 60f)); transform(androidx.compose.ui.graphics.Matrix().apply { scale(unit, unit) }) }
            onDrawBehind {
                val ms = if (motion == null) Float.MAX_VALUE else motion.ms().let { if (it >= JAR_MS) Float.MAX_VALUE else it }; val run = ms != Float.MAX_VALUE
                with(glassB) { put(unit) }
                clipPath(inside) {
                    list.forEachIndexed { k, c ->
                        if (turn[k] < 0 || !run) coin(coins, c, unit, 0f, 0f, 1f)
                        else {
                            if (again) coin(coins, c, unit, 0f, 0f, 1f)
                            val p = ((ms - 130 - turn[k] * 330) / 380f)
                            if (p >= 0) { val m = 1 - Fall.transform(min(1f, p)); coin(coins, c, unit, -c.x * .86f * m, (24 - c.y) * m, min(1f, p / .22f)) }
                        }
                    }
                    if (run) leaving.forEachIndexed { k, c -> val p = ((ms - 160 - k * 330f / max(8, leaving.size)) / 360f).coerceIn(0f, 1f); if (p < 1) { val m = Leave.transform(p); coin(coins, c, unit, -c.x * .86f * m, (24 - c.y) * m, 1 - ((p - .7f) / .3f).coerceIn(0f, 1f)) } }
                    if (run && !again && motion != null) {
                        wallOld?.let { with(it) { put(unit, 1 - ((ms - 740) / 260f).coerceIn(0f, 1f)) } }
                        wallNew?.let { with(it) { put(unit, ((ms - 460) / 400f).coerceIn(0f, 1f)) } }
                    } else wallNew?.let { with(it) { put(unit) } }
                }
                frost?.let { with(it) { put(unit) } }
                with(glassF) { put(unit) }
                val up = if (!run) 0f else (ms / JAR_MS).let { if (it < .24f) LidUp.transform(it / .24f) else if (it < .6f) 1f else 1 - LidDown.transform((it - .6f) / .4f) }
                if (up == 0f) with(lid) { put(unit) } else withTransform({ translate(0f, -22 * unit * up); rotate(-5 * up, Offset(42 * unit, 30 * unit)) }) { with(lid) { put(unit) } }
            }
        })
        Box(Modifier.offset(0.dp, (99 * u).dp).size(maxWidth, (66 * u).dp).wrapContentSize(unbounded = true), Alignment.Center) { sticker(u) }
    }
}
private fun DrawScope.coin(b: Array<ImageBitmap>, c: JarCoin, unit: Float, dx: Float, dy: Float, alpha: Float) =
    withTransform({ translate((c.x + 100 + dx) * unit, (c.y + dy) * unit); rotate(c.a, Offset.Zero) }) {
        val i = b[c.e * 3 + c.q]; val w = (CW * unit).roundToInt(); val h = (CH * unit).roundToInt()
        drawImage(i, IntOffset.Zero, IntSize(i.width, i.height), IntOffset((-CW / 2 * unit).roundToInt(), (-CH / 2 * unit).roundToInt()), IntSize(w, h), alpha, filterQuality = FilterQuality.Medium)
    }

/**
 * Paper label on the glass: icon over percent. [z] = sticker unit in dp: list = (width / 100) * (.6 k + .4); one goal page = 2.84 * (.4 k + .6), k = font scale.
 * [full] = black label. [percent] null (Hide saldo) = icon only, 18 z.
 */
@Composable
fun JarSticker(z: Float, percent: String?, full: Boolean, text: TextStyle, modifier: Modifier = Modifier, fontScale: Float = 1f, icon: @Composable (sizeDp: Float, tint: Color) -> Unit) {
    val fg = if (full) Color.White else Color(0xFF111112)
    Column(modifier.size((32 * z).dp, (33 * z).dp).drawBehind {
        val w = 32 * z; val h = 33 * z; val r = 4.5f * z
        with(softShadow(w, h, r, listOf(if (full) PaperShade(1f, 3f, 0f, Color.Black.copy(.45f)) else PaperShade(1f, 2f, 0f, Color(0xFF141418).copy(.18f))), "stiker$full")) { draw(w, h) }
        dpSpace {
            ring(0f, 0f, w, h, r, if (full) Color.White.copy(.22f) else Color(0xFF141418).copy(.16f), .5f)
            drawRoundRect(if (full) hGrad(0f, w, 0f to Color(0xFF1A1A1C), .3f to Color(0xFF2D2D31), .66f to Color(0xFF27272A), 1f to Color(0xFF151517)) else hGrad(0f, w, 0f to Color(0xFFEDEDEF), .3f to Color.White, .66f to Color.White, 1f to Color(0xFFE9E9EC)), size = Size(w, h), cornerRadius = CornerRadius(r))
        }
    }, Arrangement.spacedBy((1.25f * z).dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
        icon(if (percent == null) 18 * z else 12.5f * z, fg)
        if (percent != null) { val f = (if (full) 8.7f else 9.2f) * z / fontScale
            BasicText(percent, style = text.copy(fontSize = LocalDensity.current.linearSp(f), lineHeight = 1.em, letterSpacing = (-.03f).em, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TNUM, color = fg), maxLines = 1, softWrap = false) }
    }
}

private const val OUTER = "M48 34V46C48 58 13 58 13 88V194C13 214 46 226 100 226S187 214 187 194V88C187 58 152 58 152 46V34Z"
private const val INNER = "M54 40V48C54 62 20 62 20 90V190C20 205 50 215.5 100 215.5S180 205 180 190V90C180 62 146 62 146 48V40Z"
private fun pt(d: String) = PathParser().parsePathString(d).toPath()
private fun w(a: Float) = Color.White.copy(a)
private fun DrawScope.oval(cx: Float, cy: Float, rx: Float, ry: Float, b: Brush, s: Stroke? = null) = drawOval(b, Offset(cx - rx, cy - ry), Size(rx * 2, ry * 2), style = s ?: androidx.compose.ui.graphics.drawscope.Fill)
private fun solid(c: Color) = androidx.compose.ui.graphics.SolidColor(c)

private fun DrawScope.glassBack(dark: Boolean) {
    val k = Color.Black
    withTransform({ translate(104f, 219f); scale(1f, .17f, Offset.Zero) }) { drawCircle(Brush.radialGradient(0f to k.copy(if (dark) .8f else .34f), .55f to k.copy(if (dark) .5f else .17f), .8f to k.copy(if (dark) .15f else .05f), 1f to k.copy(0f), center = Offset.Zero, radius = 100f), 100f, Offset.Zero) }
    val o = pt(OUTER)
    drawPath(o, if (dark) w(.035f) else Color(0xFFF6F7F9).copy(.55f))
    val a = Color(0xFF23262E); val b = Color(0xFF3A3E48); val c = Color(0xFF50545E); val d = Color(0xFF666A74)
    drawPath(o, if (dark) hGrad(13f, 187f, 0f to w(.4f), .045f to w(.12f), .16f to w(.05f), .5f to w(.03f), .86f to w(.05f), .955f to w(.14f), 1f to w(.36f))
        else hGrad(13f, 187f, 0f to a.copy(.34f), .035f to b.copy(.17f), .1f to c.copy(.085f), .3f to d.copy(.03f), .7f to d.copy(.035f), .9f to c.copy(.09f), .965f to b.copy(.18f), 1f to a.copy(.34f)))
    val l = solid(if (dark) w(.16f) else Color(0xFF1E2028).copy(.16f))
    oval(100f, LY, 80f, 16f, l, Stroke(1f)); oval(100f, 35f, 52f, 7f, l, Stroke(1f))
}
private fun DrawScope.glassFront(dark: Boolean) {
    val s = Color(0xFF2A2D36); val ca = if (dark) .4f else .85f
    drawPath(pt("M13 190C13 214 46 226 100 226S187 214 187 194V190C187 205 150 215.5 100 215.5S13 205 13 190Z"), if (dark) vGrad(204f, 226f, 0f to w(.03f), .5f to w(.1f), 1f to w(.26f)) else vGrad(204f, 226f, 0f to s.copy(.05f), .45f to s.copy(.12f), 1f to s.copy(.3f)))
    drawPath(pt("M22 200C36 212 66 218.5 100 218.5S164 212 178 200"), Color.White, ca, Stroke(1.6f, cap = StrokeCap.Round))
    val g = vGrad(74f, 196f, 0f to w(0f), .12f to w(if (dark) .36f else .85f), .75f to w(if (dark) .16f else .45f), 1f to w(0f))
    drawPath(pt("M27 92C27 80 33 75 40 72C36 78 35.5 84 35.5 92V182C35.5 188 35.5 190 37 194C30 191 27 188 27 183Z"), g)
    drawLine(g, Offset(171f, 90f), Offset(171f, 184f), 2.6f, StrokeCap.Round)
    drawPath(pt("M46 62C38 65 28 69 24 76"), Color.White, ca, Stroke(1.6f, cap = StrokeCap.Round))
    drawPath(pt(OUTER), if (dark) w(.46f) else Color(0xFF1E2028).copy(.3f), style = Stroke(1f))
}
private fun DrawScope.lid() {
    fun c(v: Long) = Color(v)
    drawPath(pt("M42 14V36C42 41 66 45.5 100 45.5S158 41 158 36V14Z"), hGrad(42f, 158f, 0f to c(0xFF0A0A0B), .1f to c(0xFF2B2B2E), .22f to c(0xFF77787D), .32f to c(0xFF3A3A3D), .6f to c(0xFF141415), .85f to c(0xFF202022), .93f to c(0xFF4A4A4E), 1f to c(0xFF0B0B0C)))
    drawPath(pt("M42 33C42 38 66 42.5 100 42.5S158 38 158 33M42 30C42 35 66 39.5 100 39.5S158 35 158 30"), w(.1f), style = Stroke(.8f))
    oval(100f, 14f, 58f, 9.5f, Brush.linearGradient(0f to c(0xFF3D3D41), .5f to c(0xFF232326), 1f to c(0xFF18181A), start = Offset(60f, 4f), end = Offset(140f, 20f)))
    drawPath(pt("M42.5 14.5C43 19.5 68 23.5 100 23.5S157 19.5 157.5 14.5"), w(.32f), style = Stroke(.8f))
    drawRoundRect(Color.Black, Offset(78f, 12.2f), Size(44f, 3.8f), CornerRadius(1.9f))
    drawLine(w(.28f), Offset(80f, 16.2f), Offset(120f, 16.2f), .7f)
}
/** The glass wall gets darker beside the coins, from the top of the pile [y] down. */
private fun DrawScope.wallShade(y: Float, dark: Boolean) {
    val s = Color(0xFF16181E)
    drawIntoLayer {
        drawRect(hGrad(20f, 180f, 0f to s.copy(if (dark) .5f else .28f), .13f to s.copy(if (dark) .2f else .12f), .3f to s.copy(0f), .72f to s.copy(0f), .9f to s.copy(if (dark) .25f else .16f), 1f to s.copy(if (dark) .6f else .46f)), Offset(13f, y - 6), Size(174f, 232 - y))
        drawRect(vGrad(y, y + 20, 0f to w(0f), 1f to Color.White), Offset(0f, y - 8), Size(200f, 246 - y), blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
    }
}
private inline fun DrawScope.drawIntoLayer(b: DrawScope.() -> Unit) { val c = drawContext.canvas; c.saveLayer(Rect(0f, 0f, 200f, 238f), androidx.compose.ui.graphics.Paint()); b(); c.restore() }

// --- coin ---
private const val CW = 46f
private const val CH = 34f
private fun coinBitmap(e: Int, q: Int, dark: Boolean, unit: Float) = PaperCache.get("koin$e$q$dark$unit") { Density(unit * 2, 1f).bake(CW, CH) { withOrigin(CW / 2, CH / 2) { coinDraw(e, q, dark) } } }
private fun bell(x: Float, m: Float, s: Float) = exp(-((x - m) / s) * ((x - m) / s))
private val Face = listOf(listOf(0xFFB4B5BA, 0xFFFBFBFC, 0xFFDFE0E3, 0xFFC6C7CB, 0xFFEEEEF0), listOf(0xFFC2C3C8, 0xFFECEDED, 0xFFF6F6F7, 0xFFD2D3D7, 0xFFE2E3E6), listOf(0xFFA6A7AD, 0xFFE6E6E9, 0xFFCFD0D4, 0xFFBCBDC2, 0xFFE2E2E5))
private val FaceD = listOf(listOf(0xFF85868C, 0xFFF4F4F6, 0xFFC3C4C9, 0xFF94959B, 0xFFD9DADE), listOf(0xFF96979D, 0xFFDCDDE0, 0xFFEEEEF1, 0xFFA5A6AC, 0xFFC9CACF), listOf(0xFF76777D, 0xFFD3D4D8, 0xFFB0B1B7, 0xFF85868C, 0xFFC3C4C9))
private fun DrawScope.coinDraw(e: Int, q: Int, d: Boolean) {
    val y = R * RY[e]
    oval(.5f, 2.2f, R + .4f, y + 1.4f, solid(Color.Black.copy(if (d) .5f else .3f)))
    val rim = Array(61) { i -> // milled edge: light bands on a cylinder, every second tooth darker
        val a = -PI.toFloat() / 2 + (i + q * .6f) / 60 * PI.toFloat(); val x = sin(a).coerceIn(-1f, 1f)
        val b = if (d) .3f + .66f * bell(x, -.42f, .26f) + .12f * bell(x, .1f, .5f) + .4f * bell(x, .74f, .12f) - .12f * bell(x, -1f, .13f)
            else .45f + .46f * bell(x, -.4f + q * .03f, .3f) + .12f * bell(x, .2f, .4f) + .3f * bell(x, .74f, .13f) - .2f * bell(x, 1f, .1f) - .16f * bell(x, -1f, .14f)
        val v = ((b * (1 + (q - 1) * .05f) + (if (i % 2 == 1) .06f else -.08f) * cos(a) * (if (d) .7f else 1f)).coerceIn(.04f, 1f) * 255).roundToInt()
        (x + 1) / 2 to Color(v, v, min(255, v + 2)) }
    for (i in 1..60) if (rim[i].first < rim[i - 1].first) rim[i] = rim[i - 1].first to rim[i].second
    val side = Path().apply { moveTo(-R, 0f); arcTo(Rect(-R, -y, R, y), 180f, -180f, false); lineTo(R, -T); lineTo(-R, -T); close() }
    drawPath(side, hGrad(-R, R, *rim))
    drawArc(Color(0xFF0C0C0E).copy(.6f), 0f, 180f, false, Offset(-R, -y - .2f), Size(2 * R, 2 * y), style = Stroke(.6f))
    val f = (if (d) FaceD else Face)[q].map { Color(it) }
    oval(0f, -T, R, y, Brush.linearGradient(f, Offset(-R, -6f), Offset(R, 6f)))
    drawArc(hGrad(-R, R, 0f to w(.1f), .28f to w(if (d) .75f else 1f), .55f to w(.25f), .87f to w(if (d) .5f else .8f), 1f to w(.05f)), 0f, 180f, false, Offset(-R, -T + .4f - y), Size(2 * R, 2 * y), style = Stroke(.6f))
    oval(0f, -T + .2f, R - 2.4f, y * .87f, solid(Color(0xFF141418).copy(.3f)), Stroke(.5f))
}
