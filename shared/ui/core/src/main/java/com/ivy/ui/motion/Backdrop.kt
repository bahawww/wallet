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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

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
 * the glass is solid.
 */
@Suppress("ModifierComposable")
@Composable
fun Modifier.backdropBlur(
    backdrop: Backdrop,
    shape: Shape,
    background: Color,
    tint: Color,
    radius: Dp = 24.dp,
): Modifier {
    val blurred = rememberGraphicsLayer()
    var coordinates by remember {
        mutableStateOf<LayoutCoordinates?>(null, neverEqualPolicy())
    }
    // Either of the two can get its position first, and only a new offset draws the glass again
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
        .drawWithContent {
            if (canBlur()) {
                val blur = radius.toPx()
                blurred.renderEffect = BlurEffect(blur, blur, TileMode.Clamp)
                blurred.record {
                    drawRect(background)
                    translate(-offset.x, -offset.y) { drawLayer(backdrop.layer) }
                }
                drawLayer(blurred)
                drawRect(tint)
            } else {
                drawRect(tint.copy(alpha = 1f))
            }
            drawContent()
        }
}

@ChecksSdkIntAtLeast(api = Build.VERSION_CODES.S)
private fun canBlur(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
