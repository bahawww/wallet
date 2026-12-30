package com.ivy.ui.kit

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

/** Pages in the order of the horizontal swipe. */
enum class KitRoot(val dockTab: Int) { Home(0), Category(1), Trend(1), Report(1), More(2) }

enum class KitMove { None, Push, Pop, Rise, Sink, TabNext, TabPrevious, Swap, Melt, MeltBack }

/** [root] is null for a page with a back button. [dockTab] is the tab that it belongs to. */
@Suppress("DataClassDefaultValues")
data class KitPlace(val root: KitRoot?, val dockTab: Int, val rises: Boolean = false)

/**
 * [shares] = a SharedFly key is on both pages and in the window. It replaces Push and Pop only.
 * [animate] = !Kit.calm, and false on the first page.
 */
fun kitMove(
    from: KitPlace?,
    to: KitPlace,
    goingBack: Boolean,
    shares: Boolean = false,
    animate: Boolean = true,
): KitMove {
    if (from == null || !animate) return KitMove.None
    val move = when {
        goingBack && from.root == null -> if (from.rises) KitMove.Sink else KitMove.Pop
        to.root == null -> if (to.rises) KitMove.Rise else KitMove.Push
        else -> {
            val side = if (from.root != null) {
                to.root.ordinal.compareTo(from.root.ordinal)
            } else {
                to.dockTab.compareTo(from.dockTab)
            }
            when {
                side > 0 -> KitMove.TabNext
                side < 0 -> KitMove.TabPrevious
                from.root == null -> KitMove.Pop
                else -> KitMove.Swap
            }
        }
    }
    return when {
        shares && move == KitMove.Push -> KitMove.Melt
        shares && move == KitMove.Pop -> KitMove.MeltBack
        else -> move
    }
}

/** Total duration of this move, so a seekable transition does not snap before measure creates deferred specs. */
fun KitMove.durationMillis(): Int = when (this) {
    KitMove.None -> 0
    KitMove.Push, KitMove.Pop, KitMove.Rise -> KitTime.Page
    KitMove.Sink -> KitTime.PageDown
    KitMove.TabNext, KitMove.TabPrevious, KitMove.Swap -> KitTime.TabIn + KitTime.TabInDelay
    KitMove.Melt, KitMove.MeltBack -> KitTime.Fly
}

/**
 * [slideBelow] = false during the edge-back gesture so the page below stays strictly at offset 0.
 */
internal fun belowSlideOffset(width: Int, dir: Int, slideBelow: Boolean): Int =
    if (slideBelow) -dir * width * 24 / 100 else 0

