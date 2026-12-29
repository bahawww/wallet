@file:Suppress("CompositionLocalAllowlist")

package com.ivy.ui.kit.frame

import android.annotation.SuppressLint
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.min
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.KitTheme

/** How a window is laid out (07): the dock, the rail with one pane, or the rail with two panes. */
enum class KitLayout { Phone, Rail, TwoPane }

private val RailFrom = 600.dp
private val TwoPaneFrom = 840.dp
private val TwoPaneHeight = 480.dp

fun kitLayout(window: DpSize): KitLayout = when {
    window.width < RailFrom -> KitLayout.Phone
    window.width >= TwoPaneFrom && window.height >= TwoPaneHeight -> KitLayout.TwoPane
    else -> KitLayout.Rail
}

/** A wide window that is too low for a dialog: it takes the whole window in two columns. */
fun kitIsLow(window: DpSize): Boolean = window.width >= RailFrom && window.height < TwoPaneHeight

internal val RailWidth = 80.dp
private val LeftPaneMin = 360.dp
private val LeftPaneMax = 440.dp
private const val LeftPanePercent = 36

/** The left pane of two: 36% of what the rail leaves. */
fun kitLeftPaneWidth(window: Dp): Dp = ((window - RailWidth) * LeftPanePercent / 100).coerceIn(LeftPaneMin, LeftPaneMax)

/** The left pane is drawn and cut from this far outside its edge, under the rail: the shadows stay whole. */
internal val PaneGutter = 20.dp

/** The content of a pane is at most this wide, and at least [PaneEdge] from its edges. */
private val PaneContent = 480.dp
private val PaneEdge = 24.dp

/** A wider pane measures as this: the formulas of the screens then give at most [PaneContent]. */
private val PaneFormula = PaneContent + KitSize.Side + KitSize.Side

enum class KitSide { Only, Left, Right, Dialog, Full }

/** Where a part of a wide window is. [nav] is the navigation inset of its formulas. */
@Immutable
class KitPane(val side: KitSide, val isTwoColumn: Boolean, val nav: Dp, val leftTitle: String?)

/** Null = a phone. */
@SuppressLint("ComposeCompositionLocalUsage")
val LocalKitPane = compositionLocalOf<KitPane?> { null }

/**
 * The right pane has a back arrow only when a page stands under its topmost one (07). Navigation says so;
 * without that the arrow of its page is not drawn.
 */
@SuppressLint("ComposeCompositionLocalUsage")
val LocalKitRightBack = compositionLocalOf { false }

/** The real width of the pane, `Kit.window` may be smaller. */
@SuppressLint("ComposeCompositionLocalUsage")
internal val LocalKitPaneWidth = compositionLocalOf<Dp?> { null }

/** The whole window, also inside a pane. Null outside of [KitWindow]. */
@SuppressLint("ComposeCompositionLocalUsage")
internal val LocalKitScreen = staticCompositionLocalOf<DpSize?> { null }

/** The title of the left pane: the right one does not say it again. */
@Stable
internal class KitLeftTitle {
    var title: String? by mutableStateOf(null)
}

@SuppressLint("ComposeCompositionLocalUsage")
internal val LocalKitLeftTitle = staticCompositionLocalOf<KitLeftTitle?> { null }

/** The size of the whole window. */
@Composable
fun kitScreenSize(): DpSize = LocalKitScreen.current ?: Kit.window.size

/** The navigation inset of the formulas of a wide window: that of the phone less 10. */
internal fun wideNav(nav: Dp): Dp = max(0.dp, nav - 10.dp)

private val DialogNav = 8.dp

/** What the content of a KitPage keeps at its sides, without the gutter of the left pane. */
@Composable
internal fun kitSide(): Dp {
    val pane = LocalKitPane.current ?: return KitSize.Side
    val width = LocalKitPaneWidth.current
    return if (width == null || pane.side == KitSide.Dialog || pane.isTwoColumn) {
        KitSize.Side
    } else {
        max(PaneEdge, (width - kitGutter() - PaneContent) / 2)
    }
}

@Composable
internal fun kitGutter(): Dp = if (LocalKitPane.current?.side == KitSide.Left) PaneGutter else 0.dp

/** Buttons are at most 360 on a wide window, in a dialog and a sheet as wide as the content. */
@Composable
internal fun kitNarrowsButtons(): Boolean {
    val pane = LocalKitPane.current ?: return Kit.window.lebar
    return pane.side != KitSide.Dialog
}

