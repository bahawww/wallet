package com.ivy.ui.kit.benda

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.ivy.ui.kit.linearSp
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/** Stack of notes for what is left. Count and height can only grow when the money grows. */
@Immutable
class NoteStack(val count: Int, val firstRed: Int, val front: Float, val step: Float, val thousands: Int) {
    /** Top edge of note [i] (0 = front) in units; the pocket's lip is at 82. */
    fun top(i: Int) = LIP - front - i * step

    companion object {
        const val LIP = 82f
        /** [left] and [limit] in rupiah (convert other currencies first). */
        fun of(left: Double, limit: Double): NoteStack {
            if (left <= 0 || limit <= 0) return NoteStack(0, 0, 0f, 0f, 0)
            val d = floor(left / 50_000).toInt()
            val n = if (d < 1) 1 else min(18, if (d < 6) d else 5 + ceil((d - 5) / 2.0).toInt()) // first 250 thousand in fifties, then hundreds
            val r = min(1.0, left / limit).toFloat()
            val f = if (r < .03f) 8 + 100 * r else 24 + 8 * r
            val h = max(f + 1.2f * (n - 1), min(f + 7.6f * (n - 1), 10 + 66 * r.pow(.4f)))
            val v = if (d > 0) 50 else intArrayOf(20, 10, 5, 2).firstOrNull { left >= it * 1000 } ?: 1
            return NoteStack(n, n - max(0, (d - 5) shr 1), f, if (n > 1) (h - f) / (n - 1) else 0f, v)
        }
    }
}

/** What the notes do. ms = time since the start, Float.MAX_VALUE = at rest. */
@Immutable
class NoteMotion(val ms: () -> Float, val enterIndex: Int = -1, val from: Pair<Double, Double>? = null)
/** First visit: enterIndex = place in the grid. Longest run 850 ms. Change: from = old (left, limit); starts 240 ms after the screen, up to 760 ms. */
const val NOTES_ENTER_MS = 850; const val NOTES_CHANGE_MS = 760

/**
 * Budget envelope, 180 : 210. [left] below 0 = "Over" slip. [hidden] = Hide saldo: eye slip ([eye] = 22 unit icon painter slot).
 * [seed] keeps the tilt of its notes: one fixed number for each budget (layar/budget.md). [fiber] = drawable kertas_serat (192 px, shown 96 dp).
 * [lift] 0..1 pressed: notes rise 5 units (320 ms). [face]: text on the pocket, inset 54 % top, 8.5 % sides, 7.5 % bottom, bottom aligned.
 */
