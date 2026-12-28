package com.ivy.ui.kit.frame

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitHaptic
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.KitTime
import com.ivy.ui.kit.component.kitPressScale
import com.ivy.ui.kit.kitFade
import com.ivy.ui.kit.kitHaptic
import com.ivy.ui.kit.kitTween
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

private val TitleSide = 8.dp
private val BarSide = 8.dp
private val TitleHeight = 44.dp
private val TipGap = 2.dp
private val TipMargin = 8.dp
private const val TipStays = 900L
private const val TipIn = 160
private const val PressFade = 300
private const val MiniFade = 200
private const val MiniMove = 320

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
    val pane = LocalKitPane.current
    val isDialog = pane?.side == KitSide.Dialog
    val back = stringResource(if (isDialog) R.string.k3_common_close else R.string.k3_common_back)
    // As wide as the content and 12 more at each side
    val extra = kitSide() - KitSize.Side
    val isRepeat = pane?.side == KitSide.Right && title == pane.leftTitle && !hasArrow && subtitle == null
    val leftTitle = LocalKitLeftTitle.current
    if (pane?.side == KitSide.Left && leftTitle != null) {
        SideEffect { leftTitle.title = title }
    }
    val shownBack = backOf(pane, onBack)
    val named = if (pane != null) Modifier.semantics { paneTitle = title } else Modifier
    Layout(
        modifier = modifier.fillMaxWidth().padding(start = kitGutter()).then(named),
        contents = listOf(
            {
                if (left != null) {
                    left()
                } else if (shownBack != null) {
                    BarIcon(if (isDialog) R.drawable.kit_x else R.drawable.kit_left, back, shownBack)
                }
            },
            {
                BarMiddle(mini) { swap ->
                    if (isRepeat) {
                        Box(swap)
                    } else if (subtitle != null) {
                        TwoLines(title, subtitle, onTitle, swap, onSwipeTitle)
                    } else {
                        BarTitle(title, onTitle, swap, hasArrow, onSwipeTitle)
                    }
                }
            },
            { Row(verticalAlignment = Alignment.CenterVertically, content = right) },
        ),
    ) { (lefts, middles, rights), constraints ->
        val width = constraints.maxWidth
        val edge = (BarSide + extra).roundToPx()
        val loose = Constraints(maxWidth = width)
        val start = lefts.map { it.measure(loose) }
        val end = rights.map { it.measure(loose) }
        // Both sides as wide as the wider one, so the title is in the middle of the window
        val widest = maxOf(start.maxOfOrNull { it.width } ?: 0, end.maxOfOrNull { it.width } ?: 0)
        val side = maxOf(widest, KitSize.Touch.roundToPx())
        // The room around the title may lie under the icons: with a large font the title needs it
        val room = (width - 2 * edge - 2 * side + 2 * TitleSide.roundToPx()).coerceIn(0, width)
        val middle = middles.map { it.measure(Constraints(maxWidth = room)) }
        val height = maxOf(KitSize.Bar.roundToPx(), middle.maxOfOrNull { it.height } ?: 0)
        layout(width, height) {
            start.forEach { it.place(edge, (height - it.height) / 2) }
            middle.forEach { it.place((width - it.width) / 2, (height - it.height) / 2) }
            end.forEach { it.place(width - edge - it.width, (height - it.height) / 2) }
        }
    }
}

/** The arrow of a page, unless it is the right pane with nothing under it. */
@Composable
private fun backOf(pane: KitPane?, onBack: (() -> Unit)?): (() -> Unit)? =
    onBack.takeUnless { pane?.side == KitSide.Right && !LocalKitRightBack.current }

