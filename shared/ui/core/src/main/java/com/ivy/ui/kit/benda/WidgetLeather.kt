package com.ivy.ui.kit.benda

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.*

/** Wallet = cards in a pocket, Strip = plain leather, Closed = flap and strap (App lock). */
enum class WidgetLeather { Wallet, Strip, Closed }

/**
 * Leather behind a widget, exactly [w] x [h] dp, corners [radius] dp, no shadow (a launcher clips it).
 * The same tone in light and dark: a wallpaper has no theme, and a bitmap cannot follow it.
 * [cards] back to front, at most 4. [pocketTop] dp from the top; [step] dp of each card that shows.
 * [density] px per dp, see widgetScale(). Use .asAndroidBitmap() for Glance and RemoteViews. Call off the main thread.
 */
fun widgetLeather(
    kind: WidgetLeather, w: Float, h: Float, density: Float, radius: Float,
    cards: List<Color> = emptyList(), pocketTop: Float = 0f, step: Float = 0f,
): ImageBitmap {
    val img = ImageBitmap(ceil(w * density).toInt().coerceAtLeast(1), ceil(h * density).toInt().coerceAtLeast(1))
    val size = Size(img.width.toFloat(), img.height.toFloat())
    CanvasDrawScope().draw(Density(density), LayoutDirection.Ltr, Canvas(img), size) {
        val u = density
        val r = min(radius * u, size.minDimension / 2)
        val body = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(r))) }
        clipPath(body) {
            when (kind) {
                WidgetLeather.Strip -> leather(body, seamOf(size, 0f, r, u, null), Rect(Offset.Zero, size), u)
                WidgetLeather.Wallet -> {
                    drawRect(Brush.verticalGradient(listOf(Color(0xFF2A2A2D), Color(0xFF0C0C0D)), 0f, 60 * u))
                    cards.forEachIndexed { i, c -> card(c, (10 + i * step) * u, (pocketTop + 40) * u, u) }
                    val area = Rect(0f, pocketTop * u, size.width, size.height)
                    val front = pocketOf(area, u)
                    leather(front, seamOf(size, area.top, r, u, 28f), area, u)
                    drawPath(topLight(front, u), Color.White.copy(.26f))
                }
                WidgetLeather.Closed -> {
                    leather(body, seamOf(size, 0f, r, u, null), Rect(Offset.Zero, size), u)
                    flap(r, u)
                }
            }
        }
        // One hairline all round: on a black wallpaper the leather would have no edge
        drawRoundRect(Color.White.copy(.16f), Offset(u / 2, u / 2), Size(size.width - u, size.height - u), CornerRadius(r - u / 2), Stroke(u))
    }
    return img
}

/** px per dp so that [bitmaps] pictures of [w] x [h] dp stay under 60% of what one widget may hold (6 bytes per screen pixel). */
fun widgetScale(density: Float, w: Float, h: Float, bitmaps: Int, screenPx: Long): Float =
    min(density, sqrt(.6f * 6f * screenPx / (4f * bitmaps * w * h)))

private fun DrawScope.card(c: Color, top: Float, bottom: Float, u: Float) {
    val b = RoundRect(9 * u, top, size.width - 9 * u, max(bottom, top + 30 * u), CornerRadius(14 * u))
    val p = Path().apply { addRoundRect(b) }
    // the edge the card throws on the one behind it
    for (i in 1..6) drawPath(Path().apply { addRoundRect(RoundRect(b.left, top - i * u * 1.2f, b.right, bottom, CornerRadius(14 * u))) }, Color.Black.copy(.035f))
    drawPath(p, c)
    drawPath(p, Brush.verticalGradient(listOf(Color.White.copy(.12f), Color.Transparent), top, top + 28 * u))
    drawPath(topLight(p, u), Color.White.copy(.35f))
}

/** Notch in dp around the middle, so it never stretches. Runs from (left edge) to the right edge along [y]. */
private fun Path.notch(c: Float, y: Float, i: Float, deep: Float, u: Float) {
    val y1 = y + i * u; val y2 = y + deep * u
    lineTo(c - (48 + i / 2) * u, y1)
    cubicTo(c - (37 + i / 3) * u, y1, c - (37 + i / 4) * u, y2, c, y2)
    cubicTo(c + (37 + i / 4) * u, y2, c + (37 + i / 3) * u, y1, c + (48 + i / 2) * u, y1)
}

