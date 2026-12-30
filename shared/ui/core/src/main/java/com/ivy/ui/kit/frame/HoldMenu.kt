package com.ivy.ui.kit.frame

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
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
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitHaptic
import com.ivy.ui.kit.KitRadius
import com.ivy.ui.kit.KitSheetColors
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.KitTime
import com.ivy.ui.kit.MenuLayerRoom
import com.ivy.ui.kit.benda.LocalKitInsets
import com.ivy.ui.kit.kitDrops
import com.ivy.ui.kit.kitHaptic
import com.ivy.ui.kit.kitShadowLayer
import com.ivy.ui.motion.backdropBlur

/** [isApart] = below the line: Hapus. [isSpoken] = only an action of TalkBack, for a button of the row itself. */
@Immutable
class HoldAction(
    val label: String,
    @DrawableRes val icon: Int,
    val isApart: Boolean = false,
    val isSpoken: Boolean = false,
    val onClick: () -> Unit,
)

/** True in the copy of a row above its menu: there a button of the row is not drawn. */
val LocalIsHeldRow = compositionLocalOf { false }

private val CardSide = 8.dp
private val CardMin = 74.dp
private val RowReach = 12.dp
private val CardPadding = 12.dp
private val CardTop = 50.dp
private val CardBottom = 34.dp
private val MenuRight = 8.dp
private val MenuGap = 10.dp
private val VeilBlur = 16.dp

/** Where the held row and the finger are, in the window. */
@Stable
private class Held {
    var row: Rect by mutableStateOf(Rect.Zero)
    val items = mutableStateMapOf<Int, Rect>()
    var over: Int by mutableIntStateOf(-1)
}

/**
 * The actions of the menu around this row. A row that takes the focus of TalkBack itself (a clickable) adds them to
 * itself with [holdActions].
 */
private val LocalHoldActions = compositionLocalOf<List<CustomAccessibilityAction>> { emptyList() }

/** On the node of a row that TalkBack reads: the actions of its HoldMenu. */
@Suppress("ModifierComposable")
@Composable
internal fun Modifier.holdActions(): Modifier {
    val actions = LocalHoldActions.current
    return if (actions.isEmpty()) this else semantics { customActions = actions }
}

/**
 * A [row] that opens a menu when it is held. [title] = what is held, KitShot(held = title) opens it for a snapshot.
 * TxRow and KitRow have it inside: give them `actions`. No actions = only the row.
 */
@Composable
fun HoldMenu(title: String, actions: List<HoldAction>, modifier: Modifier = Modifier, row: @Composable () -> Unit) {
    val shown = actions.filterNot { it.isSpoken }
    if (actions.isEmpty()) {
        Box(modifier) { row() }
        return
    }
    val preview = LocalKitPreview.current
    val view = LocalView.current
    var isOpen by remember { mutableStateOf(preview.held == title) }
    val held = remember { Held() }
    val spoken = actions.map {
        CustomAccessibilityAction(it.label) {
            it.onClick()
            true
        }
    }
    Box(
        modifier
            .onGloballyPositioned { held.row = it.boundsInWindow() }
            .holdGesture(
                held = held,
                onHold = {
                    view.kitHaptic(KitHaptic.Hold)
                    isOpen = true
                },
                onPick = { index ->
                    isOpen = false
                    shown.getOrNull(index)?.onClick?.invoke()
                },
            )
            .semantics(mergeDescendants = true) { customActions = spoken }
            // The card above takes its place
            .graphicsLayer { alpha = if (isOpen) 0f else 1f }
    ) {
        CompositionLocalProvider(LocalHoldActions provides spoken, content = row)
    }
    if (isOpen) {
        KitLayer(KitLayerKind.Hold, onDismiss = { isOpen = false }) {
            HeldRow(held, shown, onDone = { isOpen = false }, row = row)
        }
    }
}

/** 380 ms without moving 8. The finger may then go on to an action and let go there. */
private fun Modifier.holdGesture(held: Held, onHold: () -> Unit, onPick: (Int) -> Unit): Modifier =
    pointerInput(held) {
        val still = 8.dp.toPx()
        val drag = 14.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var isOver = false
            val ended = withTimeoutOrNull(KitTime.Hold) {
                while (!isOver) {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
                    isOver = change == null || !change.pressed || change.isConsumed ||
                        (change.position - down.position).getDistance() > still
                }
            }
            if (ended != null) return@awaitEachGesture
            held.over = -1
            onHold()
            var isDragged = false
            var at = Offset.Zero
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id }
                if (change != null) {
                    at = held.row.topLeft + change.position
                    if ((change.position - down.position).getDistance() > drag) isDragged = true
                    if (isDragged) held.over = held.items.entries.firstOrNull { at in it.value }?.key ?: -1
                }
                // Neither the row nor the list does anything with the rest of it
                event.changes.forEach { it.consume() }
            } while (event.changes.any { it.pressed })
            val over = held.over
            held.over = -1
            if (isDragged && over >= 0) onPick(over)
        }
    }

