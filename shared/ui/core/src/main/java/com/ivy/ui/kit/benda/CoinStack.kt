package com.ivy.ui.kit.benda

import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import kotlin.math.*

/** Value of one coin: the smallest of 1, 2, 2.5, 5 x 10^n (from 1.000) with which the tallest stack has at most 26 coins. */
fun coinUnit(largest: Double): Double {
    var p = 1.0
    repeat(12) { for (x in STEPS) if (x * p >= 1000 && largest / (x * p) <= 26.5) return x * p; p *= 10 }
    return 1e12
}
private val STEPS = doubleArrayOf(1.0, 2.0, 2.5, 5.0)

fun coinCount(value: Double, unit: Double): Int = max(1, floor(value / unit + .5).toInt()).coerceAtMost(26)

/** Clock of the first drop, in ms. Done = a very large value. [play] only the first time Kategori opens in a session. */
@Composable
fun rememberCoinDrop(play: Boolean, stacks: Int): () -> Float {
    val runs = play && !LocalInspectionMode.current
    val t = remember { Animatable(if (runs) 0f else DONE) }
    LaunchedEffect(Unit) {
        if (t.value < DONE) { val end = stacks * 30f + 26 * 7 + 340; t.animateTo(end, tween(end.toInt(), easing = LinearEasing)); t.snapTo(DONE) }
    }
    return { t.value }
}
private const val DONE = 1e6f

/** One stack of silver coins, bottom always in the same place. 64 x 179 units; give it a width, the height follows. [index] 0.. from the left. */
@Composable
fun CoinStack(count: Int, index: Int, dark: Boolean, modifier: Modifier = Modifier, time: () -> Float = { DONE }) =
    Spacer(modifier.aspectRatio(W / H).drawWithCache {
        val coins = List(count) { Coin(it, index + 1, it == count - 1) }
        val metal = if (dark) DarkMetal else LightMetal
        val still = picture(size) { stack(coins, metal, DONE, index) }
        onDrawBehind {
            val t = time()
            ground(metal, t, index) // wider than the box, so it is not part of the picture
            if (t >= DONE) drawImage(still) else stack(coins, metal, t, index)
        }
    })

private const val W = 64f
private const val R = 26f      // coin radius
private const val T = 5.5f     // coin thickness
private const val G = 26 * T + 16 // where the bottom coin stands
private const val H = G + 20

private fun rnd(i: Double): Double { val x = sin(i * 127.1 + 11.7) * 43758.5453; return x - floor(x) }
/** Half height of the round face: flatter near eye level (higher up). */
private fun eye(y: Float) = 8.4f - 3.4f * (G - y) / (26 * T)
private fun half(y: Float, ry: Float, r: Float = R) = Path().apply { arcTo(Rect(-r, y - ry, r, y + ry), 180f, -180f, true) }

private class Coin(val i: Int, stack: Int, val top: Boolean) {
    val y = G - (i + 1) * T
    val e = eye(y)
    val dx = ((rnd(i * 3.1 + stack * 17) * 2 - 1) * 1.05).toFloat()
    val metal = floor(rnd(i * 7.3 + stack * 5) * 4).toInt()
    private val low = y + T
    val side = half(low - .5f, eye(low)).apply { lineTo(R, y); lineTo(-R, y); close() }
    val gap = half(low - .25f, eye(low), R - .5f)
    val shine = half(y + .7f, e)
}

private fun DrawScope.ground(m: Metal, t: Float, s: Int) {
    val z = size.width / W
    withTransform({ scale(z, z, Offset.Zero); translate(W / 2 + 2.5f, G + 3); scale(1f, 12.5f / 35f, Offset.Zero) }) {
        drawCircle(m.shadow, 35f, Offset.Zero, alpha = ((t - s * 30 - 40) / 300).coerceIn(0f, 1f))
    }
}

private fun DrawScope.stack(coins: List<Coin>, m: Metal, t: Float, s: Int) {
    val z = size.width / W
    withTransform({ scale(z, z, Offset.Zero); translate(W / 2, 0f) }) {
        for (c in coins) {
            val a = Ez.transform(((t - s * 30 - c.i * 7) / 260).coerceIn(0f, 1f))
            if (a <= 0f) break
            withTransform({ translate(c.dx, -16 * (1 - a)) }) {
                drawPath(c.side, m.side[c.metal], a)
                drawPath(c.gap, m.gap, a, Stroke(.62f))
                drawPath(c.shine, m.shine, a, Stroke(.6f))
                drawOval(m.face, Offset(-R, c.y - c.e), Size(2 * R, 2 * c.e), a)
                if (c.top) {
                    val rx = R - 2.6f; val ry = c.e * .885f
                    drawOval(m.inner, Offset(-rx, c.y + .25f - ry), Size(2 * rx, 2 * ry), a)
                    drawOval(Color(20, 20, 24, 71), Offset(-rx, c.y + .25f - ry), Size(2 * rx, 2 * ry), a, Stroke(.5f))
                }
            }
        }
    }
}

