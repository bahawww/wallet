package com.ivy.ui.kit.frame

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.currentCompositionLocalContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitHaptic
import com.ivy.ui.kit.KitRadius
import com.ivy.ui.kit.KitSheetColors
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.KitTime
import com.ivy.ui.kit.benda.LocalKitInsets
import com.ivy.ui.kit.component.KitButton
import com.ivy.ui.kit.component.KitTile
import com.ivy.ui.kit.kitDrops
import com.ivy.ui.kit.kitHaptic
import com.ivy.ui.kit.kitTween
import com.ivy.ui.kit.linearSp
import com.ivy.ui.kit.model.OptionUi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Moves an item while a finger holds it for 300 ms (cards, envelopes, tickets) or pulls its handle (sheets). */
@Stable
interface KitReorder {
    /** Index of the item under the finger, -1 = none. */
    val moving: Int

    /** On every item, of a list or of a grid: it measures its own place, the nearest center is the target. [name] is read as "GoPay, urutan 2 dari 4". */
    fun Modifier.reorderItem(index: Int, count: Int, name: String): Modifier

    /** On the handle: the pull starts at once, a tap opens Naikin / Turunin. */
    fun Modifier.reorderHandle(index: Int): Modifier
}

/** How near the top or the bottom of the window the finger scrolls the list, and how much for each frame. */
private val ScrollFromTop = 130.dp
private val ScrollFromBottom = 110.dp
private val ScrollStep = 12.dp
private val SortRowHeight = 66.dp
private const val Lifted = 1.02f

