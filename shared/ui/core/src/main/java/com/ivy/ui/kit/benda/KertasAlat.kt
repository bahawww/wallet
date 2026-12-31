package com.ivy.ui.kit.benda

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.ceil
import kotlin.math.roundToInt

/* Shared by the paper objects (SpiralPaper .. LoanTicket). Internal. All geometry is in dp units: dpSpace {} scales the canvas. */

/** [isInSheet]: on a dark sheet the paper is as light as its tiles. */
@Immutable
class PaperInk(val dark: Boolean, isInSheet: Boolean = false) {
    val bg = if (dark) Color.Black else Color.White
    val on = if (dark) Color(0xFFF4F4F5) else Color(0xFF111112)
    val on2 = if (dark) Color(0xFFA0A0A7) else Color(0xFF68686E)
    val on3 = if (dark) Color(0xFF55555B) else Color(0xFFB4B4BA)
    val on4 = if (dark) Color(0xFF6E6E75) else Color(0xFF8A8A90)
    val sel = if (dark) Color(0xFF262629) else Color(0xFFECECEF)
    val ln = if (dark) Color.White.copy(.1f) else Color(0xFF151719).copy(.1f)
    val pri = if (dark) Color(0xFFF4F4F5) else Color(0xFF151516)
    val onpri = if (dark) Color(0xFF111112) else Color.White
    val paper = if (dark) Color(if (isInSheet) 0xFF2B2B2F else 0xFF1B1B1E) else Color.White
    val paper2 = if (dark) Color(0xFF121214) else Color(0xFFFBFBFC)
    val edge = if (dark) Color.White.copy(.13f) else Color(0xFF151719).copy(.12f)
    val tile = if (dark) Color(0xFF2C2C30) else Color.White

    companion object {
        val Light = PaperInk(false)
        val Dark = PaperInk(true)
        private val DarkSheet = PaperInk(true, isInSheet = true)
        fun of(dark: Boolean, isInSheet: Boolean = false) = when {
            !dark -> Light
            isInSheet -> DarkSheet
            else -> Dark
        }
    }
}

/** The clock of an object that does not move. */
internal val AtRest: () -> Float = { Float.MAX_VALUE }

/**
 * Clock in ms for NoteMotion, JarMotion, LoanTicket.tear, DailyBars.draw: 0 to [total], then at rest. Starts again when [key] changes.
 * At rest from the first frame when [play] is false and in previews and snapshots.
 */
@Composable
fun rememberObjectClock(key: Any?, total: Int, play: Boolean = true, wait: Int = 0): () -> Float {
    val runs = play && !LocalInspectionMode.current
    val time = remember(key) { Animatable(if (runs) 0f else Float.MAX_VALUE) }
    LaunchedEffect(key) {
        if (time.value < total) { time.animateTo(total.toFloat(), tween(total, wait, LinearEasing)); time.snapTo(Float.MAX_VALUE) }
    }
    return { time.value }
}

/** One CSS box-shadow, in dp. */
@Immutable
internal class PaperShade(val dy: Float, val blur: Float, val spread: Float, val color: Color)

internal inline fun DrawScope.dpSpace(block: DrawScope.() -> Unit) {
    val d = density
    withTransform({ scale(d, d, Offset.Zero) }, block)
}

internal fun rrect(l: Float, t: Float, r: Float, b: Float, tl: Float, br: Float = tl) =
    RoundRect(l, t, r, b, CornerRadius(tl), CornerRadius(tl), CornerRadius(br), CornerRadius(br))

internal fun Path.set(r: RoundRect): Path { reset(); addRoundRect(r); return this }

/** Bitmap of [w] x [h] dp drawn once. */
internal fun Density.bake(w: Float, h: Float, draw: DrawScope.() -> Unit): ImageBitmap {
    val bw = ceil(w * density).toInt().coerceAtLeast(1)
    val bh = ceil(h * density).toInt().coerceAtLeast(1)
    val b = ImageBitmap(bw, bh)
    CanvasDrawScope().draw(this, LayoutDirection.Ltr, Canvas(b), Size(bw.toFloat(), bh.toFloat())) { dpSpace(draw) }
    return b
}

/** Bitmaps shared by all objects of the same look and size. UI thread only. */
object PaperCache {
    private const val MAX_BYTES = 32 * 1024 * 1024
    private val map = LinkedHashMap<Any, ImageBitmap>(16, .75f, true)
    private var bytes = 0
    fun get(key: Any, make: () -> ImageBitmap): ImageBitmap = map[key] ?: make().also {
        map[key] = it
        bytes += it.width * it.height * 4
        val i = map.entries.iterator()
        while (bytes > MAX_BYTES && map.size > 1) { val e = i.next(); bytes -= e.value.width * e.value.height * 4; i.remove() }
    }
    fun clear() { map.clear(); bytes = 0 } // call from onTrimMemory
}

