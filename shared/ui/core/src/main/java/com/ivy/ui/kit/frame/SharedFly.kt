@file:Suppress("CompositionLocalAllowlist")

package com.ivy.ui.kit.frame

import android.annotation.SuppressLint
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import com.ivy.ui.kit.KitCurve
import com.ivy.ui.kit.KitTime

/** The keys of the objects of one page. NavigationRoot keeps one for each page. */
@Stable
class KitFlyPage {
    private val owners = HashMap<String, Any>()
    private val shown = HashSet<String>()

    /** Is an object with a key that [matches] in the window right now? */
    fun shows(matches: (String) -> Boolean): Boolean = shown.any(matches)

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
}

/** What [sharedFly] needs of the page around it. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Stable
class KitFly(
    val transition: SharedTransitionScope,
    val visibility: AnimatedVisibilityScope,
    val page: KitFlyPage,
    val isEnabled: () -> Boolean = { true },
)

/** NavigationRoot gives it. Null in a snapshot, in a layer and in two panes. */
@SuppressLint("ComposeCompositionLocalUsage")
val LocalKitFly = staticCompositionLocalOf<KitFly?> { null }

/** Tracks whether a [sharedFly] element currently has a match in the active shared transition. */
@Stable
class KitFlyState {
    internal var isMatched: () -> Boolean = { false }
}

@Composable
fun rememberKitFlyState(): KitFlyState = remember { KitFlyState() }

/**
 * The object flies between two pages that have the same [key] ("Kunci SharedFly" in 02-peta). Null, a snapshot, two panes: nothing.
 * [above] false: it flies inside its page, so what covers it at rest also covers it on the way (a card between cards).
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Suppress("ModifierComposable", "ReturnCount")
@Composable
fun Modifier.sharedFly(key: String?, above: Boolean = true, state: KitFlyState? = null): Modifier {
    val fly = LocalKitFly.current
    if (key == null || fly == null) {
        state?.isMatched = { false }
        return this
    }
    val owner = remember(fly.page, key) { Any() }
    DisposableEffect(fly.page, key) { onDispose { fly.page.leave(key, owner) } }
    if (!fly.page.claim(key, owner)) {
        state?.isMatched = { false }
        return this
    }
    val placed = onGloballyPositioned {
        val bounds = it.boundsInWindow()
        fly.page.place(key, bounds.width > 0f && bounds.height > 0f)
    }
    if (!fly.isEnabled()) {
        state?.isMatched = { false }
        return placed
    }
    return with(fly.transition) {
        val shared = rememberSharedContentState(key)
        state?.isMatched = { shared.isMatchFound }
        placed.sharedBounds(
            sharedContentState = shared,
            animatedVisibilityScope = fly.visibility,
            boundsTransform = BoundsTransform { _, _ -> tween(KitTime.Fly, easing = KitCurve.Move) },
            resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.FillWidth, Alignment.TopStart),
            renderInOverlayDuringTransition = above,
        )
    }
}

/** Keeps an element above flying siblings (which draw at zIndex 0) while its shared transition is active. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Suppress("ModifierComposable")
@Composable
fun Modifier.sharedFlyOverlay(
    state: KitFlyState? = null,
    enabled: Boolean = true,
    zIndex: Float = 1f,
): Modifier {
    val fly = LocalKitFly.current
    if (!enabled || fly == null) return this
    return with(fly.transition) {
        renderInSharedTransitionScopeOverlay(
            zIndexInOverlay = zIndex,
            renderInOverlay = { isTransitionActive && fly.isEnabled() && (state == null || state.isMatched()) },
        )
    }
}

/** The big number of Beranda and Akun: the same label and amount on both = it flies. For `BigNumber(flyKey)`. */
fun heroKey(label: String, amount: Double, currency: String): String = "hd-$label-$currency-$amount"
