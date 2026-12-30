package com.ivy.ui.kit.frame

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitHaptic
import com.ivy.ui.kit.KitRadius
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.KitTime
import com.ivy.ui.kit.ShadowLayerRoom
import com.ivy.ui.kit.benda.LocalKitInsets
import com.ivy.ui.kit.kitDrops
import com.ivy.ui.kit.kitFade
import com.ivy.ui.kit.kitHaptic
import com.ivy.ui.kit.kitShadowLayer
import com.ivy.ui.kit.kitTap
import com.ivy.ui.kit.kitTween
import com.ivy.ui.motion.Backdrop
import com.ivy.ui.motion.backdropBlur
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot

private val AddSize = 62.dp
private val DockBottom = 12.dp
private val DockPadding = 6.dp
private val DockBlur = 41.dp
private val VeilBlur = 31.dp
private const val VeilAlpha = .6f
private const val DockSaturation = 1.6f

/** Width of the window less the margins, the add button and the padding of the dock. */
private val DockTaken = 122.dp

/** Shared duration and slide distance for the dock bar and + button. */
internal const val DockTransitionMillis: Int = KitTime.Page
internal val DockSlideOffset: Dp = 40.dp

internal fun dockTranslationY(progress: Float, distancePx: Float): Float =
    (1f - progress.coerceIn(0f, 1f)) * distancePx

internal fun isDockElementShown(isTargetShown: Boolean, progress: Float): Boolean =
    isTargetShown || progress > 0f

/**
 * Drives the dock bar and + button hide/show progress. When both move together
 * (e.g. Tabs <-> None) a single Animatable step updates both so fade and slide stay locked.
 */
@Stable
internal class DockMotion(initial: KitDock) {
    private var barState by mutableFloatStateOf(if (initial == KitDock.Tabs) 1f else 0f)
    private var addState by mutableFloatStateOf(if (initial != KitDock.None) 1f else 0f)
    private val barAnim = Animatable(barState)
    private val addAnim = Animatable(addState)

    val barProgress: Float get() = barState
    val addProgress: Float get() = addState

    suspend fun moveTo(dock: KitDock, calm: Boolean) {
        val nextBar = if (dock == KitDock.Tabs) 1f else 0f
        val nextAdd = if (dock != KitDock.None) 1f else 0f
        if (calm) {
            barAnim.snapTo(nextBar)
            addAnim.snapTo(nextAdd)
            barState = nextBar
            addState = nextAdd
            return
        }
        val spec = kitTween<Float>(DockTransitionMillis)
        val barMoves = barState != nextBar
        val addMoves = addState != nextAdd
        val sameTarget = nextBar == nextAdd && barState == addState
        if (barMoves && addMoves && sameTarget) {
            val driver = Animatable(barState)
            driver.animateTo(nextBar, spec) {
                barState = value
                addState = value
            }
            barAnim.snapTo(nextBar)
            addAnim.snapTo(nextAdd)
            return
        }
        coroutineScope {
            if (barMoves) {
                launch {
                    barAnim.snapTo(barState)
                    barAnim.animateTo(nextBar, spec) { barState = value }
                }
            }
            if (addMoves) {
                launch {
                    addAnim.snapTo(addState)
                    addAnim.animateTo(nextAdd, spec) { addState = value }
                }
            }
        }
    }
}

internal enum class DockItem(
    val tab: KitTab,
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
    @param:DrawableRes val filled: Int
) {
    Home(KitTab.Home, R.string.k3_common_home, R.drawable.kit_home_o, R.drawable.kit_home),
    Insight(KitTab.Insight, R.string.k3_common_insight, R.drawable.kit_chart_o, R.drawable.kit_chart),
    More(KitTab.More, R.string.k3_common_more, R.drawable.kit_more_o, R.drawable.kit_more),
}

/** Top to bottom in the menu. */
internal enum class MenuItem(val add: KitAdd, @param:StringRes val label: Int, @param:DrawableRes val icon: Int) {
    Template(KitAdd.Template, R.string.k3_common_template, R.drawable.kit_template),
    Subscription(KitAdd.Subscription, R.string.k3_common_subscription, R.drawable.kit_calendar),
    Transfer(KitAdd.Transfer, R.string.k3_common_transfer, R.drawable.kit_cat_transfer),
    Income(KitAdd.Income, R.string.k3_common_income, R.drawable.kit_in),
    Expense(KitAdd.Expense, R.string.k3_common_expense, R.drawable.kit_out),
}

