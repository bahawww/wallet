package com.ivy.ui.kit.benda

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitTheme
import com.ivy.ui.kit.frame.LocalKitFly
import com.ivy.ui.kit.frame.LocalKitPane
import com.ivy.ui.kit.frame.LocalKitScreen
import kotlin.math.roundToInt

/** Heights of the system bars for a screen that is not on the real window. */
class KitInsets(val status: Dp, val nav: Dp)

/** Null: the real window. KitPage and KitWindow read it before WindowInsets, and do not blur when it is set. */
@SuppressLint("ComposeCompositionLocalUsage")
val LocalKitInsets = staticCompositionLocalOf<KitInsets?> { null }

/**
 * A whole screen as a still picture of 412 x 892 dp in the theme [dark], for the slot of [ThemeMinis].
 * It has its own window size and system bars, and takes no touches: they reach the phone around it.
 */
@Composable
fun MiniScreen(dark: Boolean, clock: String, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val window = remember(density) {
        object : WindowInfo {
            override val isWindowFocused = false
            override val containerSize =
                IntSize((412 * density.density).roundToInt(), (892 * density.density).roundToInt())
        }
    }
    CompositionLocalProvider(
        LocalWindowInfo provides window,
        LocalKitInsets provides KitInsets(44.dp, 18.dp),
        LocalKitPane provides null,
        LocalKitScreen provides null,
        // A picture: nothing flies between it and the page before
        LocalKitFly provides null,
        // Kit.calm: everything starts in its final state
        LocalInspectionMode provides true,
    ) {
        KitTheme(dark) {
            Box(Modifier.requiredSize(412.dp, 892.dp)) {
                content()
                val on = Kit.colors.on
                Box(Modifier.fillMaxSize().phoneBars(on)) {
                    BasicText(
                        clock,
                        Modifier.align(Alignment.TopStart).padding(start = 28.dp, top = 15.dp),
                        Kit.type.pill.copy(color = on),
                    )
                }
                // Above everything that can be tapped in the screen
                Box(Modifier.fillMaxSize().pointerInput(Unit) {})
            }
        }
    }
}

/** Signal, Wi-Fi and battery at the top right, the gesture line at the bottom. */
private fun Modifier.phoneBars(on: Color) = drawWithCache {
    val unit = density
    val wifi = PathParser().parsePathString("M24 13l2.6-3.2a4 4 0 0 0-5.2 0z").toPath()
    val waves = PathParser().parsePathString("M19.2 7.3a7 7 0 0 1 9.6 0M16.8 4.6a10.5 10.5 0 0 1 14.4 0").toPath()
    onDrawBehind {
        withTransform({
            scale(unit, unit, Offset.Zero)
            translate(334f, 17f)
        }) {
            bar(on, 0f, 8f, 3f, 5f, 1f)
            bar(on, 4.5f, 5.5f, 3f, 7.5f, 1f)
            bar(on, 9f, 3f, 3f, 10f, 1f)
            drawPath(wifi, on)
            drawPath(waves, on, style = Stroke(1.6f))
            drawRoundRect(on.copy(alpha = .5f), Offset(34f, 1f), Size(16f, 12f), CornerRadius(4f), Stroke(1f))
            bar(on, 36f, 3f, 13f, 8f, 2f)
            bar(on, 50.7f, 5f, 1.8f, 4f, .9f)
            bar(on, 146f - 334f, 879f - 17f, 120f, 4f, 2f)
        }
    }
}

private fun DrawScope.bar(color: Color, x: Float, y: Float, w: Float, h: Float, r: Float) =
    drawRoundRect(color, Offset(x, y), Size(w, h), CornerRadius(r))
