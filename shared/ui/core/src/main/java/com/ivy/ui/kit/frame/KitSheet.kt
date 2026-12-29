package com.ivy.ui.kit.frame

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.imePadding
import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitRadius
import com.ivy.ui.kit.KitSheetColors
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.component.kitPressScale
import com.ivy.ui.kit.kitTween
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/** Content = as high as what is in it. Tall = window - 60, for a sheet with a search field. */
enum class KitSheetHeight { Content, Tall }

private val TopGap = 60.dp
private val LowTopGap = 44.dp
private val TitleHeight = 44.dp

/** How far the icon buttons of the title row reach past the edge of the content. */
internal val IconReach = 12.dp

/** The arrow back is 30 from the edge and the title starts at 54, right after the 48 that can be tapped. */
private val BackReach = 14.dp
private const val SettleMillis = 320

/**
 * [onBack] = an inner part (Jumlah in Filter, Tanggal in the periods): the back icon stands before the title, [afterBack] = extra room between them. [action] = right
 * of the title: SheetLink or BarIcon. [button] stays below the scrolling [content]. A sheet that needs its own list
 * (LazyColumn, grid) sets [scrolls] to false. Everything that closes it calls [onDismiss] once.
 */
@Composable
fun KitSheet(
    title: String,
    onDismiss: () -> Unit,
    height: KitSheetHeight = KitSheetHeight.Content,
    scrolls: Boolean = true,
    onBack: (() -> Unit)? = null,
    afterBack: Dp = 0.dp,
    action: @Composable RowScope.() -> Unit = {},
    button: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    KitLayer(KitLayerKind.Sheet, onDismiss) {
        val screen = kitScreenSize()
        val table = kitTable(LocalKitFold.current)
        val sheet = @Composable {
            if (!kitUsesRail()) {
                KitSheetColors {
                    Sheet(title, onDismiss, height, scrolls, onBack, afterBack, action, button, content)
                }
            } else {
                SheetCard(title, onDismiss, height, scrolls, onBack, afterBack, action, button, content)
            }
        }
        if (table == null) {
            sheet()
        } else {
            Box(Modifier.fillMaxSize().padding(top = table.end), contentAlignment = Alignment.BottomCenter) {
                sheet()
            }
        }
    }
}

/** The pull that closes a sheet: from the handle and the title, and from the content once it is at its top. */
@Stable
private class SheetPull(
    private val motion: KitLayerMotion,
    private val scope: CoroutineScope,
    private val density: Density,
    private val onDismiss: () -> Unit,
) : NestedScrollConnection {
    var offset by mutableFloatStateOf(0f)
        private set
    var height = 0
    private var settle: Job? = null

    fun pull(delta: Float) {
        settle?.cancel()
        offset = (offset + delta).coerceAtLeast(0f)
        motion.pull.floatValue = if (height > 0) (offset / height).coerceAtMost(1f) else 0f
    }

    fun release(velocity: Float) {
        if (offset == 0f) return
        val isFar = offset > height / 3f
        val isFlung = with(density) { velocity > 350.dp.toPx() && offset > 16.dp.toPx() }
        settle?.cancel()
        settle = scope.launch {
            if (isFar || isFlung) {
                onDismiss()
                // Still here after that: somebody wants to ask first, so it comes back
                withFrameNanos { }
                withFrameNanos { }
                if (motion.isLeaving) return@launch
            }
            animate(offset, 0f, animationSpec = kitTween(SettleMillis)) { value, _ ->
                offset = value
                motion.pull.floatValue = if (height > 0) value / height else 0f
            }
        }
    }

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput || offset == 0f || available.y >= 0f) return Offset.Zero
        val used = max(available.y, -offset)
        pull(used)
        return Offset(0f, used)
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput || available.y <= 0f) return Offset.Zero
        pull(available.y)
        return Offset(0f, available.y)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (offset == 0f) return Velocity.Zero
        release(available.y)
        return available
    }
}

/** The sheet itself, in a [KitLayer] of kind Sheet. */
@Composable
internal fun Sheet(
    title: String,
    onDismiss: () -> Unit,
    height: KitSheetHeight,
    scrolls: Boolean,
    onBack: (() -> Unit)?,
    afterBack: Dp,
    action: @Composable RowScope.() -> Unit,
    button: (@Composable () -> Unit)?,
    content: @Composable ColumnScope.() -> Unit,
) {
    val motion = LocalKitLayer.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val dismiss by rememberUpdatedState(onDismiss)
    val pull = remember(motion, density) { SheetPull(motion, scope, density) { dismiss() } }
    val colors = Kit.colors
    val insets = kitInsets()
    val keyboard = with(density) { WindowInsets.ime.getBottom(this).toDp() }
    val topGap = if (Kit.window.rendah) LowTopGap else TopGap
    val isTall = height == KitSheetHeight.Tall
    val close = stringResource(R.string.k3_common_cancel)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Column(
            Modifier
                .fillMaxWidth()
                .layout { measurable, constraints ->
                    val top = (constraints.maxHeight - topGap.roundToPx()).coerceAtLeast(0)
                    val placeable = measurable.measure(
                        constraints.copy(minHeight = if (isTall) top else 0, maxHeight = top)
                    )
                    pull.height = placeable.height
                    layout(placeable.width, constraints.constrainHeight(placeable.height)) { placeable.place(0, 0) }
                }
                .graphicsLayer {
                    val away = 1f - motion.progress.value
                    translationY = (pull.offset + away * (size.height - pull.offset)).roundToInt().toFloat()
                }
                .background(colors.dockS, KitRadius.Sheet)
                // A tap on the sheet is not a tap on the scrim
                .pointerInput(Unit) { detectTapGestures { } }
                .semantics { paneTitle = title }
                .nestedScroll(pull)
                .padding(start = KitSize.Side, end = KitSize.Side, bottom = maxOf(insets.nav, keyboard) + 16.dp)
        ) {
            Column(Modifier.pullsSheet(pull)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                        ) { dismiss() }
                        .semantics { contentDescription = close }
                        .padding(top = 10.dp, bottom = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(36.dp, 4.dp).background(colors.on3, RoundedCornerShape(2.dp)))
                }
                SheetTitle(title, onBack, afterBack, action)
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = isTall)
                    .then(if (scrolls) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                    .padding(top = 8.dp),
                content = content,
            )
            if (button != null) {
                Spacer(Modifier.height(18.dp))
                button()
            }
        }
    }
}

