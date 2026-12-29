@file:Suppress("CompositionLocalAllowlist")

package com.ivy.ui.kit.frame

import android.annotation.SuppressLint
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.ParentDataModifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.benda.LocalKitInsets
import com.ivy.ui.kit.kitFade
import com.ivy.ui.motion.backdropSource
import com.ivy.ui.motion.progressiveBlur
import com.ivy.ui.motion.rememberBackdrop

/** The end of the content is this far above the navigation bar: the dock fits there. */
private val DockSpace = 110.dp

/** Between the end of the content and a bottom slot. */
private val BottomGap = 24.dp
private val SlotBottom = 16.dp

/** Height of the tint below the status bar; the blur ends [BlurShort] above it. */
private val TintBelowStatus = 88.dp
private val BlurShort = 4.dp
private val FadeOverDock = 102.dp
private val FadeAlone = 102.dp

/** 02: a page without the dock fades over the navigation inset plus 30. */
private val FadeNone = 30.dp

/** A pane has no dock: its content ends this far above the navigation inset. */
private val PaneSpace = 32.dp
private val FadeSplit = 36.dp

/** The left half of a narrow book keeps the dock, so that half ends like a phone. */
@Composable
private fun clearsDock(pane: KitPane): Boolean {
    val book = kitBook(kitScreenSize(), LocalKitFold.current)
    return book?.usesDock == true && pane.side != KitSide.Right &&
        pane.side != KitSide.Dialog && pane.side != KitSide.Full
}

@Composable
private fun paneFloor(pane: KitPane?): Dp =
    if (pane == null || clearsDock(pane)) DockSpace else PaneSpace

/** In two columns the content starts 4 higher under the bar. */
private val SplitLift = 4.dp
private val FlushMax = 520.dp
private val KeysSide = 28.dp
private val ThreeButtons = 32.dp
private const val ScrolledDp = 8
private const val BlurFade = 220

/**
 * A page: [bar], blur, fades and the scrolling [content] with 20 at the sides. What goes from edge to edge: [kitBleed].
 * [bottom] stays at the bottom: KitButton, two buttons or KeypadPanel; the end of the content follows its height.
 * The space for the dock is there on every page. BigNumber and KitBar(mini) find each other through [LocalKitHero].
 * A [bottom] that goes to the edges and pads itself for the navigation bar says so with [kitFlush].
 */
@Suppress("CyclomaticComplexMethod")
@Composable
fun KitPage(
    bar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    scroll: LazyListState = rememberKitScroll(),
    bottom: (@Composable () -> Unit)? = null,
    hasBottomFade: Boolean = true,
    content: LazyListScope.() -> Unit,
) {
    val pane = LocalKitPane.current
    val table = kitTable(LocalKitFold.current)
    if (LocalKitTableForm.current && table != null && bottom != null) {
        TableForm(modifier, table, bottom) {
            CompositionLocalProvider(LocalKitTableForm provides false) {
                KitPage(bar, scroll = scroll, content = content)
            }
        }
        return
    }
    if (pane != null && pane.isTwoColumn && bottom != null) {
        TwoColumns(modifier, bottom) { KitPage(bar, scroll = scroll, content = content) }
        return
    }
    val side = kitSide()
    val gutter = kitGutter()
    val colors = Kit.colors
    val insets = kitInsets()
    val window = LocalKitWindowState.current
    val isStill = LocalKitInsets.current != null
    val hero = remember { KitHero() }
    val backdrop = rememberBackdrop()
    val density = LocalDensity.current
    val keyboard = with(density) { WindowInsets.ime.getBottom(this).toDp() }
    val floor = remember { mutableFloatStateOf(Float.MAX_VALUE) }
    val hasBottom = bottom != null

    if (window != null && !isStill) {
        DisposableEffect(window, scroll) {
            window.scrolls += scroll
            onDispose { window.scrolls -= scroll }
        }
        if (hasBottom) {
            DisposableEffect(window) {
                window.toastFloor = floor
                onDispose { if (window.toastFloor === floor) window.toastFloor = null }
            }
        }
    }

    val scrolled by remember(scroll, density) {
        val line = with(density) { ScrolledDp.dp.toPx() }
        derivedStateOf { scroll.firstVisibleItemIndex > 0 || scroll.firstVisibleItemScrollOffset > line }
    }
    val blur = animateFloatAsState(if (scrolled) 1f else 0f, kitFade(BlurFade), label = "bar")

    CompositionLocalProvider(LocalKitHero provides hero, LocalKitPageScroll provides scroll) {
        Box(
            modifier
                .fillMaxSize()
                .background(colors.bg)
                .onGloballyPositioned { hero.pageTop = it.positionInWindow().y }
        ) {
            Layout(
                modifier = Modifier.fillMaxSize(),
                contents = listOf(
                    {
                        LazyColumn(
                            state = scroll,
                            modifier = Modifier.fillMaxSize().backdropSource(backdrop),
                            contentPadding = PaddingValues(
                                start = side + gutter,
                                top = insets.status + KitSize.BarSpace -
                                    if (pane?.isTwoColumn == true) SplitLift else 0.dp,
                                end = side,
                                bottom = if (hasBottom) {
                                    BottomGap
                                } else {
                                    maxOf(insets.nav + paneFloor(pane), keyboard + BottomGap)
                                },
                            ),
                            content = content,
                        )
                    },
                    { bottom?.invoke() },
                ),
            ) { (list, slot), constraints ->
                val width = constraints.maxWidth
                val height = constraints.maxHeight
                val isFlush = slot.any { it.isFlush() }
                val start = gutter.roundToPx() + if (isFlush) 0 else side.roundToPx()
                val end = if (isFlush) 0 else side.roundToPx()
                var room = width - start - end
                // The keys of a pane are not wider than its content
                if (isFlush && pane != null && pane.side != KitSide.Dialog) {
                    room = minOf(room, FlushMax.roundToPx())
                }
                val below = if (isFlush) 0 else maxOf(insets.nav, keyboard).roundToPx() + SlotBottom.roundToPx()
                val slotted = slot.map {
                    it.measure(constraints.copy(minWidth = 0, maxWidth = room, minHeight = 0))
                }
                val taken = if (slotted.isEmpty()) 0 else slotted.sumOf { it.height } + below
                val rest = (height - taken).coerceAtLeast(0)
                val listed = list.map {
                    it.measure(constraints.copy(minHeight = rest, maxHeight = rest))
                }
                layout(width, height) {
                    listed.forEach { it.place(0, 0) }
                    if (slotted.isNotEmpty()) {
                        val top = coordinates?.takeIf { it.isAttached }?.positionInWindow()?.y
                        if (top != null) floor.floatValue = top + rest
                    }
                    var y = rest
                    slotted.forEach {
                        val centered = (width - start - end - it.width) / 2
                        it.place(start + centered, y)
                        y += it.height
                    }
                }
            }
            if (hasBottomFade) {
                BottomFade(hasBottom, colors.bg, Modifier.align(Alignment.BottomCenter))
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(insets.status + TintBelowStatus)
                    .graphicsLayer { alpha = blur.value }
                    .progressiveBlur(
                        backdrop = backdrop,
                        background = colors.bg,
                        tint = { colors.bg },
                        blurHeight = insets.status + TintBelowStatus - BlurShort,
                        isBlurred = { !isStill && window?.overlay?.isCovered != true && window?.isMenuOpen != true },
                        visible = { blur.value > 0f },
                    )
            )
            Box(Modifier.padding(top = insets.status)) { bar() }
        }
    }
}