/** [tabShift] = 20.dp in px. The incoming page is on top, except for Pop and Sink. */
fun KitMove.transform(
    tabShift: Int,
    isRtl: Boolean = false,
    slideBelow: () -> Boolean = { true },
): ContentTransform {
    val page = tween<androidx.compose.ui.unit.IntOffset>(KitTime.Page, easing = KitCurve.Move)
    val sink = tween<androidx.compose.ui.unit.IntOffset>(KitTime.PageDown, easing = KitCurve.Move)
    val dir = if (isRtl) -1 else 1
    fun tab(sign: Int) = ContentTransform(
        fadeIn(tween(KitTime.TabIn, KitTime.TabInDelay, KitCurve.Move)) +
            slideInHorizontally(tween(KitTime.TabIn, KitTime.TabInDelay, KitCurve.Move)) { sign * tabShift },
        fadeOut(tween(KitTime.TabOut, 0, KitCurve.Out)) +
            slideOutHorizontally(tween(KitTime.TabOut, 0, KitCurve.Out)) { -sign * tabShift },
        sizeTransform = null,
    )
    return when (this) {
        KitMove.None -> ContentTransform(fadeIn(tween(0)), fadeOut(tween(0)), sizeTransform = null)
        KitMove.Push -> ContentTransform(
            slideInHorizontally(page) { dir * it },
            slideOutHorizontally(page) { belowSlideOffset(it, dir, slideBelow()) },
            1f,
            null,
        )
        KitMove.Pop -> ContentTransform(
            slideInHorizontally(page) { belowSlideOffset(it, dir, slideBelow()) },
            slideOutHorizontally(page) { dir * it },
            -1f,
            null,
        )
        // The page below a rising page does not move: it only has to stay until the end
        KitMove.Rise -> ContentTransform(
            slideInVertically(page) { it },
            fadeOut(tween(1, KitTime.Page - 1)),
            1f,
            null,
        )
        KitMove.Sink -> ContentTransform(
            fadeIn(tween(0)),
            slideOutVertically(sink) { it },
            -1f,
            null,
        )
        KitMove.TabNext -> tab(1)
        KitMove.TabPrevious -> tab(-1)
        KitMove.Swap -> tab(0)
        KitMove.Melt -> ContentTransform(
            fadeIn(tween(KitTime.MeltIn, KitTime.MeltInDelay, KitCurve.Out)),
            fadeOut(tween(KitTime.MeltOut, 0, KitCurve.Out)),
            sizeTransform = null,
        )
        // Return stays opaque immediately behind the exiting page so there is no blank gap.
        KitMove.MeltBack -> ContentTransform(
            EnterTransition.None,
            fadeOut(tween(KitTime.MeltOut, 0, KitCurve.Out)),
            -1f,
            null,
        )
    }
}

/**
 * The page under the finger while the back gesture runs. [progress] is BackEventCompat.progress,
 * [side] is 1 for the left edge and -1 for the right one, [dragY] is the vertical way of the finger
 * in px. [leaving] goes 0 to 1 in 260 ms after the finger lets go to go back. To cancel, animate
 * [progress] to 0 in 280 ms with [KitCurve.Move].
 */
fun Modifier.edgeBackPage(
    progress: () -> Float,
    side: () -> Int,
    dragY: () -> Float = { 0f },
    leaving: () -> Float = { 0f },
): Modifier = graphicsLayer {
    val p = progress().coerceIn(0f, 1f)
    val out = leaving().coerceIn(0f, 1f)
    if (p == 0f && out == 0f) return@graphicsLayer
    val g = 1f - (1f - p) * (1f - p)
    val limit = 60.dp.toPx()
    val x = side() * (size.width * 0.05f - 8.dp.toPx()) * g
    val y = dragY().coerceIn(-limit, limit) * 0.14f * g
    val s = 1f - 0.1f * g
    translationX = x + (side() * size.width * 0.14f - x) * out
    translationY = y * (1f - out)
    scaleX = s + (0.86f - s) * out
    scaleY = scaleX
    alpha = 1f - out
    shape = RoundedCornerShape(36.dp)
    clip = true
}

/**
 * The second tap of a double tap must not press what the next page has at the same place.
 * Put it on the root. [changedAt] is the uptime in ms of the last page change.
 */
fun Modifier.doubleTapGuard(changedAt: () -> Long, isBackButton: (Offset) -> Boolean): Modifier = composed {
    val last = remember { longArrayOf(Long.MIN_VALUE) }
    val place = remember { arrayOf(Offset.Unspecified) }
    pointerInput(Unit) {
        val near = 28.dp.toPx()
        awaitPointerEventScope {
            var blocked = false
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val down = event.changes.firstOrNull { it.changedToDown() }
                if (down != null) {
                    val before = place[0]
                    blocked = before != Offset.Unspecified && changedAt() >= last[0] &&
                        down.uptimeMillis - changedAt() < 500 &&
                        (down.position - before).getDistance() < near &&
                        !(isBackButton(before) && isBackButton(down.position))
                    if (!blocked) {
                        last[0] = down.uptimeMillis
                        place[0] = down.position
                    }
                }
                if (blocked) event.changes.forEach { it.consume() }
            }
        }
    }
}
