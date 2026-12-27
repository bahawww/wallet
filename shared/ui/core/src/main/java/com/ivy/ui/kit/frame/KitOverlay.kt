@file:Suppress("CompositionLocalAllowlist")

package com.ivy.ui.kit.frame

import android.annotation.SuppressLint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalContext
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.currentCompositionLocalContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

enum class KitLayerKind { Sheet, Popup, Hold }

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

    /** Replaces the toast that is there. Allowed in every callback, also when the page closes next. */
    fun show(toast: KitToast) {
        this.toast = toast
    }

    fun hideToast() {
        toast = null
    }

    /** What was typed in a sheet that was closed without Simpan, by the title of the sheet. */
    internal val drafts = mutableMapOf<String, Any>()

    /** WalletFrame, when another page comes: the drafts go, and a toast with an action unless it came less than 700 ms ago. */
    fun onPage() {
        drafts.clear()
    }
}

@Stable
internal class KitLayerEntry(val kind: KitLayerKind) {
    var onDismiss: () -> Unit by mutableStateOf({})
    var locals: CompositionLocalContext? by mutableStateOf(null)
    var content: @Composable () -> Unit by mutableStateOf({})
}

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
        host.layers += entry
        onDispose { host.layers -= entry }
    }
}

/** Scrim, motion, back and the toast are the work of Kerangka. The content is already drawn. */
@Composable
internal fun KitOverlayHost(state: KitOverlayState) {
    val entry = state.top ?: return
    val locals = entry.locals ?: return
    key(entry) { CompositionLocalProvider(locals) { entry.content() } }
}

@SuppressLint("ComposeCompositionLocalUsage")
val LocalKitOverlay = staticCompositionLocalOf<KitOverlayState> { error("No KitWindow") }
