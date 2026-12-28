@file:Suppress("CompositionLocalAllowlist")

package com.ivy.ui.kit.frame

import android.annotation.SuppressLint
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalContext
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.currentCompositionLocalContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitTime
import com.ivy.ui.kit.benda.LocalKitInsets
import com.ivy.ui.kit.kitFade
import com.ivy.ui.kit.kitTween
import com.ivy.ui.motion.Backdrop
import kotlin.math.abs

enum class KitLayerKind { Sheet, Popup, Hold, Dialog }

/** An action toast ignores taps and scrolls for this long after it came. */
private const val ToastGrace = 4_000L

/** An action toast that came this shortly before a page change stays on the next page. */
private const val ToastCarry = 700L
private const val ScrimIn = 250
private const val PulledScrim = .9f
private const val DialogIn = 320
private const val DialogOut = 280

/**
 * The one host of the window. A sheet is not opened with a call: a page composes it (`if (state.isOpen) AmountSheet(...)`)
 * and [KitLayer] draws it here. When a sheet comes while another one goes, the scrim stays and only the content changes.
 */
@Stable
class KitOverlayState internal constructor(toast: KitToast?) {
    internal val layers = mutableStateListOf<KitLayerEntry>()
    internal val top: KitLayerEntry? get() = layers.lastOrNull()

    /** While true the blur of dock and bar is off. */
    val isCovered: Boolean get() = layers.isNotEmpty()

    var toast: KitToast? by mutableStateOf(toast)
        private set

    /** Milliseconds that only go up. A test sets its own. */
    internal var clock: () -> Long = { System.nanoTime() / 1_000_000 }

    /** The order in which layers and toasts came: a toast older than the top layer is drawn below its scrim. */
    private var serial = 0
    internal var toastSerial = 0
        private set
    private var toastAt = 0L

    /** Where the toast is in the window: a tap on it is not a tap elsewhere. */
    internal var toastBounds = Rect.Zero

    /** The item of the last popup: WaitSheet shows the same one. */
    internal var popupItem: (@Composable () -> Unit)? = null

    internal fun nextSerial(): Int = ++serial

    /** Replaces the toast that is there. Allowed in every callback, also when the page closes next. */
    fun show(toast: KitToast) {
        this.toast = toast
        toastSerial = nextSerial()
        toastAt = clock()
    }

    fun hideToast() {
        toast = null
    }

    /** A tap elsewhere or a scroll: it ends an action toast that had its time. */
    internal fun passToast(serial: Int) {
        if (serial == toastSerial && toast?.action != null && clock() - toastAt >= ToastGrace) hideToast()
    }

    /** What was typed in a sheet that was closed without Simpan, by the title of the sheet. */
    internal val drafts = mutableMapOf<String, Any>()

    /** WalletFrame, when another page comes: the drafts go, and a toast with an action unless it came less than 700 ms ago. */
    fun onPage() {
        drafts.clear()
        if (toast?.action != null && clock() - toastAt >= ToastCarry) hideToast()
    }
}

@Stable
internal class KitLayerEntry(val kind: KitLayerKind) {
    var onDismiss: () -> Unit by mutableStateOf({})
    var locals: CompositionLocalContext? by mutableStateOf(null)
    var content: @Composable () -> Unit by mutableStateOf({})
    var serial = 0
    var motion = KitLayerMotion(isArrived = false)
}

/** What the content of a layer reads to move itself. */
@Stable
internal class KitLayerMotion(isArrived: Boolean) {
    /** 0 = not there, 1 = in its place. */
    val progress = Animatable(if (isArrived) 1f else 0f)
    var isLeaving: Boolean by mutableStateOf(false)

    /** How far a sheet is pulled down, 0..1 of its height: the scrim fades with it. */
    val pull: MutableFloatState = mutableFloatStateOf(0f)
}

@SuppressLint("ComposeCompositionLocalUsage")
internal val LocalKitLayer = staticCompositionLocalOf { KitLayerMotion(isArrived = true) }

/**
 * Draws [content] above the whole window and with the composition locals of the page that calls it. Back, a tap beside it
 * and a pull call [onDismiss]; the caller then stops composing it, and the host plays the way out with the last content.
 * KitSheet, the popups and HoldMenu use it. A screen does not.
 */
@Composable
fun KitLayer(kind: KitLayerKind, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val host = LocalKitOverlay.current
    val locals = currentCompositionLocalContext
    val entry = remember(host) { KitLayerEntry(kind) }
    SideEffect {
        entry.onDismiss = onDismiss
        entry.locals = locals
        entry.content = content
    }
    DisposableEffect(host, entry) {
        entry.serial = host.nextSerial()
        host.layers += entry
        onDispose { host.layers -= entry }
    }
}

private class Kept {
    var layer: KitLayerEntry? = null
}

/** The layer of one place in the host. It stays until it has gone. */
@Stable
private class Shown(val layer: KitLayerEntry?, val isUp: Boolean)

@Composable
private fun rememberShown(top: KitLayerEntry?): Shown {
    val calm = Kit.calm
    val kept = remember { Kept() }
    var left by remember { mutableIntStateOf(0) }
    val before = kept.layer
    if (top != null) {
        if (top !== before) {
            // In the place of another one it does not come in again
            val isSwap = before != null && before.kind == top.kind && top.kind != KitLayerKind.Hold &&
                !before.motion.isLeaving
            top.motion = KitLayerMotion(isArrived = calm || isSwap)
            kept.layer = top
        }
        top.motion.isLeaving = false
    } else if (calm) {
        kept.layer = null
    } else {
        before?.motion?.isLeaving = true
    }
    left // Composes again once a layer is gone
    val layer = kept.layer
    if (layer != null) {
        val motion = layer.motion
        LaunchedEffect(layer, motion.isLeaving) {
            if (motion.isLeaving) {
                motion.progress.animateTo(0f, kitTween(layer.kind.outMillis))
                if (kept.layer === layer) {
                    kept.layer = null
                    left++
                }
            } else {
                motion.progress.animateTo(1f, kitTween(layer.kind.inMillis))
            }
        }
    }
    return Shown(layer, isUp = top != null)
}