/** A form on a table hinge: the page above the hinge, [bottom] below it. */
@Composable
private fun TableForm(
    modifier: Modifier,
    table: KitFold,
    bottom: @Composable () -> Unit,
    page: @Composable () -> Unit,
) {
    Box(modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().height(table.start).clipToBounds()) { page() }
        Box(
            Modifier.fillMaxSize().padding(top = table.end).background(Kit.colors.sf),
            Alignment.Center,
        ) {
            bottom()
        }
    }
}

/** A form of a wide window with keys: the page at the left, [bottom] at the right on a ground of its own. */
@Composable
private fun TwoColumns(modifier: Modifier, bottom: @Composable () -> Unit, page: @Composable () -> Unit) {
    Row(modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxHeight().clipToBounds()) { page() }
        Box(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(Kit.colors.sf)
                .padding(horizontal = KeysSide),
            Alignment.Center,
        ) {
            bottom()
        }
    }
}

/** Behind the dock a fade into the page. Above a bottom slot the content fades out before it is cut. */
@Composable
private fun BottomFade(hasBottom: Boolean, color: Color, modifier: Modifier = Modifier) {
    if (hasBottom) return
    val nav = kitInsets().nav
    val pane = LocalKitPane.current
    val dock = LocalKitDock.current
    val alone = when {
        pane == null && dock == KitDock.None -> FadeNone
        pane == null -> FadeAlone
        pane.isTwoColumn -> FadeSplit - nav
        clearsDock(pane) -> FadeAlone
        else -> PaneSpace
    }
    val hasDock = dock == KitDock.Tabs
    val solidAt = if (!hasDock && nav > ThreeButtons) .42f else .82f
    Box(
        modifier
            .fillMaxWidth()
            .height(nav + if (hasDock) FadeOverDock else alone)
            .drawBehind {
                drawRect(Brush.verticalGradient(0f to color.copy(alpha = 0f), solidAt to color, 1f to color))
            }
    )
}

private object KitFlush : ParentDataModifier {
    override fun Density.modifyParentData(parentData: Any?): Any = this@KitFlush
}

private fun Measurable.isFlush(): Boolean = parentData === KitFlush

/** For the content of `KitPage(bottom)` that goes to the edges and pads itself for the navigation bar: KeypadPanel. */
fun Modifier.kitFlush(): Modifier = then(KitFlush)

/** Where the big number of the page ends. KitPage provides one, BigNumber fills it with [heroEdge], KitBar(mini) reads it. */
@Stable
internal class KitHero {
    /** Bottom edge in px from the top of the window. Null = no number is composed: never there, or far above (then the first visible item is not 0). */
    var bottom: Float? by mutableStateOf(null)

    /** Top of the page in the window, in px. */
    var pageTop: Float by mutableFloatStateOf(0f)
}

@SuppressLint("ComposeCompositionLocalUsage")
internal val LocalKitHero = staticCompositionLocalOf<KitHero?> { null }

@SuppressLint("ComposeCompositionLocalUsage")
internal val LocalKitPageScroll = staticCompositionLocalOf<LazyListState?> { null }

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
    if (start == 0) return rememberLazyListState()
    // The insets come after the first frame of a snapshot: before them the page is too short for its end
    return key(kitInsets()) { rememberLazyListState(initialFirstVisibleItemScrollOffset = start) }
}

/** Wider than its parent by [side] on the left and on the right: rows of pills, the strip of categories. */
fun Modifier.kitBleed(side: Dp = KitSize.Side): Modifier = layout { measurable, constraints ->
    val extra = side.roundToPx() * 2
    val width = constraints.maxWidth + extra
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
}
