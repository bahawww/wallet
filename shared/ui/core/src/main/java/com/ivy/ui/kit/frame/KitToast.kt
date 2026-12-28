package com.ivy.ui.kit.frame

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.kitFade
import com.ivy.ui.kit.kitTween
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * `LocalKitOverlay.current.show(KitToast("Udah dihapus", undo) { ... })`. With an [action] it stays until it is used.
 * Up to two lines. [onAction] may run after the page and its ViewModel are gone: call a use case in the scope of the app (`UndoUseCase.launch(token)`), not the ViewModel.
 */
@Immutable
class KitToast(
    val text: String,
    val action: String? = null,
    val isError: Boolean = false,
    val onAction: () -> Unit = {},
)

private const val ResultMillis = 4_000L
private const val ErrorMillis = 6_000L
private const val MoveMillis = 320
private val ToastMax = 440.dp

private class LastToast {
    var toast: KitToast? = null
}

/** The one toast, above the dock or above what [toastAbove] marks. */
@Composable
internal fun ToastHost(state: KitOverlayState, hasDock: Boolean, modifier: Modifier = Modifier, rail: Dp = 0.dp) {
    val calm = Kit.calm
    val toast = state.toast
    val last = remember { LastToast() }
    var left by remember { mutableIntStateOf(0) }
    if (toast != null) last.toast = toast else if (calm) last.toast = null
    left // Composes again once it has faded
    val shown = last.toast ?: return
    val fade = remember { Animatable(0f) }
    val move = remember { Animatable(0f) }
    LaunchedEffect(toast) {
        if (toast == null) {
            fade.animateTo(0f, kitFade())
            last.toast = null
            move.snapTo(0f)
            left++
        } else {
            coroutineScope {
                launch { fade.animateTo(1f, kitFade()) }
                launch { move.animateTo(1f, kitTween(MoveMillis)) }
            }
            if (toast.action == null) {
                delay(if (toast.isError) ErrorMillis else ResultMillis)
                if (state.toast === toast) state.hideToast()
            }
        }
    }
    val isWide = kitLayout(kitScreenSize()) != KitLayout.Phone
    val raw = rawInsets().nav
    val nav = if (isWide) wideNav(raw) else raw
    val floor = LocalKitWindowState.current
    val ime = WindowInsets.ime
    Layout(
        modifier = modifier.fillMaxSize(),
        content = {
            Box(
                Modifier.graphicsLayer {
                    alpha = if (calm) 1f else fade.value
                    translationY = if (calm) 0f else (1f - move.value) * 10.dp.toPx()
                }
            ) {
                ToastPill(state, shown)
            }
        }
    ) { measurables, constraints ->
        val beside = rail.roundToPx()
        val room = (constraints.maxWidth - beside - 32.dp.roundToPx()).coerceAtLeast(0)
        val width = if (isWide) minOf(room, ToastMax.roundToPx()) else room
        val pill = measurables.first().measure(Constraints(maxWidth = width, maxHeight = constraints.maxHeight))
        layout(constraints.maxWidth, constraints.maxHeight) {
            val lift = (if (hasDock) 90.dp else 26.dp).roundToPx()
            val overKeys = ime.getBottom(this@Layout).let { if (it > 0) it + 12.dp.roundToPx() else 0 }
            var y = constraints.maxHeight - maxOf(nav.roundToPx() + lift, overKeys) - pill.height
            val top = floor?.toastFloor?.floatValue
            if (top != null && top < y + pill.height) y = top.toInt() - 12.dp.roundToPx() - pill.height
            pill.place(beside + (constraints.maxWidth - beside - pill.width) / 2, y)
        }
    }
}

@Composable
private fun ToastPill(state: KitOverlayState, toast: KitToast) {
    val colors = Kit.colors
    val hasAction = toast.action != null
    val shape = RoundedCornerShape(if (hasAction) 26.dp else 22.dp)
    Row(
        Modifier
            .onGloballyPositioned { state.toastBounds = it.boundsInWindow() }
            .background(colors.pri, shape)
            // Neither a tap nor a pull reaches the page below
            .pointerInput(Unit) { detectTapGestures { } }
            .pointerInput(toast) {
                var pulled = 0f
                detectVerticalDragGestures(onDragStart = { pulled = 0f }) { change, amount ->
                    change.consume()
                    pulled += amount
                    if (pulled > 18.dp.toPx() && state.toast === toast) state.hideToast()
                }
            }
            .semantics { liveRegion = if (toast.isError) LiveRegionMode.Assertive else LiveRegionMode.Polite }
            .then(if (hasAction) Modifier.height(52.dp) else Modifier.heightIn(min = 44.dp))
            .padding(
                // The warning icon stands nearer to the edge than text does
                start = if (toast.isError) 14.dp else 20.dp,
                end = if (hasAction) 4.dp else 20.dp,
                // The 52 of a toast with an action hold two lines of text, so nothing above and below
                top = if (hasAction) 0.dp else 8.dp,
                bottom = if (hasAction) 0.dp else 8.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (toast.isError) {
            Image(
                painter = painterResource(R.drawable.kit_warn),
                contentDescription = null,
                modifier = Modifier.size(KitSize.IconMid),
                colorFilter = ColorFilter.tint(colors.onpri),
            )
            Box(Modifier.width(16.dp))
        }
        BasicText(
            text = toast.text,
            modifier = Modifier.weight(1f, fill = false),
            style = Kit.type.toast.copy(color = colors.onpri),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (toast.action != null) {
            Box(Modifier.width(16.dp))
            Box(
                Modifier
                    .height(44.dp)
                    .background(colors.onpri.copy(alpha = .16f), RoundedCornerShape(22.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                    ) {
                        // First, so the action can show a toast of its own
                        state.hideToast()
                        toast.onAction()
                    }
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(toast.action, style = Kit.type.toast.copy(color = colors.onpri), maxLines = 1)
            }
        }
    }
}