/** The order of one list while it changes. Indexes are places, so [slots] stay where they are when items swap. */
@Stable
private class ReorderState(
    private val scope: CoroutineScope,
    private val haptic: (KitHaptic) -> Unit,
    private val onMove: () -> (Int, Int) -> Unit,
    private val onDrop: () -> () -> Unit,
) : KitReorder {
    override var moving by mutableIntStateOf(-1)
    var count by mutableIntStateOf(0)
    val slots = mutableStateMapOf<Int, Rect>()
    val handles = mutableStateMapOf<Int, Rect>()

    /** The item whose Naikin / Turunin is open, -1 = none. */
    var menuFor by mutableIntStateOf(-1)

    /** Where the center of the moving item is wanted. */
    var wanted by mutableStateOf(Offset.Zero)

    /** The item that was let go and still slides into its place, and how far it has to go. */
    var dropped by mutableIntStateOf(-1)
    var rest by mutableStateOf(Offset.Zero)
    var finger = Offset.Zero
        private set
    private var grab = Offset.Zero
    private var start = -1

    fun begin(index: Int, at: Offset) {
        val slot = slots[index] ?: return
        menuFor = -1
        dropped = -1
        start = index
        finger = at
        grab = at - slot.center
        wanted = slot.center
        moving = index
        haptic(KitHaptic.Hold)
    }

    fun drag(at: Offset) {
        if (moving < 0) return
        finger = at
        wanted = at - grab
        nearest()
    }

    /** Also after the list scrolled under a finger that rests. */
    fun nearest() {
        val from = moving
        if (from < 0) return
        val to = slots.entries
            .filter { it.key in 0 until count }
            .minByOrNull { (it.value.center - wanted).getDistanceSquared() }
            ?.key ?: return
        if (to != from) {
            moving = to
            onMove()(from, to)
            haptic(KitHaptic.Pass)
        }
    }

    fun drop() {
        val item = moving
        if (item < 0) return
        val slot = slots[item]
        rest = if (slot != null) wanted - slot.center else Offset.Zero
        dropped = item
        moving = -1
        scope.launch {
            animate(Offset.VectorConverter, rest, Offset.Zero, animationSpec = kitTween(KitTime.Drag)) { value, _ ->
                rest = value
            }
            dropped = -1
        }
        if (item != start) onDrop()()
    }

    /** The gesture was taken away: back to where it came from. */
    fun cancel() {
        val item = moving
        if (item < 0) return
        moving = -1
        if (item != start) onMove()(item, start)
    }

    fun step(index: Int, by: Int): Boolean {
        val to = index + by
        if (to !in 0 until count) return false
        onMove()(index, to)
        onDrop()()
        haptic(KitHaptic.Pass)
        if (menuFor == index) menuFor = to
        return true
    }

    @Suppress("ComplexCondition")
    override fun Modifier.reorderItem(index: Int, count: Int, name: String): Modifier = composed {
        this@ReorderState.count = count
        val current by rememberUpdatedState(index)
        val preview = LocalKitPreview.current
        val colors = Kit.colors
        val lift = Kit.shadow.lift
        val moved = stringResource(R.string.k3_frame_moved, name, index + 1, count)
        val up = stringResource(R.string.k3_frame_move_up)
        val down = stringResource(R.string.k3_frame_move_down)
        val isMoving = moving == index
        val scale by animateFloatAsState(if (isMoving) Lifted else 1f, kitTween(KitTime.Drag), label = "lift")

        // Where this item was laid out last: when the order changes it slides from there
        val last = remember { mutableStateOf(Offset.Unspecified) }
        var shift by remember { mutableStateOf(Offset.Zero) }
        var slides by remember { mutableIntStateOf(0) }
        LaunchedEffect(slides) {
            if (slides > 0) {
                val spec = kitTween<Offset>(KitTime.Drag)
                animate(Offset.VectorConverter, shift, Offset.Zero, animationSpec = spec) { value, _ -> shift = value }
            }
        }
        if (preview.held == name) LaunchedEffect(Unit) { menuFor = current }
        DisposableEffect(Unit) {
            onDispose {
                slots.remove(current)
                handles.remove(current)
            }
        }

        this@composed
            .zIndex(if (isMoving || dropped == index) 1f else 0f)
            .onPlaced { coordinates ->
                val at = coordinates.parentLayoutCoordinates?.localPositionOf(coordinates, Offset.Zero)
                val before = last.value
                if (at != null) {
                    // A scroll moves the parent with it and is no change of place
                    if (before != Offset.Unspecified && before != at && moving >= 0 && !isMoving) {
                        shift += before - at
                        slides++
                    }
                    last.value = at
                }
            }
            .onGloballyPositioned { slots[current] = it.boundsInWindow() }
            .graphicsLayer {
                val away = when {
                    moving == current -> slots[current]?.let { wanted - it.center } ?: Offset.Zero
                    dropped == current -> rest
                    else -> shift
                }
                translationX = away.x
                translationY = away.y
                scaleX = scale
                scaleY = scale
            }
            .then(
                if (isMoving) {
                    Modifier.kitDrops(lift, KitRadius.Row).background(colors.dockS, KitRadius.Row)
                } else {
                    Modifier
                }
            )
            .holdToMove(this@ReorderState) { current }
            .semantics(mergeDescendants = true) {
                contentDescription = moved
                customActions = listOfNotNull(
                    CustomAccessibilityAction(up) { step(current, -1) }.takeIf { index > 0 },
                    CustomAccessibilityAction(down) { step(current, 1) }.takeIf { index < count - 1 },
                )
            }
    }

    @Suppress("LoopWithTooManyJumpStatements")
    override fun Modifier.reorderHandle(index: Int): Modifier = composed {
        val current by rememberUpdatedState(index)
        val own = remember { arrayOfNulls<LayoutCoordinates>(1) }
        this@composed
            .onGloballyPositioned {
                own[0] = it
                handles[current] = it.boundsInWindow()
            }
            .pointerInput(this@ReorderState) {
                val slop = 4.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown()
                    // The list around it must not take the finger
                    down.consume()
                    val from = own[0]?.localToWindow(down.position) ?: return@awaitEachGesture
                    var isPulled = false
                    var isLost = false
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                        if (change == null || change.isConsumed) {
                            isLost = true
                            break
                        }
                        val at = own[0]?.localToWindow(change.position) ?: break
                        if (!isPulled && change.pressed && (at - from).getDistance() > slop) {
                            isPulled = true
                            begin(current, from)
                        }
                        change.consume()
                        if (!change.pressed) break
                        if (isPulled) drag(at)
                    }
                    when {
                        isPulled && isLost -> cancel()
                        isPulled -> drop()
                        !isLost -> menuFor = if (menuFor == current) -1 else current
                    }
                }
            }
    }
}

