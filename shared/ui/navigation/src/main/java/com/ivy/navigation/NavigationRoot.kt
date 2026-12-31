package com.ivy.navigation

import android.annotation.SuppressLint
import android.os.SystemClock
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.rememberLifecycleOwner
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ivy.ui.kit.frame.KitDialog
import com.ivy.ui.kit.frame.KitLayout
import com.ivy.ui.kit.frame.KitPaneBox
import com.ivy.ui.kit.frame.KitSide
import com.ivy.ui.kit.frame.kitIsLow
import com.ivy.ui.kit.frame.LocalKitFold
import com.ivy.ui.kit.frame.KitFoldAxis
import com.ivy.ui.kit.frame.kitFoldLayout
import com.ivy.ui.kit.frame.kitLayout
import com.ivy.ui.kit.frame.kitScreenSize
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitMove
import com.ivy.ui.kit.KitPlace
import com.ivy.ui.kit.KitRoot
import com.ivy.ui.kit.doubleTapGuard
import com.ivy.ui.kit.durationMillis
import com.ivy.ui.kit.frame.CalendarFlightOverlay
import com.ivy.ui.kit.frame.CalendarFlightState
import com.ivy.ui.kit.frame.KitFly
import com.ivy.ui.kit.frame.KitFlyPage
import com.ivy.ui.kit.frame.LocalKitFly
import com.ivy.ui.kit.kitMove
import com.ivy.ui.kit.transform
import com.ivy.ui.motion.LocalScreenVisibilityScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.coroutines.coroutineContext
import kotlin.math.roundToLong

@SuppressLint("ComposeCompositionLocalUsage")
internal val LocalNavigation = compositionLocalOf<Navigation> { error("No LocalNavigation") }

/** Where a screen is, for [kitMove]. Only feature/main knows the tab, so this is for previews. */
private fun placeOf(screen: Screen): KitPlace =
    KitPlace(root = KitRoot.Home.takeIf { screen == MainScreen }, dockTab = 0, rises = screen.rises)

/** What NavigationRoot remembers of the screens for the movement between them. */
internal class Pages {
    private val flying = HashMap<Int, KitFlyPage>()

    /** By the id of the deeper screen: something flew to it, so it flies back too. */
    internal val shares = HashMap<Int, Boolean>()

    fun flyOf(id: Int): KitFlyPage = flying.getOrPut(id, ::KitFlyPage)

    fun sharesBetween(below: ScreenEntry, deeper: ScreenEntry, goingBack: Boolean): Boolean {
        if (goingBack) return shares[deeper.id] == true
        // Asked again while the transition runs: the answer of the start counts
        return shares.getOrPut(deeper.id) {
            val key = flyKeyOf(deeper.screen)
            key != null && flying[below.id]?.shows(matchesFlyKey(key)) == true
        }
    }

    fun remove(id: Int) {
        flying -= id
        shares -= id
    }
}