/** Left to right in the pill of the swipe. */
private val SwipeItems = persistentListOf(MenuItem.Income, MenuItem.Expense, MenuItem.Transfer)

/** On the rail Expense comes first: it is next to the button. */
internal val RailSwipeItems = persistentListOf(MenuItem.Expense, MenuItem.Income, MenuItem.Transfer)

/** The swipe of the rail: the first target starts this far from the left of the window, each is this wide. */
private val RailSwipeFrom = 84.dp
private val RailSwipeSlot = 64.dp
private val RailSwipeHigh = 60.dp

/** Dock, add button, AddMenu, AddSwipe. [backdrop] is the page under them. */
@Composable
internal fun KitDockLayer(floating: KitFloating, state: KitWindowState, backdrop: Backdrop) {
    if (kitUsesRail()) {
        KitRailLayer(floating, state, backdrop)
        return
    }
    val nav = kitInsets().nav
    val dock = if (state.isDockHidden) KitDock.None else floating.dock
    val motion = remember { DockMotion(dock) }
    val calm = Kit.calm
    LaunchedEffect(dock, calm) { motion.moveTo(dock, calm) }
    val barTargetShown = dock == KitDock.Tabs
    val addTargetShown = dock != KitDock.None
    val barVisible by remember(barTargetShown) {
        derivedStateOf { isDockElementShown(barTargetShown, motion.barProgress) }
    }
    val addVisible by remember(addTargetShown) {
        derivedStateOf { isDockElementShown(addTargetShown, motion.addProgress) }
    }
    // A book hinge with a narrow left half keeps the dock on that half only (07)
    val span = kitBook(kitScreenSize(), LocalKitFold.current)?.takeIf { it.usesDock }?.leftEnd
    // Glass only while nothing covers it: it would blur the page again on every frame
    val isSolid = state.overlay.isCovered || state.isMenuOpen || LocalKitInsets.current != null
    var plusPull by remember { mutableStateOf(Offset.Zero) }
    Box(if (span == null) Modifier.fillMaxSize() else Modifier.width(span).fillMaxHeight()) {
        MenuVeil(state, backdrop)
        if (barVisible) {
            DockBar(
                floating = floating,
                state = state,
                backdrop = backdrop,
                isSolid = isSolid,
                isShown = barTargetShown,
                progress = { motion.barProgress },
                span = span ?: Kit.window.size.width,
            )
        }
        AddMenu(
            floating,
            state,
            Modifier.align(Alignment.BottomEnd).padding(end = KitSize.Side, bottom = nav + 86.dp),
            Alignment.End,
        )
        SwipePill(
            state,
            SwipeItems,
            Modifier.align(Alignment.BottomEnd).padding(end = KitSize.Side, bottom = nav + 90.dp),
        )
        if (addVisible) {
            AddButton(
                floating = floating,
                state = state,
                isShown = addTargetShown,
                isRail = false,
                progress = { motion.addProgress },
                pull = { plusPull },
                onPull = { plusPull = it },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = KitSize.Side, bottom = nav + DockBottom)
            )
        }
    }
    if (state.isMenuOpen && LocalKitInsets.current == null) {
        BackHandler { state.isMenuOpen = false }
    }
}