/** 300 ms without moving 8, then the item follows the finger. */
@Suppress("LoopWithTooManyJumpStatements")
private fun Modifier.holdToMove(state: ReorderState, index: () -> Int): Modifier =
    composed {
        val own = remember { arrayOfNulls<LayoutCoordinates>(1) }
        onGloballyPositioned { own[0] = it }
            .pointerInput(state) {
                val still = 8.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown()
                    var isOver = false
                    val ended = withTimeoutOrNull(KitTime.HoldReorder) {
                        while (!isOver) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                            isOver = change == null || !change.pressed || change.isConsumed ||
                                (change.position - down.position).getDistance() > still
                        }
                    }
                    if (ended != null) return@awaitEachGesture
                    val from = own[0]?.localToWindow(down.position) ?: return@awaitEachGesture
                    state.begin(index(), from)
                    var isDragged = false
                    var isLost = false
                    while (true) {
                        // Before the item below the finger takes it as a tap
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null) {
                            isLost = true
                            break
                        }
                        if ((change.position - down.position).getDistance() > still) isDragged = true
                        change.consume()
                        if (!change.pressed) break
                        own[0]?.localToWindow(change.position)?.let { state.drag(it) }
                    }
                    if (isLost) {
                        state.cancel()
                    } else {
                        state.drop()
                        // Held and let go in place: the two choices
                        if (!isDragged) state.menuFor = index()
                    }
                }
            }
    }

/** Scrolls the list while the finger of a moving item is near the top or the bottom of the window. */
@Composable
private fun AutoScroll(state: ReorderState, scroll: LazyListState) {
    val density = LocalDensity.current
    val height = LocalWindowInfo.current.containerSize.height
    val isMoving = state.moving >= 0
    LaunchedEffect(isMoving, scroll) {
        if (!isMoving) return@LaunchedEffect
        with(density) {
            val top = ScrollFromTop.toPx()
            val bottom = height - ScrollFromBottom.toPx()
            val step = ScrollStep.toPx()
            while (true) {
                withFrameNanos { }
                val y = state.finger.y
                val by = when {
                    y < top -> -step * ((top - y) / top).coerceAtMost(1f)
                    y > bottom -> step * ((y - bottom) / ScrollFromBottom.toPx()).coerceAtMost(1f)
                    else -> 0f
                }
                if (by != 0f && scroll.scrollBy(by) != 0f) state.nearest()
            }
        }
    }
}

/** The list would follow the first item that it shows when that one moves. */
private fun LazyListState.stay(): Unit = requestScrollToItem(firstVisibleItemIndex, firstVisibleItemScrollOffset)

@Composable
private fun rememberReorderState(
    scroll: LazyListState?,
    onMove: (from: Int, to: Int) -> Unit,
    onDrop: () -> Unit,
): ReorderState {
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val move by rememberUpdatedState(onMove)
    val drop by rememberUpdatedState(onDrop)
    val moveIn = { from: Int, to: Int ->
        scroll?.stay()
        move(from, to)
    }
    val state = remember {
        ReorderState(
            scope = scope,
            haptic = view::kitHaptic,
            onMove = { moveIn },
            onDrop = { drop },
        )
    }
    if (scroll != null) AutoScroll(state, scroll)
    return state
}