@Composable
private fun HeldRow(held: Held, actions: List<HoldAction>, onDone: () -> Unit, row: @Composable () -> Unit) {
    val motion = LocalKitLayer.current
    val colors = Kit.colors
    val backdrop = LocalKitBackdrop.current
    val isStill = LocalKitInsets.current != null
    val density = LocalDensity.current
    val veil = if (backdrop == null || isStill) {
        Modifier.background(colors.holdSolid)
    } else {
        Modifier.backdropBlur(
            backdrop = backdrop,
            shape = RectangleShape,
            background = colors.bg,
            tint = colors.holdTint,
            radius = VeilBlur,
            fallback = colors.holdSolid,
        )
    }
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = motion.progress.value }
            .then(veil)
            .pointerInput(Unit) { detectTapGestures { onDone() } }
    )
    // Above the card when there is no room below it: the menu grows from the corner that is next to the card
    val isAbove = remember { mutableStateOf(false) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val menuWidth = (150 + 64 * density.fontScale).dp
    // On a wide window the card stays in the pane of its row
    val isWide = LocalKitPane.current != null
    KitSheetColors {
        Layout(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { origin = it.positionInWindow() },
            contents = listOf(
                {
                    Box(
                        Modifier
                            .kitShadowLayer(MenuLayerRoom) {
                                val there = motion.progress.value
                                alpha = there
                                val scale = if (motion.isLeaving) 1f else .975f + .025f * there
                                scaleX = scale
                                scaleY = scale
                            }
                            .kitDrops(Kit.shadow.menu, KitRadius.Paper)
                            .background(Kit.colors.dockS, KitRadius.Paper)
                            .heightIn(min = CardMin)
                            .padding(horizontal = CardPadding, vertical = 6.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        CompositionLocalProvider(LocalIsHeldRow provides true, content = row)
                        // The row on the card does nothing
                        Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { } })
                    }
                },
                {
                    Menu(
                        held = held,
                        actions = actions,
                        onDone = onDone,
                        modifier = Modifier.kitShadowLayer(MenuLayerRoom) {
                            val there = motion.progress.value
                            alpha = there
                            val scale = if (motion.isLeaving) 1f else .8f + .2f * there
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = TransformOrigin(1f, if (isAbove.value) 1f else 0f)
                        }
                    )
                },
            ),
        ) { (cards, menus), constraints ->
            val width = constraints.maxWidth
            val height = constraints.maxHeight
            val reach = RowReach.roundToPx()
            val left = if (isWide) (held.row.left - origin.x).toInt() - reach else CardSide.roundToPx()
            val wide = if (isWide) held.row.width.toInt() + 2 * reach else width - 2 * CardSide.roundToPx()
            val card = cards.first().measure(Constraints.fixedWidth(wide.coerceAtLeast(0)))
            val menu = menus.first().measure(
                Constraints(
                    minWidth = menuWidth.roundToPx().coerceAtMost(width),
                    maxWidth = menuWidth.roundToPx().coerceAtMost(width),
                )
            )
            layout(width, height) {
                // Read while placing: the row below is placed by then
                val middle = held.row.center.y - origin.y
                val top = CardTop.roundToPx()
                val low = (height - CardBottom.roundToPx() - card.height).coerceAtLeast(top)
                val y = (middle - card.height / 2f).toInt().coerceIn(top, low)
                card.place(left, y)
                val below = y + card.height + MenuGap.roundToPx()
                val above = below + menu.height > height - CardBottom.roundToPx()
                if (isAbove.value != above) isAbove.value = above
                menu.place(
                    x = left + wide - (MenuRight - CardSide).roundToPx() - menu.width,
                    y = if (above) y - MenuGap.roundToPx() - menu.height else below,
                )
            }
        }
    }
}

@Composable
private fun Menu(
    held: Held,
    actions: List<HoldAction>,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Kit.colors
    Column(
        modifier
            .kitDrops(Kit.shadow.menu, KitRadius.Menu)
            .background(colors.dockS, KitRadius.Menu)
            .pointerInput(Unit) { detectTapGestures { } }
            .padding(6.dp)
    ) {
        actions.forEachIndexed { index, action ->
            if (action.isApart) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .height(1.dp)
                        .background(colors.ln)
                )
            }
            val interaction = remember { MutableInteractionSource() }
            val isPressed by interaction.collectIsPressedAsState()
            val isOn = isPressed || held.over == index
            Row(
                Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { held.items[index] = it.boundsInWindow() }
                    .background(
                        if (isOn) colors.press() else colors.press().copy(alpha = 0f),
                        KitRadius.Row
                    )
                    .clickable(interaction, indication = null, role = Role.Button) {
                        onDone()
                        action.onClick()
                    }
                    .heightIn(min = 50.dp)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(
                    text = action.label,
                    modifier = Modifier.weight(1f),
                    style = Kit.type.menu.copy(color = colors.on),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Image(
                    painter = painterResource(action.icon),
                    contentDescription = null,
                    modifier = Modifier.size(KitSize.IconMenu),
                    colorFilter = ColorFilter.tint(colors.on),
                )
            }
        }
    }
}

/** Edit, Copy, Jadiin template, Hapus: the menu of every TxRow. A page takes the finished one, `rememberTxMenu()` of legacy.ui.kit; this one is for snapshots. */
@Composable
fun txActions(onEdit: () -> Unit, onCopy: () -> Unit, onTemplate: () -> Unit, onDelete: () -> Unit): List<HoldAction> =
    listOf(
        HoldAction(stringResource(R.string.k3_common_edit), R.drawable.kit_edit, onClick = onEdit),
        HoldAction(stringResource(R.string.k3_common_copy), R.drawable.kit_copy, onClick = onCopy),
        HoldAction(stringResource(R.string.k3_common_make_template), R.drawable.kit_template, onClick = onTemplate),
        HoldAction(stringResource(R.string.k3_common_delete), R.drawable.kit_trash, isApart = true, onClick = onDelete),
    )