@Composable
internal fun MenuVeil(state: KitWindowState, backdrop: Backdrop) {
    val shown by animateFloatAsState(if (state.isMenuOpen) 1f else 0f, kitFade(250), label = "veil")
    if (!state.isMenuOpen && shown == 0f) return
    val tint = Kit.colors.bg.copy(alpha = VeilAlpha)
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = shown }
            .backdropBlur(backdrop, RectangleShape, Kit.colors.bg, tint, radius = VeilBlur, fallback = tint)
            .then(
                if (state.isMenuOpen) {
                    Modifier.pointerInput(Unit) { detectTapGestures { state.isMenuOpen = false } }
                } else {
                    Modifier
                }
            )
    )
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.DockBar(
    floating: KitFloating,
    state: KitWindowState,
    backdrop: Backdrop,
    isSolid: Boolean,
    isShown: Boolean,
    progress: () -> Float,
    span: Dp,
) {
    // The page that hides the dock has no tab: the marker stays where it was while the dock fades
    val last = remember { arrayOf(floating.tab ?: KitTab.Home) }
    floating.tab?.let { last[0] = it }
    val selected = last[0]

    val width = (span - DockTaken) / DockItem.entries.size
    val nav = kitInsets().nav
    val colors = Kit.colors
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val marker by animateFloatAsState(selected.ordinal.toFloat(), kitTween(KitTime.Marker), label = "marker")
    val glass = if (isSolid) {
        Modifier.background(colors.dockS, KitRadius.Dock)
    } else {
        Modifier.backdropBlur(
            backdrop = backdrop,
            shape = KitRadius.Dock,
            background = colors.bg,
            tint = colors.dock,
            radius = DockBlur,
            saturation = DockSaturation,
            fallback = colors.dockS,
        )
    }
    val name = stringResource(R.string.k3_frame_dock)
    Box(
        Modifier
            .align(Alignment.BottomStart)
            .padding(start = KitSize.Side, bottom = nav + DockBottom)
            .kitShadowLayer(ShadowLayerRoom) {
                val p = progress()
                alpha = p
                translationY = dockTranslationY(p, DockSlideOffset.toPx())
            }
            .kitDrops(Kit.shadow.soft, KitRadius.Dock)
            .then(glass)
            // A tap between two tabs must not reach the page
            .pointerInput(Unit) { detectTapGestures { } }
            .height(KitSize.Dock)
            .padding(DockPadding)
            .semantics { contentDescription = name }
    ) {
        Box(
            Modifier
                .graphicsLayer { translationX = marker * width.toPx() }
                .size(width, KitSize.DockItem)
                .background(colors.mark, RoundedCornerShape(25.dp))
        )
        Row(Modifier.selectableGroup()) {
            DockItem.entries.forEach { item ->
                Tab(
                    item = item,
                    isSelected = item.tab == selected,
                    enabled = isShown,
                    modifier = Modifier.size(width, KitSize.DockItem),
                ) {
                    if (state.isMenuOpen) {
                        state.isMenuOpen = false
                    } else {
                        if (item.tab == floating.tab) {
                            val scroll = state.scrolls.lastOrNull()
                            if (scroll != null) scope.launch { scroll.animateScrollToItem(0) }
                        } else {
                            view.kitHaptic(KitHaptic.Tick)
                        }
                        floating.onTab(item.tab)
                    }
                }
            }
        }
    }
}