/**
 * Shows the current screen and moves between screens as 02-kerangka says: see [kitMove]. The screen
 * below is as it was left, and the back gesture of Android 14 shows it before the finger lets go.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Suppress("ModifierMissing") // fills the window
@Composable
fun NavigationRoot(
    navigation: Navigation,
    place: (Screen) -> KitPlace = ::placeOf,
    navGraph: @Composable (screen: Screen?) -> Unit
) {
    val savedStates = rememberSaveableStateHolder()
    // Null in previews and screenshot tests, which have no activity
    val activityOwner = LocalViewModelStoreOwner.current
    val stores = if (activityOwner != null) viewModel<ScreenStores>() else remember { ScreenStores() }
    val pages = remember { Pages() }
    val edge = remember { EdgeBack() }
    val change = navigation.change
    // A wide window has its dialogs above the screen, which stays where it is
    val window = kitScreenSize()
    val fold = LocalKitFold.current
    val layout = kitFoldLayout(window, fold)
    val isWide = layout != KitLayout.Phone
    val isTwoPane = layout == KitLayout.TwoPane
    SideEffect { navigation.twoPane = isTwoPane }
    // Screenshot tests draw the panes themselves, with an empty stack
    if (isTwoPane && navigation.stack.isNotEmpty()) {
        TwoPaneRoot(navigation, savedStates, stores, navGraph, window)
        return
    }
    val target = if (isWide) navigation.paneEntry else change.to
    val dialog = change.to?.takeIf { it !== target }
    val state = remember { SeekableTransitionState(target) }
    val calm = Kit.calm
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val tabShift = with(LocalDensity.current) { 20.dp.roundToPx() } * if (isRtl) -1 else 1
    val latestPlace by rememberUpdatedState(place)
    val latestCalm by rememberUpdatedState(calm)
    var changedAt by remember { mutableLongStateOf(Long.MIN_VALUE) }

    fun sweep() {
        stores.sweep(navigation.openIds()).forEach {
            savedStates.removeState(it)
            pages.remove(it)
        }
    }

    LaunchedEffect(change, isWide) {
        changedAt = SystemClock.uptimeMillis()
        moveToTarget(state, target, edge, latestPlace, pages, calm)
        sweep()
    }

    // Before the screens, so that their own back handlers come first
    if (LocalOnBackPressedDispatcherOwner.current != null) {
        EdgeBackHandler(navigation, edge, state, calm, isWide, isTwoPane)
    }

    val statusBar = WindowInsets.statusBars
    val density = LocalDensity.current
    // The back button of a KitBar: two quick taps on it are two steps back
    CompositionLocalProvider(LocalNavigation provides navigation) {
        SharedTransitionLayout(
            Modifier.doubleTapGuard(
                changedAt = { changedAt },
                isBackButton = {
                    with(density) { it.x < 64.dp.toPx() && it.y < statusBar.getTop(this) + 56.dp.toPx() }
                },
            )
        ) {
            val transition = rememberTransition(state, label = "screen")
            val moveFlyKey = remember(state, navigation) {
                derivedStateOf { activeFlyKey(state.currentState, state.targetState, navigation.change) }
            }
            val calFlight = remember(state, navigation, edge, pages, moveFlyKey) {
                CalendarFlightState().apply {
                    bind(
                        fromId = { state.currentState?.id ?: NoScreen },
                        toId = { state.targetState?.id ?: NoScreen },
                        isActive = {
                            isCalendarFlyActive(
                                calm = latestCalm,
                                isEdgeBack = edge.isOn,
                                flyKey = moveFlyKey.value,
                                current = state.currentState,
                                target = state.targetState,
                                place = latestPlace,
                                pages = pages,
                            )
                        },
                        progress = { state.fraction },
                    )
                }
            }
            transition.AnimatedContent(
                transitionSpec = { screenTransform(place, pages, edge, calm, tabShift, isRtl) }
            ) { entry ->
                val id = entry?.id ?: NoScreen
                DisposableEffect(id) {
                    stores.show(id)
                    onDispose {
                        stores.hide(id)
                        sweep()
                    }
                }
                val page = pages.flyOf(id)
                val fly = remember(this, page, edge, moveFlyKey, calFlight, id) {
                    KitFly(
                        transition = this@SharedTransitionLayout,
                        visibility = this,
                        page = page,
                        isEnabled = { !edge.isOn },
                        allows = { key -> isFlyKeyAllowed(key, moveFlyKey.value) },
                        calendar = calFlight,
                        pageId = id,
                    )
                }
                CompositionLocalProvider(
                    LocalScreenVisibilityScope provides this,
                    // Keep LocalKitFly stable so predictive back does not recompose the whole returning page
                    LocalKitFly provides fly,
                ) {
                    ScreenContainer(entry = entry, isCurrent = entry === navigation.change.to, edge = edge) {
                        InPane(entry) { ScreenContent(entry, savedStates, stores, navGraph) }
                    }
                }
            }
            CalendarFlightOverlay(
                state = calFlight,
                fromId = state.currentState?.id ?: NoScreen,
                toId = state.targetState?.id ?: NoScreen,
                isActive = {
                    isCalendarFlyActive(
                        calm = calm,
                        isEdgeBack = edge.isOn,
                        flyKey = moveFlyKey.value,
                        current = state.currentState,
                        target = state.targetState,
                        place = latestPlace,
                        pages = pages,
                    )
                },
                progress = { state.fraction },
            )
        }
        if (dialog != null) {
            key(dialog.id) {
                ScreenDialog(dialog, navigation, window, stores, ::sweep) {
                    ScreenContent(dialog, savedStates, stores, navGraph)
                }
            }
        }
    }
}

@Suppress("LongParameterList")
internal fun isCalendarFlyActive(
    calm: Boolean,
    isEdgeBack: Boolean,
    flyKey: String?,
    current: ScreenEntry?,
    target: ScreenEntry?,
    place: (Screen) -> KitPlace,
    pages: Pages,
): Boolean {
    val canFly = !calm && !isEdgeBack && flyKey == "cal"
    val hasDistinctScreens = current != null && target != null && current !== target
    val isInsight = if (hasDistinctScreens) {
        val insightTab = KitRoot.Category.dockTab
        place(current.screen).root?.dockTab == insightTab || place(target.screen).root?.dockTab == insightTab
    } else {
        false
    }
    val move = if (canFly && hasDistinctScreens && !isInsight) {
        moveBetween(current, target, place, pages, calm)
    } else {
        KitMove.None
    }
    return move == KitMove.Melt || move == KitMove.MeltBack
}

/** A screen of a wide window: beside the rail, or over the whole of it. */
@Composable
private fun InPane(entry: ScreenEntry?, content: @Composable () -> Unit) {
    if (entry == null) {
        content()
    } else {
        KitPaneBox(if (entry.screen.pane == PaneRole.Full) KitSide.Full else KitSide.Only, content)
    }
}

