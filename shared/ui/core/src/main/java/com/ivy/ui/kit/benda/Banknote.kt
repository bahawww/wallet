package com.ivy.ui.kit.benda

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.em
import com.ivy.ui.kit.linearSp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/* Banknote, 154 x 74 units (1 unit = envelope width / 180). Blue-grey = 50 thousand and smaller, red-grey = 100 thousand.
   Front note: medallion, rosette and its value. Notes behind: only the wave band on top, the rest is never seen. */
internal const val NOTE_W = 154f
internal const val NOTE_H = 74f
internal const val NOTE_PAD = 2f // room around the note in the bitmap

enum class Note { Front, Blue, Red }

private fun spin(cx: Float, cy: Float, r: Float, a: Float, m: Int, f: Float, p: Path) {
    for (i in 0..144) { val t = i / 72f * PI.toFloat(); val q = r * (1 + a * cos(m * t + f)); val x = cx + q * cos(t); val y = cy + q * sin(t); if (i == 0) p.moveTo(x, y) else p.lineTo(x, y) }
    p.close()
}
private fun wave(y: Float, a: Float, l: Float, f: Float, step: Float, p: Path) {
    var x = 5f; while (x <= NOTE_W - 5) { val v = y + a * sin(x / l + f); if (x == 5f) p.moveTo(x, v) else p.lineTo(x, v); x += step }
}
private const val PIf = PI.toFloat()
private val Band by lazy { Path().apply { for (i in 0..3) wave(5.4f, 1.9f, 2.4f, i * PIf / 2, 1.6f, this) } }
private val Rosette by lazy { Path().apply { for (i in 0..9) { spin(77f, 37f, 23.5f, .16f, 12, i * PIf / 5, this); spin(77f, 37f, 29f, .05f, 24, i * PIf / 5, this) } } }
private val Medal by lazy { Path().apply { for (i in 0..7) spin(77f, 37f, 11.5f, .55f, 8, i * PIf / 4, this) } }
private val Back by lazy { Path().apply { for (i in 0..15) wave(11 + i * 2.6f, 2.6f, 11f, i * .35f, 7f, this) } }

/** Baked note, shared by every envelope of the same size. [unit] = bitmap px per unit (the front note is baked at twice the screen size: fine lines stay sharp when turned). [thousands] = value printed on the front note (50, 20, 10, 5, 2, 1), 0 = none. */
internal fun noteBitmap(kind: Note, dark: Boolean, unit: Float, thousands: Int, measurer: TextMeasurer, text: TextStyle, fontScale: Float): ImageBitmap =
    PaperCache.get("uang$kind$dark$unit/$thousands") {
        Density(unit, 1f).bake(NOTE_W + 2 * NOTE_PAD, NOTE_H + 2 * NOTE_PAD) { withOrigin(NOTE_PAD, NOTE_PAD) { note(kind, dark) } }.also { b ->
            if (thousands > 0) {
                val g = if (dark) Color(0xFF23364A) else Color(0xFF3F5670)
                val c = androidx.compose.ui.graphics.drawscope.CanvasDrawScope()
                val d = Density(1f, fontScale)
                fun st(v: Float, ls: Float) = text.copy(fontSize = d.linearSp(v * unit / d.fontScale), letterSpacing = ls.em, fontWeight = FontWeight.SemiBold, color = g)
                c.draw(d, androidx.compose.ui.unit.LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(b), Size(b.width.toFloat(), b.height.toFloat())) {
                    fun put(s: String, x: Float, y: Float, ax: Float, v: Float, ls: Float) { val t = measurer.measure(s, st(v, ls), density = d, maxLines = 1, softWrap = false); textBase(t, (x + NOTE_PAD) * unit, (y + NOTE_PAD) * unit, ax) }
                    put("$thousands", 77f, 41.7f, .5f, 13f, -.04f); put("$thousands.000", 7.5f, 21f, 0f, 11.5f, -.03f); put("$thousands.000", NOTE_W - 7.5f, 21f, 1f, 11.5f, -.03f)
                }
            }
        }
    }

private fun DrawScope.note(kind: Note, dark: Boolean) {
    val c = if (kind == Note.Red) { if (dark) listOf(0xFFACA3A3, 0xFFC9C1C1, 0xFF9C9393) else listOf(0xFFE6DEDD, 0xFFF4EFEE, 0xFFDACFCE) }
        else if (dark) listOf(0xFF9DA7B2, 0xFFC1C9D2, 0xFF8D98A5) else listOf(0xFFDFE5EC, 0xFFF2F5F8, 0xFFD2DAE3)
    val g = if (dark) Color(0xFF23364A) else Color(0xFF3F5670)
    drawRoundRect(Color.Black.copy(.17f), Offset(-.6f, .9f), Size(NOTE_W + 1.2f, NOTE_H), CornerRadius(3f))
    // objectBoundingBox gradient (0,0) to (1,.25): its lines lean with the box
    val nx = 1f / NOTE_W; val ny = .25f / NOTE_H; val n2 = (nx * nx + ny * ny); val len = 1.0625f / n2
    drawRoundRect(Brush.linearGradient(0f to Color(c[0]), .45f to Color(c[1]), 1f to Color(c[2]), start = Offset.Zero, end = Offset(nx * len, ny * len)), size = Size(NOTE_W, NOTE_H), cornerRadius = CornerRadius(2.6f))
    val fine = Stroke(.3f); val line = Stroke(.32f)
    if (kind == Note.Front) drawPath(Back, g, .3f, fine)
    drawPath(Band, g, .62f, line)
    if (kind == Note.Front) { drawCircle(Color(c[1]), 29.5f, Offset(77f, 37f)); drawPath(Medal, g, .3f, fine); drawPath(Rosette, g, .62f, line) }
    drawRoundRect(g, Offset(.35f, .35f), Size(NOTE_W - .7f, NOTE_H - .7f), CornerRadius(2.3f), Stroke(.5f), .45f)
}

/** Small white slip instead of money: "Over" when the budget is exceeded, the eye-off icon when amounts are hidden. 102 x 60 units. */
internal fun DrawScope.slip(dark: Boolean) {
    drawRoundRect(Color.Black.copy(.22f), Offset(39f, 47f), Size(102f, 60f), CornerRadius(4f))
    drawRoundRect(if (dark) Color(0xFFE6E6EA) else Color.White, Offset(39f, 46f), Size(102f, 60f), CornerRadius(4f))
    drawRoundRect(Color(0xFF141418).copy(.16f), Offset(39f, 46f), Size(102f, 60f), CornerRadius(4f), Stroke(.6f))
}