@Composable
private fun Layer(layer: KitLayerEntry?, backdrop: Backdrop) {
    val locals = layer?.locals ?: return
    val motion = layer.motion
    Box(Modifier.fillMaxSize().zIndex(1f).blocked(motion.isLeaving)) {
        key(layer) {
            CompositionLocalProvider(locals) {
                CompositionLocalProvider(
                    LocalKitLayer provides motion,
                    LocalKitBackdrop provides backdrop,
                    // A copy of a row in a layer does not fly
                    LocalKitFly provides null,
                    content = layer.content,
                )
            }
        }
    }
}

/**
 * Scrim, the dialog, one layer above it, back and the toast. [backdrop] is the whole window below, [hasDock] lifts the
 * toast over the dock, [rail] keeps it beside the rail.
 */
@Composable
internal fun KitOverlayHost(state: KitOverlayState, backdrop: Backdrop, hasDock: Boolean, rail: Dp = 0.dp) {
    val dialogTop = state.layers.lastOrNull { it.kind == KitLayerKind.Dialog && it.locals != null }
    // What was open when the dialog came is under it and not drawn
    val top = state.layers.lastOrNull { it.kind != KitLayerKind.Dialog }
        ?.takeIf { it.locals != null && (dialogTop == null || it.serial > dialogTop.serial) }
    val dialog = rememberShown(dialogTop)
    val other = rememberShown(top)
    val isStill = LocalKitInsets.current != null

    Box(Modifier.fillMaxSize()) {
        val above = maxOf(dialog.layer?.serial ?: 0, other.layer?.serial ?: 0)
        ToastHost(state, hasDock, Modifier.zIndex(if (state.toastSerial > above) 2f else 0f), rail)
        Scrim(dialog.layer, isShown = dialog.isUp)
        // Its own back comes first, so that of its content wins
        if (dialogTop != null && !isStill) {
            BackHandler { dialogTop.onDismiss() }
        }
        Layer(dialog.layer, backdrop)
        Scrim(other.layer, isShown = other.isUp && other.layer?.kind != KitLayerKind.Hold)
        Layer(other.layer, backdrop)
    }
    if (top != null && !isStill) {
        BackHandler { state.top?.onDismiss?.invoke() }
    }
}

/** A layer on its way out takes no more taps: its actions are done. */
private fun Modifier.blocked(isBlocked: Boolean): Modifier = if (!isBlocked) {
    this
} else {
    pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
        }
    }
}

/** The window behind a layer, for the blur of HoldMenu. */
@SuppressLint("ComposeCompositionLocalUsage")
internal val LocalKitBackdrop = staticCompositionLocalOf<Backdrop?> { null }

private val KitLayerKind.inMillis: Int
    get() = when (this) {
        KitLayerKind.Sheet -> KitTime.SheetIn
        KitLayerKind.Popup -> KitTime.PopupIn
        KitLayerKind.Hold -> KitTime.Menu
        KitLayerKind.Dialog -> DialogIn
    }

private val KitLayerKind.outMillis: Int
    get() = when (this) {
        KitLayerKind.Sheet -> KitTime.SheetOut
        KitLayerKind.Popup -> KitTime.PopupOut
        KitLayerKind.Hold -> KitTime.MenuOut
        KitLayerKind.Dialog -> DialogOut
    }

/** One scrim for every sheet and popup, so a change of content does not flicker. */
@Composable
private fun Scrim(layer: KitLayerEntry?, isShown: Boolean) {
    val calm = Kit.calm
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(isShown) {
        alpha.animateTo(if (isShown) 1f else 0f, kitFade(if (isShown) ScrimIn else KitTime.SheetOut))
    }
    if (!isShown && (calm || alpha.value == 0f)) return
    val color = Kit.colors.scrim
    Box(
        Modifier
            .fillMaxSize()
            .zIndex(1f)
            .drawBehind {
                val shown = if (calm) 1f else alpha.value
                val pulled = layer?.motion?.pull?.floatValue ?: 0f
                drawRect(color, alpha = shown * (1f - PulledScrim * pulled))
            }
            .then(
                if (isShown) {
                    Modifier.pointerInput(layer) { detectTapGestures { layer?.onDismiss?.invoke() } }
                } else {
                    Modifier
                }
            )
            // TalkBack closes with back
            .clearAndSetSemantics { }
    )
}

/**
 * Watches the whole window for a tap elsewhere or a scroll, which end an action toast. It takes nothing away from what
 * is under the finger.
 */
@Suppress("ComplexCondition")
internal fun Modifier.toastWatch(state: KitOverlayState): Modifier = pointerInput(state) {
    val scrolled = 40.dp.toPx()
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val toast = state.toast
        val serial = state.toastSerial
        var way = Offset.Zero
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            event.changes.firstOrNull { it.id == down.id }?.let { way = it.position - down.position }
        } while (event.changes.any { it.pressed })
        val isTap = way.getDistance() < viewConfiguration.touchSlop
        if (toast?.action != null && down.position !in state.toastBounds && (isTap || abs(way.y) > scrolled)) {
            state.passToast(serial)
        }
    }
}

@SuppressLint("ComposeCompositionLocalUsage")
val LocalKitOverlay = staticCompositionLocalOf<KitOverlayState> { error("No KitWindow") }
