@file:Suppress("CompositionLocalAllowlist")

package com.ivy.ui.kit.frame

import android.annotation.SuppressLint
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import com.ivy.ui.kit.Kit

/** Tabs = dock and add button, AddOnly = only the button, None = neither. Column "Tab, bentuk" of 02-peta. */
enum class KitDock { Tabs, AddOnly, None }

enum class KitTab { Home, Insight, More }

/** The rows of the add menu. [Expense], [Income] and [Transfer] are also the three targets of the swipe. */
enum class KitAdd { Template, Subscription, Transfer, Income, Expense }

/** What floats above a page. [onTab] also gets the tab that is open: scroll to 0. */
@Immutable
class KitFloating(
    val dock: KitDock,
    val tab: KitTab?,
    val hasTemplates: Boolean = false,
    val onTab: (KitTab) -> Unit = {},
    /** Tap on the add button: `add` of 02-peta. [PageAdd] of the page comes first. */
    val onAdd: () -> Unit = {},
    val onAddMenu: (KitAdd) -> Unit = {},
)

/** [isMenuOpen] and [swipe] can be given for a snapshot of the add menu or of the swipe from the add button. */
@Stable
class KitWindowState internal constructor(menu: Boolean, swipe: KitAdd?, val overlay: KitOverlayState) {
    var isMenuOpen: Boolean by mutableStateOf(menu)
    var swipe: KitAdd? by mutableStateOf(swipe)
    internal var isDockHidden: Boolean by mutableStateOf(false)
    internal var pageAdd: (() -> Unit)? by mutableStateOf(null)

    /** Top in the window, in px, of what a toast must not cover: [toastAbove]. Null = nothing. KitPage sets it for `bottom`. */
    internal var toastFloor: MutableFloatState? by mutableStateOf(null)
}

@Composable
fun rememberKitWindowState(
    isMenuOpen: Boolean = false,
    swipe: KitAdd? = null,
    toast: KitToast? = null
): KitWindowState =
    remember { KitWindowState(isMenuOpen, swipe, KitOverlayState(toast)) }

/**
 * The whole window: [page], dock or rail, add button, add menu, and the one host of sheets, popups, hold menus and
 * toasts. WalletFrame only gives it data and navigation. KitShot uses the same one, so a feature needs no feature:main.
 * Bars: LocalKitInsets (ui.kit.benda) first, then WindowInsets; with LocalKitInsets no blur and no back handler. Order and blur: "Lapisan" of 02. A window of 600 dp or more has the rail of 07 in the place of the dock.
 */
@Composable
fun KitWindow(
    floating: KitFloating,
    modifier: Modifier = Modifier,
    state: KitWindowState = rememberKitWindowState(),
    hideAmounts: Boolean = false,
    hideIncome: Boolean = false,
    baseCurrency: String = "IDR",
    isCalculatorOrder: Boolean = false,
    page: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalKitWindowState provides state,
        LocalKitOverlay provides state.overlay,
        LocalAmountsHidden provides hideAmounts,
        LocalIncomeHidden provides hideIncome,
        LocalBaseCurrency provides baseCurrency,
        LocalCalculatorOrder provides isCalculatorOrder,
    ) {
        Box(modifier.fillMaxSize().background(Kit.colors.bg)) {
            page()
            KitDockLayer(floating, state)
            KitOverlayHost(state.overlay)
        }
    }
}

/** Dock or rail, add button, AddMenu, AddSwipe. Kerangka draws it. */
@Suppress("UnusedParameter")
@Composable
internal fun KitDockLayer(floating: KitFloating, state: KitWindowState) = Unit

/**
 * The add button of this page does [onAdd], for as long as the page is shown. Only where the target depends on what
 * the page shows: Utang (the open side), Atur kategori (the open type), Kurs (opens a sheet). Else 02-peta is enough.
 */
@Composable
fun PageAdd(onAdd: () -> Unit) {
    val state = LocalKitWindowState.current ?: return
    val current by rememberUpdatedState(onAdd)
    DisposableEffect(state) {
        val mine = { current() }
        state.pageAdd = mine
        onDispose { if (state.pageAdd === mine) state.pageAdd = null }
    }
}

/** Dock and add button go away while [isHidden], and come back when it is false or the page is left. Only Kurs, while its keys are up. */
@Composable
fun HideDock(isHidden: Boolean) {
    val state = LocalKitWindowState.current ?: return
    DisposableEffect(state, isHidden) {
        state.isDockHidden = isHidden
        onDispose { state.isDockHidden = false }
    }
}

/** A toast stays 12 above this: the buttons at the bottom of a page that has no KitPage(bottom), as the intro. */
@Composable
fun Modifier.toastAbove(): Modifier {
    val state = LocalKitWindowState.current ?: return this
    val top = remember { mutableFloatStateOf(Float.MAX_VALUE) }
    DisposableEffect(state) {
        state.toastFloor = top
        onDispose { if (state.toastFloor === top) state.toastFloor = null }
    }
    return onGloballyPositioned { top.floatValue = it.positionInWindow().y }
}

@SuppressLint("ComposeCompositionLocalUsage")
internal val LocalKitWindowState = staticCompositionLocalOf<KitWindowState?> { null }

/** 7 8 9 above on every keypad: the feature `standardKeypadLayout` is off. */
@SuppressLint("ComposeCompositionLocalUsage")
val LocalCalculatorOrder = staticCompositionLocalOf { false }

/** Only KitShot gives it: [scroll] = where the page starts in dp, [held] = the contentDescription of a BarIcon or the title of a row that a finger holds. */
@Immutable
data class KitPreview(val scroll: Int = 0, val held: String? = null)

@SuppressLint("ComposeCompositionLocalUsage")
val LocalKitPreview = compositionLocalOf { KitPreview() }