/** The forms that keep one column also where there is room for two. */
private val Screen.hasKeys: Boolean
    get() = this !is EditAccountScreen && this !is EditCategoryScreen

/** A form with keys has two columns in a window that is wide enough for two panes, or too low for a dialog. */
fun dialogHasTwoColumns(screen: Screen, window: DpSize): Boolean =
    screen.hasKeys && (kitLayout(window) == KitLayout.TwoPane || kitIsLow(window))

@Composable
internal fun ScreenDialog(
    entry: ScreenEntry,
    navigation: Navigation,
    window: DpSize,
    stores: ScreenStores,
    sweep: () -> Unit,
    content: @Composable () -> Unit,
) {
    val back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val swept by rememberUpdatedState(sweep)
    KitDialog(
        isTwoColumn = dialogHasTwoColumns(entry.screen, window),
        tableForm = entry.screen.hasKeys && LocalKitFold.current?.axis == KitFoldAxis.Table,
        // Through the back handlers, so that a draft can ask first
        onDismiss = {
            @Suppress("DEPRECATION")
            if (back != null) back.onBackPressed() else navigation.onBackPressed()
        },
    ) {
        DisposableEffect(entry.id) {
            stores.show(entry.id)
            onDispose {
                stores.hide(entry.id)
                swept()
            }
        }
        content()
    }
}

@Suppress("LongParameterList")
internal suspend fun moveToTarget(
    state: SeekableTransitionState<ScreenEntry?>,
    target: ScreenEntry?,
    edge: EdgeBack,
    place: (Screen) -> KitPlace,
    pages: Pages,
    calm: Boolean,
) {
    edge.cancelReturn()
    if (finishCommittedEdge(state, target, edge)) return
    // A step that came while the finger was still on the way, cancelling, or leaving toward another target
    if (edge.isOn) {
        val settled = settledEdgeEntry(edge)
        if (settled != null) state.snapTo(settled)
        edge.end()
    }
    if (state.currentState === target && state.targetState === target) return
    val from = transitionOrigin(state.currentState, state.targetState, target)
    val duration = moveBetween(from, target, place, pages, calm).durationMillis()
    if (duration == 0) {
        state.snapTo(target)
    } else {
        animateToTarget(state, target, duration)
    }
}