/** [content] as if the window were [width] x [height]: `Kit.window` and [LocalKitPane] are those of the part. */
@Composable
internal fun KitPaneWindow(
    side: KitSide,
    isTwoColumn: Boolean,
    width: Dp,
    height: Dp,
    content: @Composable () -> Unit,
) {
    val parent = LocalWindowInfo.current
    val density = LocalDensity.current
    val window = remember(parent, density, width, height) {
        val pixels = with(density) { IntSize(min(width, PaneFormula).roundToPx(), height.roundToPx()) }
        object : WindowInfo {
            override val isWindowFocused: Boolean get() = parent.isWindowFocused
            override val containerSize: IntSize = pixels
        }
    }
    val nav = if (side == KitSide.Dialog) DialogNav else wideNav(rawInsets().nav)
    val leftTitle = LocalKitLeftTitle.current?.title.takeIf { side == KitSide.Right }
    val dark = Kit.colors.isDark
    CompositionLocalProvider(
        LocalWindowInfo provides window,
        LocalKitPane provides remember(side, isTwoColumn, nav, leftTitle) {
            KitPane(side, isTwoColumn, nav, leftTitle)
        },
        LocalKitPaneWidth provides width,
    ) {
        KitTheme(dark, content = content)
    }
}

/** A part of a wide window: where it is, what it cuts off, its own size and [LocalKitPane]. On a phone only [content]. */
@Composable
fun KitPaneBox(side: KitSide, content: @Composable () -> Unit) {
    val screen = kitScreenSize()
    val book = kitBook(screen, LocalKitFold.current)
    if (book == null && kitLayout(screen) == KitLayout.Phone) {
        content()
        return
    }
    val (x, width) = panePlace(screen, side, book)
    Box(Modifier.fillMaxSize().padding(start = x)) {
        Box(
            Modifier
                .width(width)
                .fillMaxHeight()
                .clipToBounds()
                .semantics { isTraversalGroup = true }
        ) {
            val dock = LocalKitDock.current
            val hideDock = book?.usesDock == true && side == KitSide.Right
            CompositionLocalProvider(LocalKitDock provides if (hideDock) KitDock.None else dock) {
                KitPaneWindow(side, isTwoColumn = false, width = width, height = screen.height, content = content)
            }
        }
    }
}

private val Line = 1.dp

private fun panePlace(screen: DpSize, side: KitSide, book: KitBook?): Pair<Dp, Dp> {
    if (book != null) return bookPlace(screen, side, book)
    val left = kitLeftPaneWidth(screen.width)
    return when (side) {
        KitSide.Only -> RailWidth to screen.width - RailWidth
        KitSide.Left -> RailWidth - PaneGutter to left + PaneGutter
        KitSide.Right -> RailWidth + left + Line to screen.width - RailWidth - left - Line
        KitSide.Dialog, KitSide.Full -> 0.dp to screen.width
    }
}

private fun bookPlace(screen: DpSize, side: KitSide, book: KitBook): Pair<Dp, Dp> {
    val gutter = if (book.rail > 0.dp) PaneGutter else 0.dp
    return when (side) {
        KitSide.Only -> book.rail to screen.width - book.rail
        KitSide.Left -> book.rail - gutter to book.leftEnd - book.rail + gutter
        KitSide.Right -> book.rightStart to screen.width - book.rightStart
        KitSide.Dialog, KitSide.Full -> 0.dp to screen.width
    }
}

fun kitPaneLine(screen: DpSize, fold: KitFold?): Dp {
    val book = kitBook(screen, fold)
    return book?.leftEnd ?: RailWidth + kitLeftPaneWidth(screen.width)
}

private val EmptyIcon = 72.dp
private val EmptyInkDark = Color(0xFF26262A)

/** Two panes and the line between them. Without [right] the icon of the empty list, or nothing while it loads. */
@Composable
fun KitPanes(
    left: @Composable () -> Unit,
    right: (@Composable () -> Unit)?,
    @DrawableRes emptyIcon: Int?,
) {
    val screen = kitScreenSize()
    val colors = Kit.colors
    val line = kitPaneLine(screen, LocalKitFold.current)
    Box(Modifier.fillMaxSize()) {
        KitPaneBox(KitSide.Left, left)
        Box(
            Modifier
                .padding(start = line)
                .width(Line)
                .fillMaxHeight()
                .background(colors.ln)
        )
        KitPaneBox(KitSide.Right) {
            if (right != null) {
                right()
            } else {
                Box(Modifier.fillMaxSize().background(Kit.colors.bg), Alignment.Center) {
                    if (emptyIcon != null) {
                        Image(
                            painter = painterResource(emptyIcon),
                            contentDescription = null,
                            modifier = Modifier.size(EmptyIcon).clearAndSetSemantics { },
                            colorFilter = ColorFilter.tint(if (colors.isDark) EmptyInkDark else colors.sel),
                        )
                    }
                }
            }
        }
    }
}

/**
 * The mark of what the right pane shows: a ground of [radius] behind it that reaches [top], [side] and [bottom] past it.
 * It moves nothing.
 */
fun Modifier.paneMark(selected: Boolean, radius: Dp, top: Dp, side: Dp, bottom: Dp): Modifier = composed {
    if (!selected) {
        this
    } else {
        val color = Kit.colors.sf
        semantics { this.selected = true }.drawBehind {
            drawRoundRect(
                color = color,
                topLeft = Offset(-side.toPx(), -top.toPx()),
                size = Size(size.width + 2 * side.toPx(), size.height + top.toPx() + bottom.toPx()),
                cornerRadius = CornerRadius(radius.toPx()),
            )
        }
    }
}