private fun DrawScope.pocketOf(area: Rect, u: Float) = Path().apply {
    moveTo(0f, area.top + 14 * u); quadraticBezierTo(0f, area.top, 14 * u, area.top)
    notch(size.width / 2, area.top, 0f, 20f, u)
    lineTo(size.width - 14 * u, area.top); quadraticBezierTo(size.width, area.top, size.width, area.top + 14 * u)
    lineTo(size.width, size.height); lineTo(0f, size.height); close()
}

private fun seamOf(size: Size, top: Float, r: Float, u: Float, notch: Float?) = Path().apply {
    val i = 8 * u; val q = max(r - i, 4 * u); val t = if (notch != null) 9 * u else q
    moveTo(i, top + i + t); quadraticBezierTo(i, top + i, i + t, top + i)
    if (notch != null) notch(size.width / 2, top, 8f, notch, u)
    lineTo(size.width - i - t, top + i); quadraticBezierTo(size.width - i, top + i, size.width - i, top + i + t)
    lineTo(size.width - i, size.height - i - q); quadraticBezierTo(size.width - i, size.height - i, size.width - i - q, size.height - i)
    lineTo(i + q, size.height - i); quadraticBezierTo(i, size.height - i, i, size.height - i - q); close()
}

private fun DrawScope.leather(shape: Path, seam: Path, area: Rect, u: Float) {
    val c = Leather(false)
    drawPath(shape, Brush.verticalGradient(0f to c.a, .5f to c.b, 1f to c.c, startY = area.top, endY = area.bottom))
    clipPath(shape) {
        drawContext.canvas.saveLayer(area, Paint())
        translate(area.left, area.top) { drawRect(grain(u), size = area.size, alpha = .5f) }
        val tint = Array(13) { i -> val t = i / 12f; t to softLit(if (t < .5f) lerp(c.a, c.b, t * 2) else lerp(c.b, c.c, t * 2 - 1)) }
        drawRect(Brush.verticalGradient(*tint, startY = area.top, endY = area.bottom), area.topLeft, area.size, blendMode = BlendMode.SrcIn)
        drawContext.canvas.restore()
    }
    drawPath(seam, c.stitch, style = Stroke(1.2f * u, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5 * u, 3.4f * u))))
}

private fun DrawScope.flap(r: Float, u: Float) {
    val c = Leather(false)
    fun rr(l: Float, t: Float, w: Float, h: Float, a: Float, b: Float) =
        Path().apply { addRoundRect(RoundRect(l, t, l + w, t + h, CornerRadius(a), CornerRadius(a), CornerRadius(b), CornerRadius(b))) }
    fun piece(p: Path, box: Rect) {
        for (i in 1..9) translate(0f, i * u) { drawPath(p, Color.Black.copy(.07f)) }
        drawPath(p, Brush.verticalGradient(listOf(c.a, c.b), box.top, box.bottom))
        drawPath(topLight(p, u), Color.White.copy(.22f))
        drawPath(Path().apply { op(p, Path().apply { addPath(p, Offset(0f, -u)) }, PathOperation.Difference) }, Color.White.copy(.1f))
    }
    val h = size.height * .56f
    piece(rr(0f, 0f, size.width, h, r, 40 * u), Rect(0f, 0f, size.width, h))
    val i = 8 * u
    drawPath(rr(i, i, size.width - 2 * i, h - 2 * i, max(r - i, 4 * u), 32 * u), c.stitch,
        style = Stroke(1.2f * u, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5 * u, 3.4f * u))))
    val s = (size.height / (230 * u)).coerceIn(.7f, 1f) * u
    val top = h - 46 * s
    piece(rr(size.width / 2 - 26 * s, top, 52 * s, 82 * s, 16 * s, 26 * s), Rect(0f, top, size.width, top + 82 * s))
    val dot = Offset(size.width / 2, top + 58 * s)
    drawCircle(Color.Black.copy(.5f), 12 * s, dot)
    drawCircle(Brush.verticalGradient(listOf(Color(0xFF4B4B50), Color(0xFF232326)), dot.y - 11 * s, dot.y + 11 * s), 11 * s, dot)
}