/** Studio light on silver: a wide light from the left, a thin one from the right, and ridges that close up towards the sides. */
private class Metal(dark: Boolean) {
    private fun across(vararg s: Pair<Float, Color>) = Brush.horizontalGradient(*s, startX = -R, endX = R)
    private fun grey(v: Long) = Color(0xFF000000 or v)
    val side = List(4) { q -> across(*ridges(dark, q)) }
    val face = if (dark) across(0f to grey(0x8b8c91), .2f to grey(0xe6e7ea), .44f to grey(0xb9babf), .7f to grey(0xa0a1a6), .86f to grey(0xcdced2), 1f to grey(0x828388))
    else across(0f to grey(0xb4b5ba), .2f to grey(0xfbfbfc), .44f to grey(0xdfe0e3), .7f to grey(0xc6c7cb), .86f to grey(0xeeeef0), 1f to grey(0xa9aaaf))
    val inner = if (dark) across(0f to grey(0xa2a3a8), .3f to grey(0xcfd0d4), .62f to grey(0xa4a5aa), 1f to grey(0xb6b7bc))
    else across(0f to grey(0xc9cace), .3f to grey(0xeeeff1), .62f to grey(0xcfd0d4), 1f to grey(0xdedfe2))
    val shine = Color.White.let { w -> across(0f to w.copy(.1f), .28f to w.copy(if (dark) .85f else 1f), .55f to w.copy(.25f), .87f to w.copy(if (dark) .6f else .8f), 1f to w.copy(.05f)) }
    val gap = grey(0x0c0c0e).let { b -> across(0f to b.copy(.35f), .06f to b.copy(.85f), .3f to b.copy(if (dark) .62f else .5f), .6f to b.copy(.85f), .94f to b.copy(.9f), 1f to b.copy(.35f)) }
    val shadow = Color.Black.let { b -> Brush.radialGradient(0f to b.copy(if (dark) .9f else .42f), .5f to b.copy(if (dark) .6f else .2f), .78f to b.copy(if (dark) .2f else .05f), 1f to b.copy(0f), center = Offset.Zero, radius = 35f) }

    private fun ridges(dark: Boolean, q: Int) = Array(93) { i ->
        fun g(x: Double, m: Double, s: Double) = exp(-((x - m) / s).pow(2))
        val a = -PI / 2 + (i + rnd(q.toDouble()) * 1.6) / 92 * PI
        val x = sin(a).coerceIn(-1.0, 1.0)
        val base = if (dark) .36 + .56 * g(x, -.41 + q * .012, .27) + .12 * g(x, .15, .45) + .32 * g(x, .74, .12) - .16 * g(x, 1.0, .1) - .13 * g(x, -1.0, .13)
        else .47 + .46 * g(x, -.4 + q * .012, .3) + .12 * g(x, .2, .4) + .3 * g(x, .74, .13) - .2 * g(x, 1.0, .1) - .16 * g(x, -1.0, .14)
        val v = (base * (1 + (q - 1.5) * .022) + (if (i % 2 == 1) .055 else -.075) * cos(a) * (if (dark) .8 else 1.0)).coerceIn(.04, 1.0) * 255
        // past the right edge sin turns back; the offsets of a gradient may not
        val at = if (a > PI / 2) 1.0 else (x + 1) / 2
        at.toFloat() to Color((v * .985).roundToInt(), (v * .99).roundToInt(), min(255, (v * 1.005 + 1).roundToInt()))
    }
}
private val LightMetal by lazy { Metal(false) }
private val DarkMetal by lazy { Metal(true) }

/** Empty place for a stack (no transactions, or loading): a shallow dent, 52 x 17 dp. */
@Composable
fun CoinDent(dark: Boolean, modifier: Modifier = Modifier) = Spacer(modifier.size(52.dp, 17.dp).drawWithCache {
    val u = density
    val oval = Path().apply { addOval(Rect(Offset.Zero, size)) }
    val hole = Path().apply {
        fillType = PathFillType.EvenOdd
        addRect(Rect(-20 * u, -20 * u, size.width + 20 * u, size.height + 20 * u)); addOval(Rect(Offset(0f, 2 * u), size))
    }
    val img = picture(size) {
        clipPath(oval) {
            drawRect(Brush.verticalGradient(if (dark) listOf(Color(0xFF0E0E10), Color(0xFF29292D)) else listOf(Color(0xFFECECEF), Color(0xFFF3F3F5))))
            val w = if (dark) 1f else .5f
            drawPath(oval, if (dark) Color.White.copy(.17f) else Color(21, 23, 25, 31), style = Stroke(2 * w * u))
            drawContext.canvas.drawPath(hole, Paint().apply { color = if (dark) Color.Black else Color(20, 20, 24, 41); blurMask(1.5f * u) })
        }
    }
    onDrawBehind {
        drawOval(if (dark) Color.White.copy(.1f) else Color.White, Offset(0f, u), size)
        drawImage(img)
    }
})