/** The title, and the amount that takes its place once the big number has passed under the bar. */
@Composable
private fun BarMiddle(mini: String?, title: @Composable (Modifier) -> Unit) {
    val hero = LocalKitHero.current
    val scroll = LocalKitPageScroll.current
    val density = LocalDensity.current
    val status = kitInsets().status
    val line = with(density) { (status + KitSize.BarSpace).toPx() }
    val isPast = {
        val bottom = hero?.bottom
        if (bottom != null) bottom - hero.pageTop <= line else (scroll?.firstVisibleItemIndex ?: 0) > 0
    }
    if (mini == null) {
        title(Modifier)
        return
    }
    val calm = Kit.calm
    val fade = remember { Animatable(0f) }
    val move = remember { Animatable(0f) }
    val past by rememberUpdatedState(isPast)
    if (!calm) {
        LaunchedEffect(Unit) {
            snapshotFlow { past() }.collectLatest {
                val to = if (it) 1f else 0f
                coroutineScope {
                    launch { fade.animateTo(to, kitFade(MiniFade)) }
                    launch { move.animateTo(to, kitTween(MiniMove)) }
                }
            }
        }
    }
    // Without motion it is read while drawing: the position is known by then, and nothing composes again
    val gone = if (calm) {
        Modifier.drawWithContent { if (!isPast()) drawContent() }
    } else {
        Modifier.graphicsLayer {
            alpha = 1f - fade.value
            translationY = -8.dp.toPx() * move.value
        }
    }
    val here = if (calm) {
        Modifier.drawWithContent { if (isPast()) drawContent() }
    } else {
        Modifier.graphicsLayer {
            alpha = fade.value
            translationY = 8.dp.toPx() * (1f - move.value)
        }
    }
    Box(contentAlignment = Alignment.Center) {
        title(gone)
        BasicText(
            text = mini,
            modifier = here.clearAndSetSemantics { },
            style = Kit.type.bar.copy(color = Kit.colors.on),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The name of an account with the period under it. */
@Composable
private fun TwoLines(
    name: String,
    period: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    onSwipe: ((isNext: Boolean) -> Unit)? = null,
) {
    val colors = Kit.colors
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier
            .swipeTitle(onSwipe)
            .kitPressScale(interaction)
            .heightIn(min = KitSize.Touch)
            .then(
                if (onClick != null) {
                    Modifier.clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        BasicText(
            text = name,
            style = Kit.type.bar.copy(color = colors.on),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                text = period,
                modifier = Modifier.weight(1f, fill = false),
                style = Kit.type.style(13, Kit.type.kb, 1.3f, Kit.type.label.fontWeight!!, -.0185f)
                    .copy(color = colors.on2),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (onClick != null) Arrow(14.dp)
        }
    }
}

@Composable
private fun Arrow(size: Dp) {
    Image(
        painter = painterResource(R.drawable.kit_down),
        contentDescription = null,
        modifier = Modifier.size(size),
        colorFilter = ColorFilter.tint(Kit.colors.on2),
    )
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
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier
            .swipeTitle(onSwipe)
            .kitPressScale(interaction)
            .heightIn(min = TitleHeight)
            .then(
                if (onClick != null) {
                    Modifier.clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = TitleSide),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = text,
            modifier = Modifier.weight(1f, fill = false),
            style = Kit.type.bar.copy(color = Kit.colors.on),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (hasArrow) {
            Spacer(Modifier.width(3.dp))
            Arrow(KitSize.IconSmall)
        }
    }
}

/** A title pulled more than 32 to the side goes to the month beside it: to the left = the next one. */
@Suppress("ModifierComposable")
@Composable
private fun Modifier.swipeTitle(onSwipe: ((isNext: Boolean) -> Unit)?): Modifier {
    if (onSwipe == null) return this
    val swipe by rememberUpdatedState(onSwipe)
    return pointerInput(Unit) {
        var way = 0f
        detectHorizontalDragGestures(
            onDragStart = { way = 0f },
            onDragEnd = { if (kotlin.math.abs(way) > 32.dp.toPx()) swipe(way < 0f) },
        ) { change, amount ->
            change.consume()
            way += amount
        }
    }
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
    val colors = Kit.colors
    val window = LocalKitWindowState.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val preview = LocalKitPreview.current
    val tip = remember(description) { KitTip(description) }
    val interaction = remember { MutableInteractionSource() }
    val press = remember { Animatable(0f) }
    LaunchedEffect(interaction) {
        interaction.interactions.collectLatest {
            when (it) {
                is PressInteraction.Press -> press.snapTo(1f)
                is PressInteraction.Release, is PressInteraction.Cancel -> press.animateTo(0f, kitFade(PressFade))
            }
        }
    }
    if (window != null) {
        DisposableEffect(window, tip) {
            if (preview.held == description) window.tip = tip
            onDispose { if (window.tip === tip) window.tip = null }
        }
    }
    val hold = Modifier.pointerInput(window, tip) {
        val slop = 10.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var isOver = false
            val ended = withTimeoutOrNull(KitTime.HoldIcon) {
                while (!isOver) {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
                    isOver = change == null || !change.pressed || change.isConsumed ||
                        (change.position - down.position).getDistance() > slop
                }
            }
            if (ended == null && window != null) {
                view.kitHaptic(KitHaptic.Tick)
                window.tip = tip
                // Nothing is tapped any more
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    event.changes.forEach { it.consume() }
                } while (event.changes.any { it.pressed })
                scope.launch {
                    delay(TipStays)
                    if (window.tip === tip) window.tip = null
                }
            }
        }
    }
    Box(
        modifier
            .size(KitSize.Touch)
            .onGloballyPositioned { tip.anchor = it.boundsInWindow() }
            .drawBehind {
                if (isOn) drawCircle(colors.sf, radius = 20.dp.toPx())
                if (press.value > 0f) drawCircle(colors.sf, alpha = press.value)
            }
            .then(if (enabled) hold else Modifier)
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(icon),
            contentDescription = null,
            modifier = Modifier.size(size),
            colorFilter = ColorFilter.tint(if (enabled) colors.on else colors.on3),
        )
    }
}

/** The name of an icon that is held. [anchor] = the icon in the window. */
@Stable
internal class KitTip(val text: String) {
    var anchor: Rect by mutableStateOf(Rect.Zero)
}

/** Above sheets: the name of a held icon and the menu of a sorted row. */
@Composable
internal fun KitTopLayer(state: KitWindowState) {
    state.topMenu?.let { menu ->
        CompositionLocalProvider(menu.locals) { menu.content() }
    }
    IconTip(state.tip)
}

@Composable
private fun IconTip(tip: KitTip?) {
    if (tip == null) return
    val colors = Kit.colors
    val calm = Kit.calm
    val shown = remember(tip) { Animatable(if (calm) 1f else 0f) }
    LaunchedEffect(tip) { shown.animateTo(1f, kitFade(TipIn)) }
    val origin = remember { arrayOf(Offset.Zero) }
    Layout(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { origin[0] = it.positionInWindow() },
        content = {
            BasicText(
                text = tip.text,
                modifier = Modifier
                    .graphicsLayer {
                        alpha = shown.value
                        translationY = -4.dp.toPx() * (1f - shown.value)
                    }
                    .drawBehind {
                        drawRoundRect(colors.pri, cornerRadius = CornerRadius(12.dp.toPx()))
                    }
                    .padding(horizontal = 12.dp, vertical = 7.dp)
                    // Already read on the icon
                    .clearAndSetSemantics { },
                style = Kit.type.style(13, Kit.type.k, 1.3f, Kit.type.button.fontWeight!!, -.0185f)
                    .copy(color = colors.onpri),
                maxLines = 1,
            )
        }
    ) { measurables, constraints ->
        val margin = TipMargin.roundToPx()
        val label = measurables.first().measure(Constraints(maxWidth = constraints.maxWidth - 2 * margin))
        layout(constraints.maxWidth, constraints.maxHeight) {
            val anchor = tip.anchor.translate(-origin[0].x, -origin[0].y)
            val x = (anchor.center.x.toInt() - label.width / 2)
                .coerceIn(margin, (constraints.maxWidth - margin - label.width).coerceAtLeast(margin))
            label.place(x, anchor.bottom.toInt() + TipGap.roundToPx())
        }
    }
}
