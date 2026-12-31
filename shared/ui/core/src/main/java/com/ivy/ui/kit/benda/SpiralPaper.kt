package com.ivy.ui.kit.benda

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay

internal val PaperEase = CubicBezierEasing(.32f, .72f, 0f, 1f) // Kit.ease

/** White sheet, radius 22, soft lift shadow, and (stack) two more sheets peeking out 5 and 10 dp below. Draws outside its bounds: never clip the parent. */
fun Modifier.paperPad(
    ink: PaperInk,
    stack: Boolean = true,
    radius: Float = 22f,
    show: () -> Boolean = { true },
): Modifier = drawWithCache {
    val w = size.width / density; val h = size.height / density
    val lift = softShadow(w, h, radius, if (ink.dark) listOf(PaperShade(18f, 34f, -10f, Color.Black.copy(.7f)))
        else listOf(PaperShade(14f, 30f, -10f, Lift.copy(.14f)), PaperShade(1f, 2f, 0f, Lift.copy(.05f))), if (ink.dark) "liftD" else "lift")
    val ringC = if (ink.dark) Color.White.copy(.11f) else Lift.copy(.07f)
    val a = Path().set(rrect(9f, h - 30f, w - 9f, h + 10f, 0f, 21f))
    val b = Path().set(rrect(4f, h - 35f, w - 4f, h + 5f, 0f, 21f))
    val ra = Path().set(rrect(8.5f, h - 30.5f, w - 8.5f, h + 10.5f, 0f, 21.5f))
    val rb = Path().set(rrect(3.5f, h - 35.5f, w - 3.5f, h + 5.5f, 0f, 21.5f))
    val line = androidx.compose.ui.graphics.drawscope.Stroke(1f)
    onDrawBehind {
        if (!show()) return@onDrawBehind
        if (stack) dpSpace {
            drawPath(a, ink.paper2); drawPath(ra, ink.edge, style = line)
            drawPath(b, ink.paper2); drawPath(rb, ink.edge, style = line)
        }
        with(lift) { draw(w, h) }
        dpSpace {
            ring(0f, 0f, w, h, radius, ringC)
            drawRoundRect(ink.paper, Offset.Zero, Size(w, h), CornerRadius(radius))
        }
    }
}
private val Lift = Color(0xFF151719)

/** Faint 16.75 dp grid. Base line of the charts (217.25) sits on it. */
fun Modifier.paperGrid(ink: PaperInk): Modifier = drawBehind {
    val c = if (ink.dark) Color.White.copy(.045f) else Lift.copy(.05f)
    dpSpace {
        val w = size.width / density; val h = size.height / density
        var y = GRID - 1f
        while (y < h) { drawRect(c, Offset(0f, y), Size(w, 1f)); y += GRID }
        var x = ((w - GRID) / 2 + 8) % GRID
        while (x < w) { drawRect(c, Offset(x, 0f), Size(1f, h)); x += GRID }
    }
}
internal const val GRID = 16.75f

/** Row of 16 punched holes: 8 dp, 11 dp from the top, 24 dp from the sides. Lies above the sheets and never flips. */
fun Modifier.punchHoles(ink: PaperInk, count: Int = 16): Modifier = drawWithCache {
    val hole = PaperCache.get("hole${ink.dark}$density") {
        bake(10f, 10f) {
            val r = rrect(1f, 1f, 9f, 9f, 4f)
            drawCircle(ink.bg, 4f, Offset(5f, 5f))
            innerShade(r, PaperShade(1f, if (ink.dark) 1f else 1.5f, 0f, Color.Black.copy(if (ink.dark) .8f else .38f)))
            ring(1f, 1f, 9f, 9f, 4f, if (ink.dark) Color.White.copy(.16f) else ink.edge, .5f)
        }
    }
    onDrawWithContent {
        drawContent()
        val w = size.width / density
        for (i in 0 until count) drawImage(hole, Offset((23f + i * (w - 56f) / (count - 1)) * density, 10f * density))
    }
}

/**
 * Block of paper with a punched top. [pages] sheets lie on each other, [current] is on top; sheets before it are flipped up.
 * Height 262 dp. Each page gets a full size box (put DailyBars / TrendLines in it).
 */
@Composable
fun SpiralPaper(ink: PaperInk, pages: Int, current: Int, modifier: Modifier = Modifier, still: Boolean = LocalInspectionMode.current, page: @Composable BoxScope.(Int) -> Unit) {
    // What is under the top sheet cannot be seen: it is filled one by one after the page has come in
    var filled by remember { mutableIntStateOf(if (still) pages else current + 1) }
    if (filled <= current) filled = current + 1
    LaunchedEffect(pages) { delay(FillWait); while (filled < pages) { filled++; delay(FillStep) } }
    Box(modifier.fillMaxWidth().height(262.dp).punchHoles(ink).paperPad(ink)) {
        for (i in 0 until pages) key(i) {
            val up = remember { Animatable(if (i < current) 1f else 0f) }
            LaunchedEffect(i < current) { val to = if (i < current) 1f else 0f; if (still) up.snapTo(to) else up.animateTo(to, tween(460, easing = PaperEase)) }
            val shown by remember { derivedStateOf { up.value < .999f } }
            if (shown) Box(
                Modifier.zIndex((pages - i).toFloat()).fillMaxSize()
                    .graphicsLayer { // hinge = top edge, eye 1500 dp away
                        transformOrigin = TransformOrigin(.5f, 0f); cameraDistance = 1500f * density / 72f
                        rotationX = 86f * up.value
                        alpha = ((.955f - up.value) / .155f).coerceIn(0f, 1f) // fades while nearly upright
                    }
                    .flatSheet(ink) { up.value },
                content = { if (i < filled) page(i) },
            )
        }
    }
}

private const val FillWait = 600L
private const val FillStep = 100L

private fun Modifier.flatSheet(ink: PaperInk, up: () -> Float) = drawWithCache {
    val r = CornerRadius(22f * density)
    val clip = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, size.width, size.height, r)) }
    val shade = Brush.verticalGradient(.3f to Color.Transparent, 1f to Color.Black.copy(.16f))
    onDrawWithContent {
        dpSpace { ring(0f, 0f, size.width / density, size.height / density, 22f, if (ink.dark) Color.White.copy(.08f) else Lift.copy(.07f)) }
        drawPath(clip, ink.paper)
        clipPath(clip) { this@onDrawWithContent.drawContent() }
        if (up() > 0f) drawPath(clip, shade, up())
    }
}
