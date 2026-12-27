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
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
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
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitMove
import com.ivy.ui.kit.KitPlace
import com.ivy.ui.kit.KitRoot
import com.ivy.ui.kit.doubleTapGuard
import com.ivy.ui.kit.frame.KitFly
import com.ivy.ui.kit.frame.KitFlyPage
import com.ivy.ui.kit.frame.LocalKitFly
import com.ivy.ui.kit.kitMove
import com.ivy.ui.kit.transform
import com.ivy.ui.motion.LocalScreenVisibilityScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@SuppressLint("ComposeCompositionLocalUsage")
private val LocalNavigation = compositionLocalOf<Navigation> { error("No LocalNavigation") }

/** Where a screen is, for [kitMove]. Only feature/main knows the tab, so this is for previews. */
private fun placeOf(screen: Screen): KitPlace =
    KitPlace(root = KitRoot.Home.takeIf { screen == MainScreen }, dockTab = 0, rises = screen.rises)

/** What NavigationRoot remembers of the screens for the movement between them. */
private class Pages {
    private val flying = HashMap<Int, KitFlyPage>()

    /** By the id of the deeper screen: something flew to it, so it flies back too. */
    private val shares = HashMap<Int, Boolean>()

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
    val state = remember { SeekableTransitionState(change.to) }
    val calm = Kit.calm
    val tabShift = with(LocalDensity.current) { 20.dp.roundToPx() }
    var changedAt by remember { mutableLongStateOf(Long.MIN_VALUE) }

    fun sweep() {
        stores.sweep(navigation.openIds()).forEach {
            savedStates.removeState(it)
            pages.remove(it)
        }
    }

    LaunchedEffect(change) {
        changedAt = SystemClock.uptimeMillis()
        if (edge.isDone) {
            state.snapTo(change.to)
            edge.end()
        } else {
            // A step that came while the finger was still on the way
            if (edge.isOn) edge.end()
            state.animateTo(change.to) // kit-ok: each move takes its own time and curve from kitMove
        }
        sweep()
    }

    // Before the screens, so that their own back handlers come first
    if (LocalOnBackPressedDispatcherOwner.current != null) {
        EdgeBackHandler(navigation, edge, state, calm)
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
            transition.AnimatedContent(
                transitionSpec = { screenTransform(place, pages, edge, calm, tabShift) }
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
                val fly = remember(this, page) { KitFly(this@SharedTransitionLayout, this, page) }
                CompositionLocalProvider(
                    LocalScreenVisibilityScope provides this,
                    // Under the finger the objects stay on their pages
                    LocalKitFly provides fly.takeUnless { edge.isOn },
                ) {
                    ScreenContainer(entry = entry, isCurrent = entry === navigation.change.to, edge = edge) {
                        ScreenContent(entry, savedStates, stores, navGraph)
                    }
                }
            }
        }
    }
}

private fun AnimatedContentTransitionScope<ScreenEntry?>.screenTransform(
    place: (Screen) -> KitPlace,
    pages: Pages,
    edge: EdgeBack,
    calm: Boolean,
    tabShift: Int,
): ContentTransform {
    val from = initialState
    val to = targetState
    // A deeper screen is drawn above the others
    val depth = to?.depth?.toFloat() ?: 0f
    if (edge.isOn) {
        return ContentTransform(EnterTransition.None, ExitTransition.KeepUntilTransitionsFinished, depth, null)
    }
    val goingBack = from != null && to != null && from.depth > to.depth
    val move = if (from == null || to == null) {
        KitMove.None
    } else {
        kitMove(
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
    val transform = move.transform(tabShift)
    return ContentTransform(transform.targetContentEnter, transform.initialContentExit, depth, null)
}

@Composable
private fun EdgeBackHandler(
    navigation: Navigation,
    edge: EdgeBack,
    state: SeekableTransitionState<ScreenEntry?>,
    calm: Boolean,
) {
    val scope = rememberCoroutineScope()
    val returning = remember { arrayOfNulls<Job>(1) }

    fun stay() {
        returning[0] = scope.launch {
            edge.cancel()
            state.snapTo(navigation.change.to)
            edge.end()
        }
    }

    @Suppress("DEPRECATION")
    PredictiveBackHandler(enabled = navigation.previous != null) { events ->
        val screen = navigation.change.to
        val below = navigation.previous
        val shows = !calm && navigation.isPlainBack
        try {
            events.collect { event ->
                if (shows && screen != null) {
                    if (edge.page !== screen) {
                        returning[0]?.cancel()
                        edge.start(screen, event)
                        state.seekTo(0f, below)
                    }
                    returning[0]?.cancel()
                    edge.move(event)
                }
            }
        } catch (e: CancellationException) {
            if (edge.isOn) stay()
            throw e
        }
        if (edge.isOn) edge.leave()
        navigation.onBackPressed()
        // Something else took the step back, so this screen stays
        if (edge.isOn && navigation.change.to === screen) stay()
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
    LaunchedEffect(isCurrent) {
        // Hides the keyboard now and not when the transition ends
        if (!isCurrent && !edge.isOn) focusManager.clearFocus()
    }
    // Back must not reach the back handlers of a screen that is not the current one
    val lifecycleOwner = rememberLifecycleOwner(
        maxLifecycle = if (isCurrent) Lifecycle.State.RESUMED else Lifecycle.State.CREATED
    )

    // One place for the content in the composition, with or without the gesture
    val page = remember { movableContentOf { inner: @Composable () -> Unit -> inner() } }
    Box(modifier = if (isCurrent) Modifier else Modifier.clearAndSetSemantics {}.ignoreTouches()) {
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

@Composable
private fun ScreenContent(
    entry: ScreenEntry?,
    savedStates: SaveableStateHolder,
    stores: ScreenStores,
    navGraph: @Composable (screen: Screen?) -> Unit,
) {
    val activityOwner = LocalViewModelStoreOwner.current
    // Legacy screens keep their viewModels in the activity
    val owner = remember(entry) {
        if (entry != null && (!entry.screen.isLegacy || activityOwner == null)) {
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
