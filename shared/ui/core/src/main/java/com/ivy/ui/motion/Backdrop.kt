package com.ivy.ui.motion

import android.os.Build
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.withSaveLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.ceil

/** Content that the floating parts of the screen blur when it scrolls under them. */
@Stable
class Backdrop internal constructor(internal val layer: GraphicsLayer) {
    // Set again on every move, although it is always the same object
    internal var coordinates: LayoutCoordinates? by mutableStateOf(null, neverEqualPolicy())
}

@Composable
fun rememberBackdrop(): Backdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer) { Backdrop(layer) }
}

/** The content behind the glass. It must not contain a [backdropBlur] of the same [backdrop]. */
fun Modifier.backdropSource(backdrop: Backdrop): Modifier = this
    .onGloballyPositioned { backdrop.coordinates = it }
    .drawWithContent {
        if (canBlur()) {
            backdrop.layer.record { this@drawWithContent.drawContent() }
            drawLayer(backdrop.layer)
        } else {
            drawContent()
        }
    }

/**
 * Glass over the [backdrop]. [background] is the page color behind the backdrop and [tint] goes on
 * top of the blur, so text on the glass stays readable. Before Android 12 there is no blur and
 * the glass is [fallback]. Return false from [visible] while something opaque covers the glass.
 * [saturation] is applied to the blurred content.
 */
@Suppress("ModifierComposable")
@Composable
fun Modifier.backdropBlur(
    backdrop: Backdrop,
    shape: Shape,
    background: Color,
    tint: Color,
    radius: Dp = 24.dp,
    saturation: Float = 1f,
    fallback: Color = tint.copy(alpha = 1f),
    visible: () -> Boolean = { true },
): Modifier {
    val blurred = rememberGraphicsLayer()
    if (saturation != 1f) {
        blurred.colorFilter = remember(saturation) {
            ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(saturation) })
        }
    }
    var coordinates by remember {
        mutableStateOf<LayoutCoordinates?>(null, neverEqualPolicy())
    }
    // Either of the two can get its position first, and only a new offset records the glass again
    val offset by remember(backdrop) {
        derivedStateOf {
            val source = backdrop.coordinates?.takeIf { it.isAttached }
            val self = coordinates?.takeIf { it.isAttached }
            if (source != null && self != null) source.localPositionOf(self) else Offset.Zero
        }
    }
    return this
        .onGloballyPositioned { coordinates = it }
        .clip(shape)
        .drawWithCache {
            // The layer follows the backdrop by itself, so what is drawn over the glass can change
            // without a new blur
            if (canBlur()) recordBlurred(blurred, backdrop.layer, offset, background, radius)
            onDrawWithContent {
                if (canBlur()) {
                    if (visible()) drawBlurred(blurred)
                    drawRect(tint)
                } else {
                    drawRect(fallback)
                }
                drawContent()
            }
        }
}

/**
 * The backdrop blurred at the top of this area, fading out over the last fifth of [blurHeight] (the whole area when
 * null), so there is no edge where the blur starts. [tint] goes on top, so text on it stays readable. Before Android
 * 12, and while [isBlurred] is false, the tint covers the content without a blur. It is drawn only while it is
 * [visible].
 */
@Suppress("ModifierComposable", "MagicNumber")
@Composable
fun Modifier.progressiveBlur(
    backdrop: Backdrop,
    background: Color,
    tint: () -> Color,
    blurHeight: Dp? = null,
    isBlurred: () -> Boolean = { true },
    visible: () -> Boolean = { true },
): Modifier {
    val blurred = rememberGraphicsLayer()
    return this.drawWithCache {
        if (canBlur()) recordBlurred(blurred, backdrop.layer, Offset.Zero, background, BarBlur)
        val end = blurHeight?.toPx()?.coerceAtMost(size.height) ?: size.height
        val mask = Brush.verticalGradient(
            0.8f to Color.Black,
            0.91f to Color.Black.copy(alpha = 0.5f),
            1f to Color.Transparent,
            endY = end
        )
        val area = Rect(Offset.Zero, size)
        val paint = Paint()
        onDrawBehind {
            if (!visible()) return@onDrawBehind
            val isGlass = canBlur() && isBlurred()
            if (isGlass) {
                drawContext.canvas.withSaveLayer(area, paint) {
                    clipRect(bottom = end) { drawBlurred(blurred) }
                    drawRect(mask, blendMode = BlendMode.DstIn)
                }
            }
            val color = tint()
            val stops = if (isGlass) TintOverBlur else TintWithoutBlur
            drawRect(
                Brush.verticalGradient(
                    *stops.map { (stop, alpha) -> stop to color.copy(alpha = alpha) }.toTypedArray(),
                    endY = size.height
                )
            )
        }
    }
}

private val BarBlur = 14.dp
private val TintOverBlur = listOf(0f to 0.92f, 0.45f to 0.82f, 0.74f to 0.5f, 1f to 0f)
private val TintWithoutBlur = listOf(0f to 1f, 0.72f to 1f, 1f to 0f)

/**
 * Fades the content into its own blur as [progress] goes from 0 to 1. The blur is made once and only
 * its alpha changes. [background] is the page color behind the content. Before Android 12 the
 * content stays sharp.
 */
@Suppress("ModifierComposable")
@Composable
fun Modifier.fadingBlur(progress: () -> Float, background: Color, radius: Dp): Modifier {
    if (!canBlur()) return this
    val content = rememberGraphicsLayer()
    val blurred = rememberGraphicsLayer()
    return this
        .drawWithCache {
            recordBlurred(blurred, content, Offset.Zero, background, radius)
            onDrawWithContent {
                drawContent()
                val alpha = progress().coerceIn(0f, 1f)
                if (alpha > 0f) {
                    blurred.alpha = alpha
                    drawBlurred(blurred)
                }
            }
        }
        // A layer of its own, so a new progress does not record the content again
        .graphicsLayer {}
        .drawWithContent {
            content.record { this@drawWithContent.drawContent() }
            drawLayer(content)
        }
}

private fun CacheDrawScope.recordBlurred(
    blurred: GraphicsLayer,
    source: GraphicsLayer,
    offset: Offset,
    background: Color,
    radius: Dp,
) {
    val blur = radius.toPx() * BlurScale
    blurred.renderEffect = BlurEffect(blur, blur, TileMode.Clamp)
    val scaledSize = IntSize(
        width = ceil(size.width * BlurScale).toInt(),
        height = ceil(size.height * BlurScale).toInt()
    )
    blurred.record(size = scaledSize) {
        drawRect(background)
        scale(BlurScale, pivot = Offset.Zero) {
            translate(-offset.x, -offset.y) { drawLayer(source) }
        }
    }
}

private fun DrawScope.drawBlurred(blurred: GraphicsLayer) {
    scale(1 / BlurScale, pivot = Offset.Zero) { drawLayer(blurred) }
}

// The blur hides the lost detail, and it has a sixteenth of the pixels to work on
private const val BlurScale = 0.25f

@ChecksSdkIntAtLeast(api = Build.VERSION_CODES.S)
private fun canBlur(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
