@file:Suppress("CompositionLocalAllowlist")

package com.ivy.ui.kit.frame

import android.annotation.SuppressLint
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalContext
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.benda.KitInsets
import com.ivy.ui.kit.benda.LocalKitInsets
import com.ivy.ui.motion.backdropSource
import com.ivy.ui.motion.rememberBackdrop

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
    /** What the add button does, for TalkBack. Null = "Catat pengeluaran". */
    val addLabel: String? = null,
)

/** [isMenuOpen] and [swipe] can be given for a snapshot of the add menu or of the swipe from the add button. */
@Stable
class KitWindowState internal constructor(menu: Boolean, swipe: KitAdd?, val overlay: KitOverlayState) {
    var isMenuOpen: Boolean by mutableStateOf(menu)

    /** The target under the finger while it swipes from the add button, null = no swipe. */
    var swipe: KitAdd? by mutableStateOf(swipe)

    /** False while the finger of [swipe] is still too close to the button: letting go does nothing. */
    internal var isSwipeValid: Boolean by mutableStateOf(swipe != null)
    internal var isDockHidden: Boolean by mutableStateOf(false)
    internal var pageAdd: (() -> Unit)? by mutableStateOf(null)

    /** Top in the window, in px, of what a toast must not cover: [toastAbove]. Null = nothing. KitPage sets it for `bottom`. */
    internal var toastFloor: MutableFloatState? by mutableStateOf(null)

    /** The scrolls of the pages that are composed, the newest last: a tap on the open tab goes to the top. */
    internal val scrolls = mutableListOf<LazyListState>()

    internal var tip: KitTip? by mutableStateOf(null)

    /** Above everything: Naikin / Turunin of a sorted row. */
    internal var topMenu: KitTopMenu? by mutableStateOf(null)
}

/** The content of a menu that is drawn above sheets, with the locals of the place that opens it. */
@Stable
internal class KitTopMenu(val locals: CompositionLocalContext, val content: @Composable () -> Unit)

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
@OptIn(ExperimentalComposeUiApi::class)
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
    // Behind the menu of a held row is the whole window, behind the dock and the add menu only the page
    val windowBackdrop = rememberBackdrop()
    val pageBackdrop = rememberBackdrop()
    val isCovered = state.overlay.isCovered
    val screen = Kit.window.size
    val isWide = kitLayout(screen) != KitLayout.Phone
    // A wide window has the rail in the place of the dock: nothing to keep free at the bottom
    val dock = if (state.isDockHidden || isWide) KitDock.None else floating.dock
    val rail = if (isWide && floating.tab != null) RailWidth else 0.dp
    val leftTitle = remember { KitLeftTitle() }
    CoveredFocus(isCovered) { pageFocus ->
        CompositionLocalProvider(
            LocalKitWindowState provides state,
            LocalKitOverlay provides state.overlay,
            LocalAmountsHidden provides hideAmounts,
            LocalIncomeHidden provides hideIncome,
            LocalBaseCurrency provides baseCurrency,
            LocalCalculatorOrder provides isCalculatorOrder,
            LocalKitScreen provides screen,
            LocalKitLeftTitle provides leftTitle,
        ) {
            Box(modifier.fillMaxSize().background(Kit.colors.bg).toastWatch(state.overlay)) {
                Box(pageFocus.fillMaxSize().backdropSource(windowBackdrop)) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .backdropSource(pageBackdrop)
                            .hiddenFromTalkBack(isCovered || state.isMenuOpen)
                    ) {
                        CompositionLocalProvider(LocalKitDock provides dock, content = page)
                    }
                    Box(Modifier.fillMaxSize().hiddenFromTalkBack(isCovered)) {
                        KitDockLayer(floating, state, pageBackdrop)
                    }
                }
                KitOverlayHost(state.overlay, windowBackdrop, hasDock = dock == KitDock.Tabs, rail = rail)
                KitTopLayer(state)
            }
        }
    }
}

/** The field that had the focus loses it under a sheet, and gets it back when the last one is closed. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun CoveredFocus(isCovered: Boolean, content: @Composable (Modifier) -> Unit) {
    val focus = LocalFocusManager.current
    val page = remember { FocusRequester() }
    val wasCovered = remember { booleanArrayOf(false) }
    LaunchedEffect(isCovered) {
        if (isCovered) {
            page.saveFocusedChild()
            focus.clearFocus()
        } else if (wasCovered[0]) {
            page.restoreFocusedChild()
        }
        wasCovered[0] = isCovered
    }
    content(Modifier.focusRequester(page).focusGroup())
}

private fun Modifier.hiddenFromTalkBack(isHidden: Boolean): Modifier =
    if (isHidden) clearAndSetSemantics { } else this

/** Status and navigation bar as the formulas of the place that asks have them: a pane or a dialog has its own. */
@Composable
internal fun kitInsets(): KitInsets {
    val pane = LocalKitPane.current ?: return rawInsets()
    val status = when {
        pane.isTwoColumn -> SplitStatus
        pane.side == KitSide.Dialog -> DialogStatus
        else -> rawInsets().status
    }
    return KitInsets(status, pane.nav)
}

private val DialogStatus = 16.dp
private val SplitStatus = 28.dp

/** Status and navigation bar: those of a still picture first, else those of the window. */
@Composable
internal fun rawInsets(): KitInsets {
    LocalKitInsets.current?.let { return it }
    val density = LocalDensity.current
    val status = WindowInsets.statusBars.getTop(density)
    val nav = WindowInsets.navigationBars.getBottom(density)
    return with(density) { KitInsets(status.toDp(), nav.toDp()) }
}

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
@Suppress("ModifierComposable")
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

/** What floats above the page now: the fade at the bottom of a KitPage follows it. */
@SuppressLint("ComposeCompositionLocalUsage")
internal val LocalKitDock = compositionLocalOf { KitDock.None }

/** 7 8 9 above on every keypad: the feature `standardKeypadLayout` is off. */
@SuppressLint("ComposeCompositionLocalUsage")
val LocalCalculatorOrder = staticCompositionLocalOf { false }

/** Only KitShot gives it: [scroll] = where the page starts in dp, [held] = the contentDescription of a BarIcon or the title of a row that a finger holds. */
@Suppress("DataClassDefaultValues")
@Immutable
data class KitPreview(val scroll: Int = 0, val held: String? = null)

@SuppressLint("ComposeCompositionLocalUsage")
val LocalKitPreview = compositionLocalOf { KitPreview() }
