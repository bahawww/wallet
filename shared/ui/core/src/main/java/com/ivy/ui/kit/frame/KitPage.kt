@file:Suppress("CompositionLocalAllowlist")

package com.ivy.ui.kit.frame

import android.annotation.SuppressLint
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.ui.kit.KitSize

/**
 * A page: [bar], blur, fades and the scrolling [content] with 20 at the sides. What goes from edge to edge: [kitBleed].
 * [bottom] stays at the bottom: KitButton, two buttons or KeypadPanel; the end of the content follows its height.
 * The space for the dock is there on every page. BigNumber and KitBar(mini) find each other through [LocalKitHero].
 */
@Composable
fun KitPage(
    bar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    scroll: LazyListState = rememberKitScroll(),
    bottom: (@Composable () -> Unit)? = null,
    hasBottomFade: Boolean = true,
    content: LazyListScope.() -> Unit,
) {
    TODO("02 KitPage")
}

/** Where the big number of the page ends. KitPage provides one, BigNumber fills it with [heroEdge], KitBar(mini) reads it. */
@Stable
internal class KitHero {
    /** Bottom edge in px from the top of the window. Null = no number is composed: never there, or far above (then the first visible item is not 0). */
    var bottom: Float? by mutableStateOf(null)
}

@SuppressLint("ComposeCompositionLocalUsage")
internal val LocalKitHero = staticCompositionLocalOf<KitHero?> { null }

/** On the text of BigNumber, but not with place Sheet (a sheet sees the locals of its page). Outside of a KitPage it does nothing. */
@Suppress("ModifierComposable")
@Composable
internal fun Modifier.heroEdge(): Modifier {
    val hero = LocalKitHero.current ?: return this
    DisposableEffect(hero) { onDispose { hero.bottom = null } }
    return onGloballyPositioned { hero.bottom = it.positionInWindow().y + it.size.height }
}

/** The scroll of a page. In a snapshot it starts at `scroll` of KitShot. */
@Composable
fun rememberKitScroll(): LazyListState {
    val start = with(LocalDensity.current) { LocalKitPreview.current.scroll.dp.roundToPx() }
    return rememberLazyListState(initialFirstVisibleItemScrollOffset = start)
}

/** Wider than its parent by [side] on the left and on the right: rows of pills, the strip of categories. */
fun Modifier.kitBleed(side: Dp = KitSize.Side): Modifier = layout { measurable, constraints ->
    val extra = side.roundToPx() * 2
    val width = constraints.maxWidth + extra
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
}

/**
 * [onBack] null = a tab, nothing on the left unless [left]. [onTitle] makes the title a button, [hasArrow] puts the arrow
 * beside it (a period has one, the name of a budget does not). [onSwipeTitle] true = next month. [subtitle] only on the
 * page of one account. [mini] = the amount of BigNumber without Rp, it takes the place of the title once that is gone.
 */
@Composable
fun KitBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    left: (@Composable () -> Unit)? = null,
    mini: String? = null,
    subtitle: String? = null,
    onTitle: (() -> Unit)? = null,
    hasArrow: Boolean = onTitle != null,
    onSwipeTitle: ((isNext: Boolean) -> Unit)? = null,
    right: @Composable RowScope.() -> Unit = {},
) {
    TODO("02 KitBar")
}

/** The title of [KitBar] on its own. */
@Composable
fun BarTitle(
    text: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    hasArrow: Boolean = onClick != null,
    onSwipe: ((isNext: Boolean) -> Unit)? = null,
) {
    TODO("02 BarTitle")
}

/** 48x48. Held for 420 ms it shows [description] below itself (IconTip). [isOn] = a gray circle of 40 behind it, only the calculator. */
@Composable
fun BarIcon(
    @DrawableRes icon: Int,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = KitSize.Icon,
    enabled: Boolean = true,
    isOn: Boolean = false,
) {
    TODO("02 BarIcon")
}