/** Blurred round rect. Only for bitmaps (inside bake). Sigma = CSS blur / 2. */
internal fun DrawScope.blurred(r: RoundRect, s: PaperShade) {
    val p = Path().apply {
        val g = s.spread
        addRoundRect(RoundRect(r.left - g, r.top - g + s.dy, r.right + g, r.bottom + g + s.dy,
            grow(r.topLeftCornerRadius, g), grow(r.topRightCornerRadius, g), grow(r.bottomRightCornerRadius, g), grow(r.bottomLeftCornerRadius, g)))
    }
    drawIntoCanvas { it.drawPath(p, Paint().apply { color = s.color; if (s.blur > 0) blurMask(s.blur / 2) }) }
}
private fun grow(c: CornerRadius, g: Float) = CornerRadius((c.x + g).coerceAtLeast(0f))

/** CSS inset shadow of [r]. Only for bitmaps. */
internal fun DrawScope.innerShade(r: RoundRect, s: PaperShade) = drawIntoCanvas { c ->
    c.save()
    c.clipPath(Path().apply { addRoundRect(r) }, ClipOp.Intersect)
    val hole = Path().apply {
        fillType = PathFillType.EvenOdd
        addRect(Rect(r.left - 40, r.top - 40, r.right + 40, r.bottom + 40))
        addRoundRect(RoundRect(r.left + s.spread, r.top + s.spread + s.dy, r.right - s.spread, r.bottom - s.spread + s.dy, grow(r.topLeftCornerRadius, -s.spread)))
    }
    c.drawPath(hole, Paint().apply { color = s.color; if (s.blur > 0) blurMask(s.blur / 2) })
    c.restore()
}

/**
 * Soft shadow of a round rect of any size: a small baked nine patch. [w] x [h] = the box in dp, top left at 0,0.
 * Falls back to a full bake when the box is too small to stretch.
 */
internal fun Density.softShadow(w: Float, h: Float, radius: Float, shades: List<PaperShade>, tag: String): SoftShadow {
    val m = shades.maxOf { it.blur * 1.5f + kotlin.math.abs(it.dy) + it.spread.coerceAtLeast(0f) } + 1
    val half = m + radius + shades.maxOf { it.blur * 1.5f - it.spread.coerceAtMost(0f) + kotlin.math.abs(it.dy) }
    val patch = w >= 2 * (half - m) + 2 && h >= 2 * (half - m) + 2
    val bw = if (patch) 2 * half + 2 else w + 2 * m
    val bh = if (patch) 2 * half + 2 else h + 2 * m
    val img = PaperCache.get("sh$tag/$density/${if (patch) radius else "$w/$h/$radius"}") {
        bake(bw, bh) { val r = rrect(m, m, bw - m, bh - m, radius); shades.forEach { blurred(r, it) } }
    }
    return SoftShadow(img, m, half, patch)
}

internal class SoftShadow(private val img: ImageBitmap, private val m: Float, private val half: Float, private val patch: Boolean) {
    internal fun canDrawAt(w: Float, h: Float): Boolean =
        patch && w >= 2 * (half - m) + 2 && h >= 2 * (half - m) + 2

    /** Call in px space. x, y, w, h in dp. */
    fun DrawScope.draw(w: Float, h: Float, x: Float = 0f, y: Float = 0f, alpha: Float = 1f) {
        val d = density
        val l = ((x - m) * d).roundToInt(); val t = ((y - m) * d).roundToInt()
        if (!patch) { drawImage(img, topLeft = Offset(l.toFloat(), t.toFloat()), alpha = alpha); return }
        val c = (half * d).roundToInt()
        val r = ((x + w + m) * d).roundToInt(); val b = ((y + h + m) * d).roundToInt()
        val sx0 = 0; val sx2 = img.width - c; val sy2 = img.height - c
        for (j in 0..2) for (i in 0..2) {
            val sx = if (i == 0) sx0 else if (i == 1) c else sx2
            val sy = if (j == 0) 0 else if (j == 1) c else sy2
            val sw = if (i == 1) sx2 - c else c; val sh = if (j == 1) sy2 - c else c
            val dx = if (i == 0) l else if (i == 1) l + c else r - c
            val dy = if (j == 0) t else if (j == 1) t + c else b - c
            val dw = if (i == 1) r - l - 2 * c else c; val dh = if (j == 1) b - t - 2 * c else c
            if (dw > 0 && dh > 0) drawImage(img, IntOffset(sx, sy), IntSize(sw, sh), IntOffset(dx, dy), IntSize(dw, dh), alpha, filterQuality = FilterQuality.Low)
        }
    }