/** [onMove] is called for each place that the item passes, [onDrop] once at the end. A canceled gesture moves it back. */
@Composable
fun rememberKitReorder(
    scroll: LazyListState?,
    onMove: (from: Int, to: Int) -> Unit,
    onDrop: () -> Unit = {}
): KitReorder {
    val state = rememberReorderState(scroll, onMove, onDrop)
    val window = LocalKitWindowState.current
    val locals = currentCompositionLocalContext
    val isOpen = state.menuFor >= 0
    if (window != null) {
        DisposableEffect(window, state, isOpen, locals) {
            val menu = if (isOpen) KitTopMenu(locals) { ReorderMenu(state) } else null
            if (menu != null) window.topMenu = menu
            onDispose { if (menu != null && window.topMenu === menu) window.topMenu = null }
        }
    }
    return state
}

/** Naikin / Turunin beside the handle of the item. A tap anywhere else closes it. */
@Composable
private fun ReorderMenu(state: ReorderState) {
    val index = state.menuFor
    if (index < 0) return
    // Back closes the two choices before the sheet or the page: this one is registered last
    if (LocalKitInsets.current == null) {
        BackHandler { state.menuFor = -1 }
    }
    val density = LocalDensity.current
    val colors = Kit.colors
    var origin by remember { mutableStateOf(Offset.Zero) }
    val width = (116 + 40 * density.fontScale).dp
    val shape = RoundedCornerShape(22.dp)
    Layout(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { origin = it.positionInWindow() }
            .pointerInput(state) { detectTapGestures { state.menuFor = -1 } },
        content = {
            Column(
                Modifier
                    .kitDrops(Kit.shadow.menu, shape)
                    .background(colors.dockS, shape)
                    .pointerInput(Unit) { detectTapGestures { } }
                    .padding(6.dp)
            ) {
                MenuRow(stringResource(R.string.k3_frame_move_up), isUp = true, enabled = index > 0) {
                    state.step(index, -1)
                }
                MenuRow(stringResource(R.string.k3_frame_move_down), isUp = false, enabled = index < state.count - 1) {
                    state.step(index, 1)
                }
            }
        }
    ) { measurables, constraints ->
        val wide = width.roundToPx().coerceAtMost(constraints.maxWidth)
        val menu = measurables.first().measure(Constraints(minWidth = wide, maxWidth = wide))
        layout(constraints.maxWidth, constraints.maxHeight) {
            // Read while placing: the rows are placed by then
            val row = state.slots[index]?.translate(-origin.x, -origin.y) ?: return@layout
            val handle = state.handles[index]?.translate(-origin.x, -origin.y)
            val right = (handle?.left ?: (row.right - KitSize.Touch.toPx())) + 2.dp.toPx()
            val x = (right - menu.width).toInt().coerceAtLeast(0)
            val y = (row.center.y - menu.height / 2f).toInt()
                .coerceIn(0, (constraints.maxHeight - menu.height).coerceAtLeast(0))
            menu.place(x, y)
        }
    }
}

@Composable
private fun MenuRow(text: String, isUp: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val colors = Kit.colors
    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    val ink = if (enabled) colors.on else colors.on3
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (isPressed) colors.press() else colors.press().copy(alpha = 0f), KitRadius.Item)
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            text = text,
            modifier = Modifier.weight(1f),
            // One size smaller than the menu of a held row, as in the design
            style = Kit.type.menu.copy(color = ink, fontSize = LocalDensity.current.linearSp(16f)),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Image(
            painter = painterResource(R.drawable.kit_turun),
            contentDescription = null,
            modifier = Modifier
                .size(KitSize.IconMid)
                .graphicsLayer { rotationZ = if (isUp) 180f else 0f },
            colorFilter = ColorFilter.tint(ink),
        )
    }
}

/** Wider than the row by [end] on the right. */
private fun Modifier.reachingEnd(end: Dp): Modifier = layout { measurable, constraints ->
    val width = constraints.maxWidth + end.roundToPx()
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(constraints.maxWidth, placeable.height) { placeable.place(0, 0) }
}

/** [title] null = the only group. */
class SortGroup(val title: String?, val rows: List<OptionUi>)