@Composable
private fun Tab(item: DockItem, isSelected: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = Kit.colors
    val on by animateFloatAsState(if (isSelected) 1f else 0f, kitFade(), label = "tab")
    val ink = lerp(colors.on2, colors.on, on)
    Column(
        modifier.selectable(
            selected = isSelected,
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            enabled = enabled,
            role = Role.Tab,
            onClick = onClick,
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(KitSize.Icon)) {
            if (on < 1f) Icon(item.icon, ink, Modifier.graphicsLayer { alpha = 1f - on })
            if (on > 0f) Icon(item.filled, ink, Modifier.graphicsLayer { alpha = on })
        }
        Spacer(Modifier.height(1.dp))
        BasicText(
            text = stringResource(item.label),
            style = Kit.type.dock.copy(color = ink),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun Icon(@DrawableRes res: Int, color: Color, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(res),
        contentDescription = null,
        modifier = modifier.size(KitSize.Icon),
        colorFilter = ColorFilter.tint(color),
    )
}

@Composable
internal fun AddMenu(
    floating: KitFloating,
    state: KitWindowState,
    modifier: Modifier,
    alignment: Alignment.Horizontal,
) {
    val shown by animateFloatAsState(if (state.isMenuOpen) 1f else 0f, kitTween(300), label = "menu")
    if (!state.isMenuOpen && shown == 0f) return
    val colors = Kit.colors
    val pill = RoundedCornerShape(27.dp)
    val hasTemplates = floating.hasTemplates && floating.dock == KitDock.Tabs
    Column(
        modifier.kitShadowLayer {
            alpha = shown
            translationY = (1f - shown) * 20.dp.toPx()
        },
        horizontalAlignment = alignment,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MenuItem.entries.filter { it != MenuItem.Template || hasTemplates }.forEach { item ->
            Row(
                Modifier
                    .kitDrops(Kit.shadow.soft, pill)
                    .background(colors.dockS, pill)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        enabled = state.isMenuOpen,
                        role = Role.Button,
                    ) {
                        state.isMenuOpen = false
                        floating.onAddMenu(item.add)
                    }
                    .height(54.dp)
                    .padding(start = 18.dp, end = 22.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(item.icon, colors.on)
                BasicText(stringResource(item.label), style = Kit.type.button.copy(color = colors.on), maxLines = 1)
            }
        }
    }
}

/** [isRail]: smaller and flat at the foot of the rail, and its swipe goes to the right. */
@Composable
internal fun AddButton(
    floating: KitFloating,
    state: KitWindowState,
    isShown: Boolean,
    isRail: Boolean,
    pull: () -> Offset,
    onPull: (Offset) -> Unit,
    modifier: Modifier = Modifier,
    progress: () -> Float = { if (isShown) 1f else 0f },
) {
    val colors = Kit.colors
    val view = LocalView.current
    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (isPressed) .95f else 1f, kitTap(KitTime.PressAdd), label = "press")
    val turn by animateFloatAsState(if (state.isMenuOpen) 45f else 0f, kitTween(320), label = "plus")
    val current by rememberUpdatedState(floating)
    val label = floating.addLabel ?: stringResource(R.string.k3_frame_add_expense)
    val add = { state.pageAdd?.invoke() ?: current.onAdd() }
    Box(
        modifier
            .kitShadowLayer(if (isRail) 0.dp else ShadowLayerRoom) {
                val p = progress()
                alpha = p
                translationY = dockTranslationY(p, DockSlideOffset.toPx())
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin.Center
            }
            .size(if (isRail) KitSize.RailAdd else AddSize)
            .then(if (isRail) Modifier else Modifier.kitDrops(Kit.shadow.soft, CircleShape))
            .background(colors.pri, CircleShape)
            .semantics {
                contentDescription = label
                role = Role.Button
                onClick {
                    if (state.isMenuOpen) state.isMenuOpen = false else add()
                    true
                }
                onLongClick {
                    state.isMenuOpen = true
                    true
                }
            }
            .then(
                if (isShown) {
                    Modifier.pointerInput(Unit) {
                        addGestures(
                            state = state,
                            isRail = isRail,
                            onPressed = { isPressed = it },
                            onTap = { add() },
                            onPick = { current.onAddMenu(it) },
                            onPull = onPull,
                            haptic = view::kitHaptic,
                        )
                    }
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.kit_plus),
            contentDescription = null,
            modifier = Modifier
                .graphicsLayer {
                    rotationZ = turn
                    translationX = pull().x
                    translationY = pull().y
                }
                .size(KitSize.IconAdd),
            colorFilter = ColorFilter.tint(colors.onpri),
        )
    }
}

/** Tap: the form. Held still: the menu. Pulled: up is Expense, up-left Income, up-right Transfer. */
@Suppress("CyclomaticComplexMethod", "LoopWithTooManyJumpStatements", "ComplexCondition")
private suspend fun PointerInputScope.addGestures(
    state: KitWindowState,
    isRail: Boolean,
    onPressed: (Boolean) -> Unit,
    onTap: () -> Unit,
    onPick: (KitAdd) -> Unit,
    onPull: (Offset) -> Unit,
    haptic: (KitHaptic) -> Unit,
) {
    val slop = 10.dp.toPx()
    val far = 44.dp.toPx()
    val high = 26.dp.toPx()
    val plusReach = 8.4.dp.toPx()
    awaitEachGesture {
        val down = awaitFirstDown()
        down.consume()
        onPressed(true)
        val wasOpen = state.isMenuOpen
        var isPull = false
        var isUp = false
        var isLost = false
        val settled = withTimeoutOrNull(KitTime.Hold) {
            while (!isUp && !isPull && !isLost) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                if (change == null) {
                    isLost = true
                } else if (!change.pressed) {
                    change.consume()
                    isUp = true
                } else {
                    val way = change.position - down.position
                    if (way.getDistance() >= slop) {
                        // From the rail the swipe goes right and more flat than upright
                        val starts = if (isRail) way.x > abs(way.y) else way.y < 4.dp.toPx()
                        if (starts) isPull = true else isLost = true
                    }
                }
            }
        }
        if (settled == null && !wasOpen) {
            haptic(KitHaptic.Hold)
            state.isMenuOpen = true
        }
        if (isPull && !wasOpen) {
            var aim = KitAdd.Expense
            var isValid = false
            var isFirst = true
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                val way = change.position - down.position
                val up = -way.y
                val distance = hypot(way.x, way.y)
                val next: KitAdd
                val nextValid: Boolean
                if (isRail) {
                    val x = change.position.x - (RailSwipeFrom - KitSize.RailAddSide).toPx()
                    val slot = (x / RailSwipeSlot.toPx()).toInt().coerceIn(0, RailSwipeItems.lastIndex)
                    next = RailSwipeItems[slot].add
                    nextValid = x > 0 && abs(change.position.y - size.height / 2f) < RailSwipeHigh.toPx()
                } else {
                    next = when {
                        abs(way.x) <= .55f * up -> KitAdd.Expense
                        way.x < 0 -> KitAdd.Income
                        else -> KitAdd.Transfer
                    }
                    nextValid = up > high && distance > far
                }
                if (!isFirst && (nextValid != isValid || next != aim) && nextValid) haptic(KitHaptic.Tick)
                isFirst = false
                aim = next
                isValid = nextValid
                if (!change.pressed) {
                    change.consume()
                    break
                }
                change.consume()
                state.swipe = aim
                state.isSwipeValid = isValid
                onPull(if (distance > plusReach) way * (plusReach / distance) else way)
            }
            state.swipe = null
            onPull(Offset.Zero)
            if (isValid) onPick(aim)
        } else if (isUp) {
            if (wasOpen) state.isMenuOpen = false else onTap()
        } else if (!isLost) {
            // The menu opened under the finger: the rest of the gesture is nothing
            do {
                val event = awaitPointerEvent()
                event.changes.forEach { it.consume() }
            } while (event.changes.any { it.pressed })
            if (wasOpen) state.isMenuOpen = false
        }
        onPressed(false)
    }
}

