package com.ivy.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitCurve
import com.ivy.ui.kit.KitTime
import com.ivy.ui.kit.frame.KitPaneBox
import com.ivy.ui.kit.frame.KitSide
import com.ivy.ui.kit.frame.LocalKitRightBack
import com.ivy.ui.kit.frame.LocalKitFold
import com.ivy.ui.kit.frame.kitPaneLine
import com.ivy.ui.motion.LocalScreenVisibilityScope
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

private val Line = 1.dp
private val EmptyIcon = 72.dp
private val EmptyInkDark = Color(0xFF26262A) // kit-ok: empty pane icon, dark, 07-tablet

/** Two panes of a wide window: one composition per opening, so a page that changes side is not drawn twice. */
@Composable
internal fun TwoPaneRoot(
    navigation: Navigation,
    savedStates: SaveableStateHolder,
    stores: ScreenStores,
    navGraph: @Composable (screen: Screen?) -> Unit,
    window: DpSize,
) {
    val panes = panesOf(navigation.stack, twoPane = true, default = navigation.paneDefault)
    LaunchedEffect(panes.needsRoot) {
        if (panes.needsRoot) navigation.insertPaneRoot()
    }
    SideEffect {
        navigation.rememberDefault(navigation.paneDefault.takeIf { panes.rightIsDefault })
    }
    if (LocalOnBackPressedDispatcherOwner.current != null) {
        BackHandler(enabled = navigation.previous != null) {
            @Suppress("DEPRECATION")
            navigation.onBackPressed()
        }
    }
    val shown = shownEntries(navigation, panes).toImmutableList()
    val selected = panes.right
    CompositionLocalProvider(
        LocalNavigation provides navigation,
        LocalPaneSelection provides selected,
        LocalKitRightBack provides panes.rightHasBack,
    ) {
        Box(Modifier.fillMaxSize()) {
            when {
                panes.full != null -> FullPane(shown, savedStates, stores, navGraph)
                else -> PairPanes(navigation, panes, shown, savedStates, stores, navGraph, window)
            }
            panes.dialogs.lastOrNull()?.let { screen ->
                val entry = navigation.entries.last { it.screen == screen }
                key(entry.id) {
                    ScreenDialog(entry, navigation, window, stores, { sweep(navigation, stores, savedStates) }) {
                        ScreenContent(entry, savedStates, stores, navGraph)
                    }
                }
            }
        }
    }
}

@Composable
private fun FullPane(
    shown: ImmutableList<Pair<ScreenEntry, KitSide>>,
    savedStates: SaveableStateHolder,
    stores: ScreenStores,
    navGraph: @Composable (screen: Screen?) -> Unit,
) {
    shown.forEach { (entry, side) ->
        key(entry.id) {
            PanePage(entry, side, savedStates, stores, navGraph, push = false)
        }
    }
}

@Composable
private fun PairPanes(
    navigation: Navigation,
    panes: Panes,
    shown: ImmutableList<Pair<ScreenEntry, KitSide>>,
    savedStates: SaveableStateHolder,
    stores: ScreenStores,
    navGraph: @Composable (screen: Screen?) -> Unit,
    window: DpSize,
) {
    Box(Modifier.fillMaxSize()) {
        shown.filter { it.second == KitSide.Left }.forEach { (entry, side) ->
            key(entry.id) {
                Box(Modifier.paneTouch(navigation, PaneSide.Left)) {
                    PanePage(entry, side, savedStates, stores, navGraph, push = false)
                }
            }
        }
        Box(
            Modifier
                .padding(start = kitPaneLine(window, LocalKitFold.current))
                .width(Line)
                .fillMaxHeight()
                .background(Kit.colors.ln)
        )
        val right = shown.filter { it.second == KitSide.Right }
        if (right.isEmpty()) {
            KitPaneBox(KitSide.Right) { EmptyPane(navigation.paneEmptyIcon.takeIf { panes.empty }) }
        } else {
            right.forEach { (entry, side) ->
                key(entry.id) {
                    Box(Modifier.paneTouch(navigation, PaneSide.Right)) {
                        PanePage(entry, side, savedStates, stores, navGraph, push = panes.rightHasBack)
                    }
                }
            }
        }
    }
}

@Composable
private fun PanePage(
    entry: ScreenEntry,
    side: KitSide,
    savedStates: SaveableStateHolder,
    stores: ScreenStores,
    navGraph: @Composable (screen: Screen?) -> Unit,
    push: Boolean,
) {
    KitPaneBox(side) {
        AnimatedVisibility(
            visible = true,
            enter = if (push) {
                slideInHorizontally(tween(KitTime.Page, easing = KitCurve.Move)) { it } // kit-ok: push 420 of 07
            } else {
                fadeIn(tween(KitTime.MeltIn, KitTime.MeltInDelay, KitCurve.Out)) // kit-ok: melt in of 07
            },
            exit = if (push) {
                slideOutHorizontally(tween(KitTime.Page, easing = KitCurve.Move)) { it } // kit-ok: push 420 of 07
            } else {
                fadeOut(tween(KitTime.MeltOut, easing = KitCurve.Out)) // kit-ok: melt out of 07
            },
        ) {
            DisposableEffect(entry.id) {
                stores.show(entry.id)
                onDispose { stores.hide(entry.id) }
            }
            CompositionLocalProvider(LocalScreenVisibilityScope provides this) {
                ScreenContent(entry, savedStates, stores, navGraph)
            }
        }
    }
}

@Composable
private fun EmptyPane(emptyIcon: Int?) {
    Box(Modifier.fillMaxSize().background(Kit.colors.bg), Alignment.Center) {
        if (emptyIcon != null) {
            val colors = Kit.colors
            Image(
                painter = painterResource(emptyIcon),
                contentDescription = null,
                modifier = Modifier.size(EmptyIcon).clearAndSetSemantics { },
                colorFilter = ColorFilter.tint(if (colors.isDark) EmptyInkDark else colors.sel),
            )
        }
    }
}

private fun shownEntries(navigation: Navigation, panes: Panes): List<Pair<ScreenEntry, KitSide>> {
    val entries = navigation.entries
    val found = ArrayList<Pair<ScreenEntry, KitSide>>()
    panes.full?.let { screen ->
        entries.lastOrNull { it.screen == screen }?.let { found += it to KitSide.Full }
    }
    panes.left?.let { screen ->
        entries.lastOrNull { it.screen == screen }?.let { found += it to KitSide.Left }
    }
    val right = panes.right
    if (right != null) {
        val entry = if (panes.rightIsDefault) {
            navigation.defaultEntry
        } else {
            entries.lastOrNull { it.screen == right }
        }
        if (entry != null) found += entry to KitSide.Right
    }
    return found
}

private fun sweep(navigation: Navigation, stores: ScreenStores, savedStates: SaveableStateHolder) {
    stores.sweep(navigation.openIds()).forEach { savedStates.removeState(it) }
}

private fun Modifier.paneTouch(navigation: Navigation, side: PaneSide): Modifier = this
    .pointerInput(side) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.any { it.pressed && !it.previousPressed }) {
                    navigation.touchSide = side
                }
            }
        }
    }
    .onFocusChanged { if (it.hasFocus) navigation.focusSide = side }