/** "Urutkan": tile, name, handle. Each move is saved at once. [done] null = no button (Akun). */
@Composable
fun SortSheet(
    title: String,
    groups: List<SortGroup>,
    onMove: (group: Int, from: Int, to: Int) -> Unit,
    onDismiss: () -> Unit,
    done: String? = null,
    action: @Composable () -> Unit = {},
) {
    KitLayer(KitLayerKind.Sheet, onDismiss) {
        val scroll = rememberLazyListState()
        val scope = rememberCoroutineScope()
        val view = LocalView.current
        val move by rememberUpdatedState(onMove)
        val preview = LocalKitPreview.current
        val size = groups.size
        // One order for each group. They are made here so that the menu can stand above the whole sheet
        val orders = remember(size) {
            List(size) { group ->
                val moveIn = { from: Int, to: Int ->
                    scroll.stay()
                    move(group, from, to)
                }
                ReorderState(scope, view::kitHaptic, { moveIn }, { {} }).also { order ->
                    order.count = groups[group].rows.size
                    order.menuFor = groups[group].rows.indexOfFirst { it.title == preview.held }
                }
            }
        }
        orders.forEach { AutoScroll(it, scroll) }
        Box(Modifier.fillMaxSize()) {
            KitSheetColors {
                SortContent(title, groups, orders, scroll, onDismiss, done, action)
            }
            orders.forEach { ReorderMenu(it) }
        }
    }
}

@Composable
private fun SortContent(
    title: String,
    groups: List<SortGroup>,
    orders: List<ReorderState>,
    scroll: LazyListState,
    onDismiss: () -> Unit,
    done: String?,
    action: @Composable () -> Unit,
) {
    Sheet(
        title = title,
        onDismiss = onDismiss,
        height = KitSheetHeight.Content,
        scrolls = false,
        onBack = null,
        afterBack = 0.dp,
        action = { action() },
        button = done?.let { { KitButton(it, onDismiss) } },
    ) {
        LazyColumn(state = scroll, modifier = Modifier.fillMaxWidth()) {
            groups.forEachIndexed { group, sortGroup ->
                val order = orders[group]
                if (sortGroup.title != null) {
                    item(key = "title-$group") {
                        BasicText(
                            text = sortGroup.title,
                            modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
                            style = Kit.type.label.copy(color = Kit.colors.on2),
                        )
                    }
                }
                itemsIndexed(sortGroup.rows, key = { _, row -> "$group-${row.key}" }) { index, row ->
                    key(row.key) { SortRow(order, index, sortGroup.rows.size, row) }
                }
            }
        }
    }
}

@Composable
private fun SortRow(order: ReorderState, index: Int, count: Int, row: OptionUi) {
    val colors = Kit.colors
    val fill = if (order.menuFor == index) colors.sf else colors.sf.copy(alpha = 0f)
    with(order) {
        Row(
            Modifier
                .fillMaxWidth()
                // The handle reaches 12 past the content, as the icons of the title do
                .reachingEnd(IconReach)
                .reorderItem(index, count, row.title)
                .drawBehind {
                    // 10 wider than the row on both sides, but not past the handle
                    val wider = 10.dp.toPx()
                    drawRoundRect(
                        color = fill,
                        topLeft = Offset(-wider, 0f),
                        size = Size(size.width + wider, size.height),
                        cornerRadius = CornerRadius(18.dp.toPx()),
                    )
                }
                .heightIn(min = SortRowHeight),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            row.tile?.let {
                KitTile(it)
                Spacer(Modifier.width(KitSize.RowGap))
            }
            BasicText(
                text = row.title,
                modifier = Modifier.weight(1f),
                style = Kit.type.row.copy(color = colors.on),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Box(
                Modifier
                    .reorderHandle(index)
                    .size(KitSize.Touch),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.kit_drag),
                    contentDescription = null,
                    modifier = Modifier.size(KitSize.Icon),
                    colorFilter = ColorFilter.tint(colors.on4),
                )
            }
        }
    }
}