    /**
     * Draws a full-baked shadow stretched/shrunk vertically to [targetH] dp while keeping the top
     * shadow anchored at [y] and the bottom shadow anchored at [y] + [targetH] (never shifting
     * the top edge upward into a dark smudge).
     */
    internal fun DrawScope.drawVerticalStretch(
        w: Float,
        targetH: Float,
        x: Float = 0f,
        y: Float = 0f,
        alpha: Float = 1f,
    ) {
        if (canDrawAt(w, targetH)) {
            draw(w, targetH, x, y, alpha)
            return
        }
        val d = density
        val l = ((x - m) * d).roundToInt()
        val t = ((y - m) * d).roundToInt()
        val dstH = ((targetH + 2f * m) * d).roundToInt().coerceAtLeast(1)
        val srcW = img.width
        val srcH = img.height
        val dstW = ((w + 2f * m) * d).roundToInt().coerceAtLeast(1)
        if (dstH >= srcH) {
            val topSrc = srcH / 2
            val botSrc = srcH - topSrc
            val midDst = dstH - srcH
            if (topSrc > 0) {
                drawImage(img, IntOffset(0, 0), IntSize(srcW, topSrc), IntOffset(l, t), IntSize(dstW, topSrc), alpha, filterQuality = FilterQuality.Low)
            }
            if (midDst > 0) {
                drawImage(img, IntOffset(0, topSrc), IntSize(srcW, 1), IntOffset(l, t + topSrc), IntSize(dstW, midDst), alpha, filterQuality = FilterQuality.Low)
            }
            if (botSrc > 0) {
                drawImage(img, IntOffset(0, topSrc), IntSize(srcW, botSrc), IntOffset(l, t + topSrc + midDst), IntSize(dstW, botSrc), alpha, filterQuality = FilterQuality.Low)
            }
        } else {
            val topDst = dstH / 2
            val botDst = dstH - topDst
            if (topDst > 0) {
                drawImage(img, IntOffset(0, 0), IntSize(srcW, topDst), IntOffset(l, t), IntSize(dstW, topDst), alpha, filterQuality = FilterQuality.Low)
            }
            if (botDst > 0) {
                drawImage(img, IntOffset(0, srcH - botDst), IntSize(srcW, botDst), IntOffset(l, t + topDst), IntSize(dstW, botDst), alpha, filterQuality = FilterQuality.Low)
            }
        }
    }
}

/** 1 dp (or [width]) ring just outside a round rect, like box-shadow 0 0 0 1px. */
internal fun DrawScope.ring(l: Float, t: Float, r: Float, b: Float, radius: Float, color: Color, width: Float = 1f) {
    val h = width / 2
    drawRoundRect(color, Offset(l - h, t - h), Size(r - l + width, b - t + width), CornerRadius(radius + h), Stroke(width))
}

/** drop-shadow(0 [dy] sigma) around a paper silhouette without blur: three thin strokes under the shape. */
internal fun DrawScope.halo(p: Path, sigma: Float, color: Color, dy: Float = 0f) = withTransform({ translate(0f, dy) }) {
    val a = color.alpha
    drawPath(p, color.copy(a * .05f), style = Stroke(sigma * 3.6f))
    drawPath(p, color.copy(a * .12f), style = Stroke(sigma * 2.2f))
    drawPath(p, color.copy(a * .22f), style = Stroke(sigma * 1f))
}

internal fun hGrad(x0: Float, x1: Float, vararg s: Pair<Float, Color>) = Brush.horizontalGradient(*s, startX = x0, endX = x1)
internal fun vGrad(y0: Float, y1: Float, vararg s: Pair<Float, Color>) = Brush.verticalGradient(*s, startY = y0, endY = y1)

/** Text whose line box is centred on [cy] (dp). [ax] 0 = left edge at x, .5 = centre, 1 = right edge. Px space. */
internal fun DrawScope.textMid(t: TextLayoutResult, x: Float, cy: Float, ax: Float = .5f, alpha: Float = 1f, color: Color = Color.Unspecified) =
    drawText(t, color, Offset(x * density - t.size.width * ax, cy * density - t.size.height / 2f), alpha)

/** Text by its baseline (dp). Px space. */
internal fun DrawScope.textBase(t: TextLayoutResult, x: Float, base: Float, ax: Float = .5f, alpha: Float = 1f) =
    drawText(t, topLeft = Offset(x * density - t.size.width * ax, base * density - t.firstBaseline), alpha = alpha)

internal inline fun DrawScope.withOrigin(x: Float, y: Float, block: DrawScope.() -> Unit) = withTransform({ translate(x, y) }, block)

/** Baked part of an object drawn in its own units; [l],[t] = where the bitmap sits. */
internal class Plate(val img: ImageBitmap, val l: Float, val t: Float) {
    fun DrawScope.put(unit: Float, alpha: Float = 1f) = drawImage(img, Offset((l * unit).roundToInt().toFloat(), (t * unit).roundToInt().toFloat()), alpha)
}
internal fun plate(key: String, unit: Float, l: Float, t: Float, w: Float, h: Float, draw: DrawScope.() -> Unit): Plate {
    val rl = (l * unit).roundToInt() / unit; val rt = (t * unit).roundToInt() / unit // whole pixels, so plates meet exactly
    return Plate(PaperCache.get("$key/$unit") { Density(unit, 1f).bake(w, h) { withOrigin(-rl, -rt, draw) } }, rl, rt)
}