private suspend fun animateToTarget(
    state: SeekableTransitionState<ScreenEntry?>,
    target: ScreenEntry?,
    durationMillis: Int,
) {
    // Compose and draw the target at fraction 0 before starting the clock so a heavy first frame
    // (e.g. Home returning under a closing popup) never eats the exit animation.
    if (state.currentState === state.targetState && state.targetState !== target) {
        state.seekTo(0f, target)
        val startNanos = withFrameNanos { it }
        val durationNanos = durationMillis * NanosPerMilli
        var elapsedNanos = 0L
        var lastNanos = startNanos
        while (elapsedNanos < durationNanos) {
            val scale = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
            if (scale <= 0f || scale.isNaN()) break
            val now = withFrameNanos { it }
            val rawDelta = (now - lastNanos).coerceAtLeast(0L)
            lastNanos = now
            elapsedNanos += (rawDelta / scale).roundToLong()
            state.seekTo((elapsedNanos.toFloat() / durationNanos).coerceIn(0f, 1f), target)
        }
        state.snapTo(target)
        return
    }
    // Reverse a running seek cleanly back to currentState without snapping currentState === targetState
    if (state.currentState === target && state.targetState !== target) {
        reverseSeekToCurrent(state, target, durationMillis)
        return
    }
    // Mid-flight interruption: let SeekableTransitionState preserve running child initial values
    val spec = tween<Float>(durationMillis, easing = LinearEasing) // kit-ok: each move applies its own curve
    state.animateTo(target, spec)
}

private suspend fun reverseSeekToCurrent(
    state: SeekableTransitionState<ScreenEntry?>,
    target: ScreenEntry?,
    durationMillis: Int,
) {
    val startFraction = state.fraction.coerceIn(0f, 1f)
    val reverseTarget = state.targetState
    val remainingNanos = (durationMillis * startFraction * NanosPerMilli).roundToLong()
    var elapsedNanos = 0L
    var lastNanos = if (remainingNanos > 0L) withFrameNanos { it } else 0L
    while (elapsedNanos < remainingNanos) {
        val scale = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
        if (scale <= 0f || scale.isNaN()) break
        val now = withFrameNanos { it }
        val rawDelta = (now - lastNanos).coerceAtLeast(0L)
        lastNanos = now
        elapsedNanos += (rawDelta / scale).roundToLong()
        val f = (startFraction * (1f - elapsedNanos.toFloat() / remainingNanos)).coerceIn(0f, 1f)
        state.seekTo(f, reverseTarget)
    }
    state.snapTo(target)
}

private suspend fun finishCommittedEdge(
    state: SeekableTransitionState<ScreenEntry?>,
    target: ScreenEntry?,
    edge: EdgeBack,
): Boolean {
    val leavingPage = edge.page
    return when {
        edge.isLeaving && leavingPage != null && target === edge.below -> {
            edge.leave()
            if (edge.isLeaving && edge.page === leavingPage && edge.below === target) {
                state.snapTo(target)
                edge.end()
            }
            true
        }
        edge.isDone -> {
            state.snapTo(target)
            edge.end()
            true
        }
        else -> false
    }
}

/** Where to settle the transition when a new navigation interrupts an active edge gesture. */
internal fun settledEdgeEntry(edge: EdgeBack): ScreenEntry? =
    if (edge.isLeaving && edge.below != null) edge.below else edge.page

/** The screen that SeekableTransitionState will transition from when animating to [next]. */
internal fun transitionOrigin(
    current: ScreenEntry?,
    target: ScreenEntry?,
    next: ScreenEntry?,
): ScreenEntry? = if (target === next) current else target