@Composable
fun Envelope(
    left: Double, limit: Double, seed: Int, ink: PaperInk, text: TextStyle, overLabel: String, fiber: ImageBitmap, modifier: Modifier = Modifier,
    hidden: Boolean = false, lift: () -> Float = { 0f }, motion: NoteMotion? = null, eye: @Composable () -> Unit = {}, face: @Composable BoxScope.() -> Unit,
) {
    val m = rememberTextMeasurer(); val motion = motion.takeUnless { LocalInspectionMode.current }
    BoxWithConstraints(modifier.fillMaxWidth().aspectRatio(180f / 210f)) {
        val u = maxWidth.value / 180f
        Box(Modifier.fillMaxSize().drawWithCache {
            val unit = size.width / 180f
            val back = plate("amplop${ink.dark}", unit, -20f, 12f, 220f, 224f) { backPart(ink.dark) }
            val front = frontPart(ink.dark, unit, density, fiber)
            val now = if (hidden || left < 0) null else NoteStack.of(left, limit)
            val old = motion?.from?.takeIf { it.first >= 0 && !hidden }?.let { NoteStack.of(it.first, it.second) }
            fun img(s: NoteStack, i: Int) = if (i == 0) noteBitmap(Note.Front, ink.dark, unit * 2, if (s.front < 20) 0 else s.thousands, m, text, fontScale)
                else noteBitmap(if (i >= max(5, s.firstRed)) Note.Red else Note.Blue, ink.dark, unit, 0, m, text, fontScale)
            val notes = now?.let { s -> List(s.count) { img(s, it) } }
            val gone = if (now != null && old != null && old.count > now.count) List(old.count - now.count) { img(old, now.count + it) } else null
            val over = if (left < 0 && !hidden) m.measure(overLabel, text.copy(fontSize = linearSp(19 * unit / density / fontScale), letterSpacing = (-.03f).em, fontWeight = FontWeight.SemiBold, color = Color(0xFF111112)), maxLines = 1, softWrap = false) else null
            onDrawBehind {
                with(back) { put(unit) }
                val rise = -5 * lift(); val ms = motion?.ms?.invoke() ?: Float.MAX_VALUE
                if (now != null && notes != null) {
                    gone?.let { for (j in it.indices.reversed()) { val i = now.count + j; note(it[j], old!!, i, seed, unit, rise + (DEEP - old.top(i)) * ease(ms - (old.count - 1 - i) * 14)) } }
                    for (i in notes.indices.reversed()) {
                        val dy = when {
                            motion == null || ms == Float.MAX_VALUE -> 0f
                            motion.enterIndex >= 0 -> 74 * (1 - ease(ms - min(motion.enterIndex, 5) * 45 - max(0, 7 - i) * 18 - 100))
                            motion.from != null -> if (old != null && i < old.count) (old.top(i) - now.top(i)) * (1 - ease(ms)) else (DEEP - now.top(i)) * (1 - ease(ms - (i - (old?.count ?: 0)) * 14))
                            else -> 0f
                        }
                        note(notes[i], now, i, seed, unit, rise + dy)
                    }
                } else {
                    val dy = if (motion != null && ms != Float.MAX_VALUE) (if (motion.enterIndex >= 0) 74 * (1 - ease(ms - min(motion.enterIndex, 5) * 45 - 226)) else if (over != null && (motion.from?.first ?: -1.0) >= 0) 62 * (1 - ease(ms)) else 0f) else 0f
                    withTransform({ scale(unit, unit, Offset.Zero); translate(0f, rise + dy); if (over != null) rotate(-2.5f, Offset(90f, 70f)) }) { slip(ink.dark) }
                    if (over != null) withTransform({ translate(0f, (rise + dy) * unit); rotate(-2.5f, Offset(90f * unit, 70f * unit)) }) { textBase(over, 90f * unit / density, 69.5f * unit / density) }
                }
                with(front) { put(unit) }
            }
        })
        if (hidden) Box(Modifier.padding(start = (79 * u).dp, top = (51.5f * u).dp)) { eye() }
        Box(Modifier.fillMaxSize().padding(start = (15.3f * u).dp, end = (15.3f * u).dp, top = (113.4f * u).dp, bottom = (13.5f * u).dp), Alignment.BottomStart, content = face)
    }
}
private const val DEEP = NoteStack.LIP + 30
private fun ease(ms: Float) = PaperEase.transform((ms / 520f).coerceIn(0f, 1f))
private fun rnd(a: Int, b: Int): Float { val x = sin(a * 91.7 + b * 37.3 + 4.1) * 43758.5453; return (x - floor(x)).toFloat() }

private fun DrawScope.note(b: ImageBitmap, s: NoteStack, i: Int, seed: Int, unit: Float, dy: Float) {
    val x = 13 + (rnd(i, seed) - .5f) * 5; val y = s.top(i) + dy
    val a = (rnd(i + 9, seed) - .5f) * (if (i > 0) min(3.2f, .5f + s.step * .45f) else 1.2f)
    val p = -NOTE_PAD * unit * if (i == 0) 2 else 1
    withTransform({ translate(x * unit, y * unit); rotate(a, Offset(77 * unit, 60 * unit)); if (i == 0) scale(.5f, .5f, Offset.Zero) }) { // front note is baked at 2x
        drawImage(b, IntOffset.Zero, IntSize(b.width, b.height), IntOffset(p.roundToInt(), p.roundToInt()), IntSize(b.width, b.height), filterQuality = FilterQuality.Medium)
    }
}

private fun path(d: String) = PathParser().parsePathString(d).toPath()
private const val LIP_CURVE = "H44C62 82 66 104 90 104S118 82 136 82H172"
private const val FRONT = "M0 90Q0 82 8 82${LIP_CURVE}Q180 82 180 90V196Q180 210 166 210H14Q0 210 0 196Z"
private const val FLAP = "M4 88L79 20Q90 11 101 20L176 88Z"
private const val LINING = "M16 86L82.5 27.5Q90 21.5 97.5 27.5L164 86Z"
private const val FOLD = "M1.8 88.5H42.5C60.5 88.5 65 110.5 90 110.5S119.5 88.5 137.5 88.5H178.2"