@Composable
internal fun SwipePill(
    state: KitWindowState,
    items: ImmutableList<MenuItem>,
    modifier: Modifier,
    fromSide: Dp = 0.dp,
) {
    val shown by animateFloatAsState(if (state.swipe != null) 1f else 0f, kitTween(180), label = "swipe")
    // It goes away with the last target
    val last = remember { arrayOf(KitAdd.Expense) }
    state.swipe?.let { last[0] = it }
    if (state.swipe == null && shown == 0f) return
    val colors = Kit.colors
    val density = LocalDensity.current
    val aim = last[0]
    val isValid = state.isSwipeValid
    val wide = 74.dp + 81.dp * density.fontScale
    val round = RoundedCornerShape(25.dp)
    // Up from below on a phone, out of the rail on a wide window
    val rise = if (fromSide == 0.dp) 12.dp else 0.dp
    Row(
        modifier
            .kitShadowLayer {
                alpha = shown
                translationY = (1f - shown) * rise.toPx()
                translationX = (1f - shown) * fromSide.toPx()
                scaleX = .97f + .03f * shown
                scaleY = scaleX
            }
            .kitDrops(Kit.shadow.soft, KitRadius.Dock)
            .background(colors.dockS, KitRadius.Dock)
            .height(KitSize.Dock)
            .padding(DockPadding),
    ) {
        items.forEach { item ->
            val isAimed = item.add == aim
            val width by animateDpAsState(if (isAimed) wide else 56.dp, kitTween(300), label = "slot")
            val fill by animateFloatAsState(if (isAimed) 1f else 0f, kitTween(300), label = "fill")
            val ink = when {
                !isAimed -> colors.on2
                isValid -> colors.onpri
                else -> colors.on
            }
            val ground = if (isValid) colors.pri else colors.sf
            Row(
                Modifier
                    .width(width)
                    .height(KitSize.DockItem)
                    .background(ground.copy(alpha = ground.alpha * fill), round),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(item.icon, ink)
                if (isAimed) {
                    Spacer(Modifier.width(9.dp))
                    BasicText(
                        text = stringResource(item.label),
                        style = Kit.type.label.copy(color = ink, fontWeight = Kit.type.button.fontWeight),
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                    )
                }
            }
        }
    }
}
