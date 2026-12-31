@file:Suppress("CompositionLocalAllowlist")

package com.ivy.ui.kit.frame

import android.annotation.SuppressLint
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitCurve
import com.ivy.ui.kit.KitTime
import com.ivy.ui.kit.ShadowLayerRoom
import com.ivy.ui.kit.kitShadowLayer
import com.ivy.ui.kit.kitTween
import com.ivy.ui.motion.LocalScreenVisibilityScope

/** The keys of the objects of one page. NavigationRoot keeps one for each page. */
@Stable
class KitFlyPage {
    private val owners = HashMap<String, Any>()
    private val shown = HashSet<String>()
    private val calOwners = LinkedHashMap<Any, Boolean>()

    /** Is an object with a key that [matches] in the window right now? */
    fun shows(matches: (String) -> Boolean): Boolean =
        shown.any(matches) || (calOwners.values.any { it } && matches("cal"))

    /** Only the first object of a key flies. */
    internal fun claim(key: String, owner: Any): Boolean = owners.getOrPut(key) { owner } === owner

    internal fun place(key: String, isShown: Boolean) {
        if (isShown) shown += key else shown -= key
    }

    internal fun leave(key: String, owner: Any) {
        if (owners[key] === owner) {
            owners -= key
            shown -= key
        }
    }

    internal fun placeCal(owner: Any, isShown: Boolean) {
        calOwners[owner] = isShown
    }

    internal fun leaveCal(owner: Any) {
        calOwners -= owner
    }
}

/** What [sharedFly] needs of the page around it. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Stable
class KitFly(
    val transition: SharedTransitionScope,
    val visibility: AnimatedVisibilityScope,
    val page: KitFlyPage,
    val isEnabled: () -> Boolean = { true },
    val allows: (String) -> Boolean = { true },
    val calendar: CalendarFlightState? = null,
    val pageId: Int = -1,
)

/** NavigationRoot gives it. Null in a snapshot, in a layer and in two panes. */
@SuppressLint("ComposeCompositionLocalUsage")
val LocalKitFly = staticCompositionLocalOf<KitFly?> { null }

@OptIn(ExperimentalSharedTransitionApi::class)
private object NoOverlayClip : SharedTransitionScope.OverlayClip {
    override fun getClipPath(
        sharedContentState: SharedTransitionScope.SharedContentState,
        bounds: Rect,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Path? = null
}

private const val BadgeDelay = KitTime.Fly * 45 / 100
private const val BadgeOutMillis = 120
private const val BadgeRestScale = .7f

/**
 * The object flies between two pages that have the same [key] ("Kunci SharedFly" in 02-peta). Null, a snapshot, two panes: nothing.
 * [above] false: it flies inside its page, so what covers it at rest also covers it on the way (a card between cards).
 * [clipInOverlay] false: children drawn outside the layout bounds (such as a date badge on a detail tile) stay unclipped.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Suppress("ModifierComposable", "ReturnCount")
@Composable
fun Modifier.sharedFly(key: String?, above: Boolean = true, clipInOverlay: Boolean = true): Modifier {
    val fly = LocalKitFly.current
    if (key == null || fly == null) return this
    val owner = remember(fly.page, key) { Any() }
    DisposableEffect(fly.page, key) { onDispose { fly.page.leave(key, owner) } }
    if (!fly.page.claim(key, owner)) return this
    val placed = onGloballyPositioned {
        val bounds = it.boundsInWindow()
        fly.page.place(key, bounds.width > 0f && bounds.height > 0f)
    }
    val isAllowed by remember(fly, key) { derivedStateOf { fly.isEnabled() && fly.allows(key) } }
    if (!isAllowed) return placed
    return with(fly.transition) {
        val shared = rememberSharedContentState(key)
        val boundsTransform = BoundsTransform { _, _ -> tween(KitTime.Fly, easing = KitCurve.Move) }
        val resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.FillWidth, Alignment.TopStart)
        val enter = fadeIn(tween(KitTime.MeltOut, easing = KitCurve.Out))
        val exit = fadeOut(tween(KitTime.MeltOut, easing = KitCurve.Out))
        if (clipInOverlay) {
            placed.sharedBounds(
                sharedContentState = shared,
                animatedVisibilityScope = fly.visibility,
                enter = enter,
                exit = exit,
                boundsTransform = boundsTransform,
                resizeMode = resizeMode,
                renderInOverlayDuringTransition = above,
            )
        } else {
            placed.sharedBounds(
                sharedContentState = shared,
                animatedVisibilityScope = fly.visibility,
                enter = enter,
                exit = exit,
                boundsTransform = boundsTransform,
                resizeMode = resizeMode,
                renderInOverlayDuringTransition = above,
                clipInOverlayDuringTransition = NoOverlayClip,
            )
        }
    }
}

/**
 * A detail tile whose [badge] stays inside the same [sharedFly] box so both move and scale as one
 * unclipped object, with the badge always drawn on top. The layout size stays [size] by [size].
 * The tile tilts from 0 to [tiltDegrees] on entry; the badge fades in late and leaves first.
 */
@Suppress("LongParameterList")
@Composable
fun KitFlyingTile(
    flyKey: String?,
    size: Dp,
    tiltDegrees: Float,
    badgeOffset: DpOffset,
    modifier: Modifier = Modifier,
    badge: (@Composable () -> Unit)? = null,
    face: @Composable (Modifier) -> Unit,
) {
    val visibility = LocalScreenVisibilityScope.current
    val calm = Kit.calm
    val rest = remember { mutableFloatStateOf(1f) }
    val tilt: State<Float> = if (calm || visibility == null) {
        rest
    } else {
        visibility.transition.animateFloat(
            transitionSpec = { kitTween(KitTime.Fly) },
            label = "tileTilt",
        ) { if (it == EnterExitState.Visible) 1f else 0f }
    }
    val label: State<Float> = if (calm || visibility == null) {
        rest
    } else {
        visibility.transition.animateFloat(
            transitionSpec = {
                if (targetState == EnterExitState.Visible) {
                    tween(KitTime.Fly - BadgeDelay, BadgeDelay, KitCurve.Out)
                } else {
                    tween(BadgeOutMillis, 0, KitCurve.Out)
                }
            },
            label = "tileBadge",
        ) { if (it == EnterExitState.Visible) 1f else 0f }
    }
    Box(
        modifier
            .sharedFly(flyKey, clipInOverlay = false)
            .size(size)
            .clearAndSetSemantics { }
    ) {
        face(Modifier.graphicsLayer { rotationZ = tiltDegrees * tilt.value })
        if (badge != null) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = badgeOffset.x, y = badgeOffset.y)
                    .kitShadowLayer(ShadowLayerRoom) {
                        val shown = label.value
                        alpha = shown
                        scaleX = BadgeRestScale + (1f - BadgeRestScale) * shown
                        scaleY = BadgeRestScale + (1f - BadgeRestScale) * shown
                    }
            ) {
                badge()
            }
        }
    }
}

/** The big number of Beranda and Akun: the same label and amount on both = it flies. For `BigNumber(flyKey)`. */
fun heroKey(label: String, amount: Double, currency: String): String = "hd-$label-$currency-$amount"