private fun DrawScope.backPart(dark: Boolean) {
    val body = rrect(0f, 81.9f, 180f, 210f, 12.6f); val s = Color(0xFF141418)
    if (dark) ring(0f, 81.9f, 180f, 210f, 12.6f, Color.White.copy(.15f), .5f)
    else { blurred(body, PaperShade(14f, 22f, -8f, s.copy(.2f))); blurred(body, PaperShade(1f, 2f, 0f, s.copy(.12f))); ring(0f, 81.9f, 180f, 210f, 12.6f, s.copy(.07f), .5f) }
    val flap = path(FLAP); val lin = path(LINING)
    drawPath(flap, vGrad(14.3f, 88f, 0f to Color(if (dark) 0xFF2B2B2F else 0xFFF1F1F3), 1f to Color(if (dark) 0xFF1A1A1D else 0xFFDCDCE0)))
    drawPath(flap, PaperInk.of(dark).edge, style = Stroke(.6f))
    val d1 = Color(if (dark) 0xFF101012 else 0xFF3A3A3E); val d2 = Color(if (dark) 0xFF050506 else 0xFF161618)
    drawPath(lin, vGrad(23.5f, 86f, 0f to d1, 1f to d2))
    clipPath(lin) { var c = -170f; while (c < 180) { drawLine(Color.White.copy(.09f), Offset(c, 88f), Offset(c + 68, 20f), .5f); c += 7.071f } } // 45 degree hatch, 5 apart
    drawPath(lin, if (dark) Color.Black.copy(.5f) else Color(0xFF14141A).copy(.13f), style = Stroke(.8f))
    drawPath(path("M2 92Q2 82 10 82H170Q178 82 178 92V180H2Z"), vGrad(82f, 180f, 0f to d1, 1f to d2))
}

private fun frontPart(dark: Boolean, unit: Float, density: Float, fiber: ImageBitmap) = plate("saku$dark", unit, -1f, 77f, 182f, 134f) {
    fun a(v: Long) = Color(v)
    val f = path(FRONT)
    drawRect(vGrad(78f, 108f, 0f to Color.Black.copy(.001f), 1f to Color.Black.copy(.24f)), Offset(4f, 78f), androidx.compose.ui.geometry.Size(172f, 30f)) // shade of the lip on the notes
    drawPath(f, if (dark) vGrad(82f, 210f, 0f to a(0xFF313135), .42f to a(0xFF28282B), .93f to a(0xFF1E1E21), 1f to a(0xFF1A1A1D)) else vGrad(82f, 210f, 0f to a(0xFFFCFCFC), .42f to a(0xFFF5F5F6), .93f to a(0xFFEBEBED), 1f to a(0xFFDCDCE0)))
    drawPath(f, if (dark) Color.Black.copy(.5f) else Color(0xFF14141A).copy(.16f), style = Stroke(.8f))
    drawPath(path("M1 90.3Q1 83 8 83H44C62 83 66 105 90 105S118 83 136 83H172Q179 83 179 90.3"), Color.White, if (dark) .24f else 1f, Stroke(1f))
    val l = path(FOLD)
    drawPath(l, if (dark) Color.Black.copy(.5f) else Color(0xFF14141A).copy(.13f), style = Stroke(.7f))
    withOrigin(0f, .8f) { drawPath(l, if (dark) Color.White.copy(.1f) else Color.White, style = Stroke(.7f)) }
    // paper fibre: 192 px tile shown at 96 dp, over everything of the pocket area
    val k = 96f * density / 192f / unit
    clipPath(Path().set(rrect(0f, 81.9f, 180f, 210f, 7.92f, 14.04f))) {
        withTransform({ translate(0f, 81.9f); scale(k, k, Offset.Zero) }) { drawRect(ShaderBrush(ImageShader(fiber, TileMode.Repeated, TileMode.Repeated)), size = androidx.compose.ui.geometry.Size(180 / k, 130 / k)) }
    }
}