/** The sheet of a wide window: a card in the middle, without handle and pull, closed by its cross. */
@Composable
private fun SheetCard(
    title: String,
    onDismiss: () -> Unit,
    height: KitSheetHeight,
    scrolls: Boolean,
    onBack: (() -> Unit)?,
    afterBack: Dp,
    action: @Composable RowScope.() -> Unit,
    button: (@Composable () -> Unit)?,
    content: @Composable ColumnScope.() -> Unit,
) {
    val motion = LocalKitLayer.current
    val screen = kitScreenSize()
    val top = screen.height - CardMargin
    val close = stringResource(R.string.k3_common_close)
    val isTall = height == KitSheetHeight.Tall
    Box(Modifier.fillMaxSize().imePadding(), contentAlignment = Alignment.Center) {
        KitPaneWindow(KitSide.Dialog, isTwoColumn = false, width = CardWidth, height = screen.height) {
            KitSheetColors {
                val colors = Kit.colors
                Column(
                    Modifier
                        .width(CardWidth)
                        .heightIn(min = if (isTall) top else 0.dp, max = top)
                        .graphicsLayer {
                            val there = motion.progress.value
                            val scale = if (motion.isLeaving) .97f + .03f * there else .94f + .06f * there
                            scaleX = scale
                            scaleY = scale
                            alpha = there
                        }
                        .background(colors.dockS, CardShape)
                        .then(if (colors.isDark) Modifier.border(1.dp, DialogEdge, CardShape) else Modifier)
                        // A tap on the card is not a tap on the scrim
                        .pointerInput(Unit) { detectTapGestures { } }
                        .semantics { paneTitle = title }
                        .padding(start = KitSize.Side, top = CardTop, end = KitSize.Side, bottom = KitSize.Side)
                ) {
                    SheetTitle(title, onBack, afterBack) {
                        action()
                        BarIcon(R.drawable.kit_x, close, onDismiss)
                    }
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = isTall)
                            .then(if (scrolls) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                            .padding(top = 8.dp),
                        content = content,
                    )
                    if (button != null) {
                        Spacer(Modifier.height(18.dp))
                        button()
                    }
                }
            }
        }
    }
}

private val CardWidth = 440.dp
private val CardMargin = 96.dp
private val CardTop = 16.dp
private val CardShape = RoundedCornerShape(30.dp)

@Composable
private fun SheetTitle(
    title: String,
    onBack: (() -> Unit)?,
    afterBack: Dp,
    action: @Composable RowScope.() -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .reaching(start = if (onBack != null) BackReach else 0.dp, end = IconReach)
            .heightIn(min = TitleHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            BarIcon(R.drawable.kit_left, stringResource(R.string.k3_common_back), onBack)
            Spacer(Modifier.width(afterBack))
        }
        BasicText(
            text = title,
            modifier = Modifier.weight(1f),
            style = Kit.type.sheet.copy(color = Kit.colors.on),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        action()
    }
}

/** Wider than the parent by [start] on the left and [end] on the right. A BarIcon makes the row as high as it is. */
private fun Modifier.reaching(start: Dp, end: Dp): Modifier = layout { measurable, constraints ->
    val width = constraints.maxWidth + start.roundToPx() + end.roundToPx()
    val placeable = measurable.measure(Constraints(minWidth = width, maxWidth = width))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-start.roundToPx(), 0) }
}

@Suppress("LoopWithTooManyJumpStatements")
private fun Modifier.pullsSheet(pull: SheetPull): Modifier = pointerInput(pull) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val velocity = VelocityTracker()
        var way = Offset.Zero
        var isPulled = false
        while (true) {
            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
            // The sheet moves under the finger, so only the steps count
            way += change.positionChange()
            velocity.addPosition(change.uptimeMillis, way)
            if (!isPulled) {
                if (way.y < -6.dp.toPx() || abs(way.x) > 10.dp.toPx()) break
                isPulled = way.y > 7.dp.toPx()
                if (isPulled) pull.pull(way.y - 7.dp.toPx())
            } else {
                pull.pull(change.positionChange().y)
            }
            if (!change.pressed) break
            if (isPulled) change.consume()
        }
        if (isPulled) pull.release(velocity.calculateVelocity().y)
    }
}

/** Text at the right of a sheet title: 44 high, 12 at the sides, w600 on2 ([isStrong] = on: "Selesai"). 15 sp, [isSmall] 14,5 ("Hapus semua", "Pakai saldo"). */
@Composable
fun SheetLink(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isSmall: Boolean = false,
    isStrong: Boolean = false
) {
    val colors = Kit.colors
    val interaction = remember { MutableInteractionSource() }
    val style = if (isSmall) Kit.type.segment else Kit.type.label
    Box(
        modifier
            .kitPressScale(interaction)
            .heightIn(min = TitleHeight)
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = text,
            style = style.copy(
                color = if (isStrong) colors.on else colors.on2,
                fontWeight = Kit.type.button.fontWeight,
            ),
            maxLines = 1,
        )
    }
}