private fun moveBetween(
    from: ScreenEntry?,
    to: ScreenEntry?,
    place: (Screen) -> KitPlace,
    pages: Pages,
    calm: Boolean,
): KitMove {
    if (from == null || to == null) return KitMove.None
    val goingBack = from.depth > to.depth
    return kitMove(
        from = place(from.screen),
        to = place(to.screen),
        goingBack = goingBack,
        shares = pages.sharesBetween(
            below = if (goingBack) to else from,
            deeper = if (goingBack) from else to,
            goingBack = goingBack,
        ),
        animate = !calm,
    )
}

/** Z-order for [to] so an exiting page on Pop, Sink, or MeltBack always stays on top of [to]. */
internal fun screenTargetZIndex(from: ScreenEntry?, to: ScreenEntry?, move: KitMove): Float {
    val toDepth = to?.depth?.toFloat() ?: 0f
    val isBackExit = move == KitMove.Sink || move == KitMove.Pop || move == KitMove.MeltBack
    if (isBackExit && from != null && to != null) {
        val belowFrom = from.depth.toFloat() - 1f
        val base = minOf(toDepth, belowFrom)
        return if (to.depth >= from.depth) minOf(base, -1f) else base
    }
    return toDepth
}

@Suppress("LongParameterList")
private fun AnimatedContentTransitionScope<ScreenEntry?>.screenTransform(
    place: (Screen) -> KitPlace,
    pages: Pages,
    edge: EdgeBack,
    calm: Boolean,
    tabShift: Int,
    isRtl: Boolean,
): ContentTransform {
    val from = initialState
    val to = targetState
    if (edge.isOn) {
        val depth = to?.depth?.toFloat() ?: 0f
        return ContentTransform(edgeBackEnter(), ExitTransition.KeepUntilTransitionsFinished, depth, null)
    }
    val move = moveBetween(from, to, place, pages, calm)
    val transform = move.transform(tabShift, isRtl, slideBelow = { !edge.isOn })
    val zIndex = screenTargetZIndex(from, to, move)
    return ContentTransform(transform.targetContentEnter, transform.initialContentExit, zIndex, null)
}

internal fun edgeBackEnter(): EnterTransition = EnterTransition.None

@Composable
private fun EdgeBackHandler(
    navigation: Navigation,
    edge: EdgeBack,
    state: SeekableTransitionState<ScreenEntry?>,
    calm: Boolean,
    isWide: Boolean,
    isTwoPane: Boolean,
) {
    val scope = rememberCoroutineScope()

    fun stay() {
        edge.setReturn(
            scope.launch {
                edge.cancel()
                state.snapTo(navigation.change.to)
                edge.end()
            }
        )
    }

    @Suppress("DEPRECATION")
    PredictiveBackHandler(enabled = navigation.previous != null) { events ->
        val screen = navigation.change.to
        val below = navigation.previous
        // A dialog of a wide window is not a page that the finger can move
        val hasDialog = isWide && listOfNotNull(screen, below).any { it.screen.pane == PaneRole.Dialog }
        val shows = !calm && navigation.isPlainBack && !hasDialog && !isTwoPane
        var started = false
        try {
            events.collect { event ->
                if (shows && screen != null) {
                    if (!started) {
                        started = true
                        edge.start(screen, event, below)
                        // Settle any mid-flight Push/Pop while edge.isOn is already true so below stays at 0
                        if (state.currentState !== screen || state.targetState !== screen) {
                            state.snapTo(screen)
                        }
                        state.seekTo(0f, below)
                    }
                    edge.cancelReturn()
                    edge.move(event)
                }
            }
        } catch (e: CancellationException) {
            if (edge.isOn && !edge.isLeaving) stay()
            throw e
        }
        // Dispatch back first so an intercepted back (e.g., Discard popup) never marks edge as leaving
        if (navigation.change.to === screen) navigation.onBackPressed()
        if (navigation.change.to !== screen) {
            if (edge.page === screen) edge.commit()
        } else if (edge.isOn) {
            // Something else took the step back, so this screen stays
            stay()
        }
    }
}

