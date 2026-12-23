@file:Suppress("CompositionLocalAllowlist", "ModifierComposable")

package com.ivy.ui.motion

import android.annotation.SuppressLint
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.SharedTransitionScope.OverlayClip
import androidx.compose.animation.SharedTransitionScope.ResizeMode
import androidx.compose.animation.SharedTransitionScope.SharedContentConfig
import androidx.compose.animation.SharedTransitionScope.SharedContentState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.max
import kotlin.math.min

/** Null in screenshot tests and previews that do not go through the navigation. */
@SuppressLint("ComposeCompositionLocalUsage")
val LocalSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScope?> { null }

/** The enter and exit transition of the screen that the content is on. */
@SuppressLint("ComposeCompositionLocalUsage")
val LocalScreenVisibilityScope = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

/** The key of the screen that opens or closes now. Only its row takes part in the transition. */
@SuppressLint("ComposeCompositionLocalUsage")
val LocalOpenedContainer = staticCompositionLocalOf<() -> String?> { { null } }

/** False from the moment that the screen starts to leave, while it is still on the display. */
@Composable
fun isScreenCurrent(): Boolean =
    LocalScreenVisibilityScope.current?.transition?.targetState != EnterExitState.PostExit

/** One key per thing that can grow into a screen. The row and its screen use the same key. */
object ContainerKeys {
    /** The add button of the main screen. */
    const val Add = "add"
    const val Search = "search"
    fun account(id: Any): String = "account-$id"
    fun category(id: Any): String = "category-$id"
    fun transaction(id: Any): String = "transaction-$id"
    fun plannedPayment(id: Any): String = "planned-$id"
    fun loan(id: Any): String = "loan-$id"
}

/**
 * Makes a row, a card or a button grow into the screen that it opens, and the screen shrink back
 * into it. Only the content of the opener needs this: the navigation does the same for the screen.
 * A [key] must be on the screen only once. The [background] fills the container below the content of
 * the opener while it moves, so what is behind the container never shows through.
 */
@Composable
fun Modifier.containerTransform(
    key: String?,
    shape: Shape,
    background: Color = MaterialTheme.colorScheme.surface,
): Modifier {
    val sharedScope = LocalSharedTransitionScope.current
    if (key == null || sharedScope == null) return this
    val openedContainer = LocalOpenedContainer.current
    val config = remember(key, openedContainer) { OpenerConfig(key, openedContainer) }
    val state = sharedScope.rememberSharedContentState(key, config)
    // Stays opaque below the screen, which fades in above it and out again
    return sharedContainer(
        state = state,
        shape = shape,
        enter = EnterTransition.None,
        exit = ExitTransition.None,
        zIndex = 0f
    ).drawBehind {
        // The overlay clips it to the container, which is much higher than this content
        if (sharedScope.isTransitionActive && state.isMatchFound) {
            drawRect(background, size = size.copy(height = size.width * ContainerMaxRatio))
        }
    }
}

/** The screen side of [containerTransform]. Only the screen that comes or goes is [moving]. */
@Composable
fun Modifier.screenContainer(
    state: SharedContentState?,
    shape: Shape,
    moving: Boolean,
    zIndex: Float,
): Modifier = if (state == null) {
    this
} else {
    sharedContainer(
        state = state,
        shape = shape,
        enter = if (moving) fadeIn(tween(FadeInMillis)) else EnterTransition.None,
        exit = if (moving) fadeOut(tween(FadeOutMillis, delayMillis = FadeOutDelayMillis)) else ExitTransition.None,
        zIndex = zIndex
    )
}

@Composable
private fun Modifier.sharedContainer(
    state: SharedContentState,
    shape: Shape,
    enter: EnterTransition,
    exit: ExitTransition,
    zIndex: Float,
): Modifier {
    val sharedScope = LocalSharedTransitionScope.current
    val visibilityScope = LocalScreenVisibilityScope.current
    if (sharedScope == null || visibilityScope == null) return this
    val clip = remember(shape) { ContainerClip(shape) }
    return with(sharedScope) {
        this@sharedContainer.sharedBounds(
            sharedContentState = state,
            animatedVisibilityScope = visibilityScope,
            enter = enter,
            exit = exit,
            boundsTransform = ContainerBounds,
            resizeMode = ResizeMode.scaleToBounds(ContentScale.FillWidth, Alignment.TopCenter),
            zIndexInOverlay = zIndex,
            clipInOverlayDuringTransition = clip
        )
    }
}

/**
 * The same transaction can be a row on both screens. It must not fly from one to the other when a
 * different container opens.
 */
private class OpenerConfig(
    private val key: String,
    private val openedContainer: () -> String?,
) : SharedContentConfig {
    override val SharedContentState.isEnabled: Boolean
        get() = openedContainer() == key
}

/**
 * The overlay can be drawn before the clip of the same frame is ready, and then it uses the last
 * one. That cuts off the top of a container that moves up, so the clip reaches one step ahead.
 */
private class ContainerClip(private val shape: Shape) : OverlayClip {
    private val path = Path()
    private var last = Rect.Zero
    private var beforeLast = Rect.Zero

    override fun getClipPath(
        sharedContentState: SharedContentState,
        bounds: Rect,
        layoutDirection: LayoutDirection,
        density: Density
    ): Path {
        if (bounds != last) {
            beforeLast = if (last.isEmpty) bounds else last
            last = bounds
        }
        val clip = Rect(
            left = min(bounds.left, 2 * bounds.left - beforeLast.left),
            top = min(bounds.top, 2 * bounds.top - beforeLast.top),
            right = max(bounds.right, 2 * bounds.right - beforeLast.right),
            bottom = max(bounds.bottom, 2 * bounds.bottom - beforeLast.bottom)
        )
        path.reset()
        path.addOutline(shape.createOutline(clip.size, layoutDirection, density))
        path.translate(clip.topLeft)
        return path
    }
}

// Higher than any screen is wide
private const val ContainerMaxRatio = 10f

private const val FadeInMillis = 100

// The screen stays opaque while it shrinks, and only near its row it gives way to it
private const val FadeOutDelayMillis = 130
private const val FadeOutMillis = 120

/** Also the pace of the screens that do not grow out of a container. */
const val ContainerStiffness = 380f

// No bounce: a screen that overshoots would show what is behind its edges
private val ContainerBounds = BoundsTransform { _, _ ->
    spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = ContainerStiffness,
        visibilityThreshold = Rect(1f, 1f, 1f, 1f)
    )
}

/**
 * Keeps a floating bar above the rows that grow or shrink, and below the screens that they open.
 */
@Composable
fun Modifier.floatsAboveContainers(): Modifier {
    val sharedScope = LocalSharedTransitionScope.current ?: return this
    return with(sharedScope) {
        this@floatsAboveContainers.renderInSharedTransitionScopeOverlay(zIndexInOverlay = 0.5f)
    }
}