@Composable
private fun ScreenContainer(
    entry: ScreenEntry?,
    isCurrent: Boolean,
    edge: EdgeBack,
    content: @Composable () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(isCurrent) {
        // Hides the keyboard now and not when the transition ends
        if (!isCurrent && (!edge.isOn || edge.isLeaving)) {
            keyboard?.hide()
            focusManager.clearFocus(force = true)
        }
    }
    // Back must not reach the back handlers of a screen that is not the current one
    val lifecycleOwner = rememberLifecycleOwner(
        maxLifecycle = if (isCurrent) Lifecycle.State.RESUMED else Lifecycle.State.CREATED
    )

    // One place for the content in the composition, with or without the gesture
    val page = remember { movableContentOf { inner: @Composable () -> Unit -> inner() } }
    val boxModifier = (if (isCurrent) Modifier else Modifier.clearAndSetSemantics {}.ignoreTouches())
        .focusProperties { canFocus = isCurrent }
    Box(modifier = boxModifier) {
        val shown: @Composable () -> Unit = {
            page { CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner, content = content) }
        }
        if (edge.isOn && entry === edge.page) EdgePage(edge, shown) else shown()
        if (edge.isOn && entry !== edge.page) EdgeShade(edge)
    }
}

/** A second tap on the row that opened a screen must not navigate again. */
private fun Modifier.ignoreTouches(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
        }
    }
}

private const val NoScreen = -1
private const val NanosPerMilli = 1_000_000L

@Composable
internal fun ScreenContent(
    entry: ScreenEntry?,
    savedStates: SaveableStateHolder,
    stores: ScreenStores,
    navGraph: @Composable (screen: Screen?) -> Unit,
) {
    val activityOwner = LocalViewModelStoreOwner.current
    // The lists of 2.0 keep their viewModels in the activity
    val owner = remember(entry) {
        if (entry != null && (entry.screen.hasOwnStore || activityOwner == null)) {
            ScreenViewModelStoreOwner(activityOwner, stores.of(entry.id))
        } else {
            activityOwner
        }
    }
    savedStates.SaveableStateProvider(entry?.id ?: NoScreen) {
        if (owner == null) {
            navGraph(entry?.screen)
        } else {
            CompositionLocalProvider(LocalViewModelStoreOwner provides owner) { navGraph(entry?.screen) }
        }
    }
}

/**
 * A transaction beside its list and a new one above it are two openings of one class: they must not share a viewModel.
 * ImportScreen uses the viewModel of the onboarding.
 */
private val Screen.hasOwnStore: Boolean
    get() = !isLegacy || (this !is ImportScreen && (pane == PaneRole.Detail || pane == PaneRole.Dialog))

/**
 * Each screen owns its viewModels, so leaving a screen can't destroy those of the next one.
 */
private class ScreenViewModelStoreOwner(
    activityOwner: ViewModelStoreOwner?,
    override val viewModelStore: ViewModelStore,
) : ViewModelStoreOwner, HasDefaultViewModelProviderFactory {
    private val defaults = activityOwner as? HasDefaultViewModelProviderFactory

    override val defaultViewModelProviderFactory: ViewModelProvider.Factory =
        defaults?.defaultViewModelProviderFactory ?: ViewModelProvider.NewInstanceFactory()
    override val defaultViewModelCreationExtras: CreationExtras
        get() = defaults?.defaultViewModelCreationExtras ?: CreationExtras.Empty
}

@Composable
fun navigation(): Navigation {
    return LocalNavigation.current
}

/**
 * Provides a [ViewModel] instance scoped the screen's life.
 * When the user navigates away from the screen all screen scoped
 * viewModels are destroyed.
 * Does not apply for legacy screens.
 */
@Composable
inline fun <reified T : ViewModel> screenScopedViewModel(
    factory: ViewModelProvider.Factory? = null
): T {
    val viewModelStoreOwner = LocalViewModelStoreOwner.current
    requireNotNull(viewModelStoreOwner) { "No ViewModelStoreOwner provided" }
    val viewModelProvider = factory?.let {
        ViewModelProvider(viewModelStoreOwner, it)
    } ?: ViewModelProvider(viewModelStoreOwner)
    return viewModelProvider[T::class.java]
}
