package com.ivy.navigation

import android.annotation.SuppressLint
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.LayoutDirection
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
import com.ivy.ui.motion.LocalScreenVisibilityScope
import com.ivy.ui.motion.PageMillis
import com.ivy.ui.motion.isScreenCurrent
import com.ivy.ui.motion.movement

@SuppressLint("ComposeCompositionLocalUsage")
private val LocalNavigation = compositionLocalOf<Navigation> { error("No LocalNavigation") }

/**
 * Shows the current screen. A page comes in from the end of the display, while the one below it moves
 * back a little and gets darker. A screen that [rises][Screen.rises] comes from the bottom instead.
 * Going back is the same movement in reverse, and the screen below is as it was left.
 */
@Composable
fun NavigationRoot(
    navigation: Navigation,
    navGraph: @Composable (screen: Screen?) -> Unit
) {
    val savedStates = rememberSaveableStateHolder()
    CompositionLocalProvider(LocalNavigation provides navigation) {
        AnimatedContent(
            targetState = navigation.change.to,
            transitionSpec = {
                ContentTransform(
                    targetContentEnter = EnterTransition.None,
                    initialContentExit = ExitTransition.KeepUntilTransitionsFinished,
                    targetContentZIndex = targetState?.depth?.toFloat() ?: 0f,
                    sizeTransform = null
                )
            },
            label = "screen"
        ) { entry ->
            DisposableEffect(entry) {
                onDispose {
                    if (entry != null && !navigation.isOpen(entry)) savedStates.removeState(entry.id)
                }
            }
            CompositionLocalProvider(LocalScreenVisibilityScope provides this) {
                ScreenContainer(entry = entry, change = navigation.change) {
                    savedStates.SaveableStateProvider(entry?.id ?: NoScreen) {
                        ScreenViewModels(entry?.screen) { navGraph(entry?.screen) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScreenContainer(
    entry: ScreenEntry?,
    change: ScreenChange,
    content: @Composable () -> Unit
) {
    val transition = checkNotNull(LocalScreenVisibilityScope.current).transition
    val leaving = !isScreenCurrent()
    val away = change.awayPlaceOf(entry)
    val sinks = change.from?.screen?.rises == true && change.upper == change.from
    val place = transition.animateFloat(
        transitionSpec = { movement(if (sinks) SinkMillis else PageMillis) },
        label = "place"
    ) { state ->
        if (state == EnterExitState.Visible) InPlace else away
    }
    val covering = remember { CoveringScreen() }
    // An older screen that is still on its way out goes on below the one that covered it
    if (entry == change.from || entry == change.to) covering.rises = change.upper?.screen?.rises == true

    val focusManager = LocalFocusManager.current
    LaunchedEffect(leaving) {
        // Hides the keyboard now and not when the transition ends
        if (leaving) focusManager.clearFocus()
    }
    // Back must not reach the back handlers of a screen that is on its way out
    val lifecycleOwner = rememberLifecycleOwner(
        maxLifecycle = if (leaving) Lifecycle.State.CREATED else Lifecycle.State.RESUMED
    )

    val towardsEnd = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    Box(
        // Only the layer moves, so nothing on the screen is measured or drawn again
        modifier = Modifier
            .graphicsLayer {
                val shift = place.value
                when {
                    shift > 0f && entry?.screen?.rises == true -> translationY = shift * size.height
                    shift > 0f -> translationX = shift * size.width * towardsEnd
                    !covering.rises -> translationX = shift * CoveredShift * size.width * towardsEnd
                }
            }
            .then(
                if (leaving) Modifier.clearAndSetSemantics {}.ignoreTouches() else Modifier
            )
    ) {
        CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner, content = content)
        Spacer(
            Modifier
                .matchParentSize()
                .graphicsLayer { alpha = (-place.value).coerceIn(0f, 1f) }
                .background(CoveredShade)
        )
    }
}

/** Set before the layer of the screen reads it, so it needs no state. */
private class CoveringScreen {
    var rises = false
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
private const val SinkMillis = 360

// How far a covered screen moves back, as a part of its width
private const val CoveredShift = 0.24f
private val CoveredShade = Color(0x210A0E18)

@Composable
private fun ScreenViewModels(screen: Screen?, content: @Composable () -> Unit) {
    // Null in previews and screenshot tests, which have no activity
    val activityOwner = LocalViewModelStoreOwner.current
    // Legacy screens keep their viewModels in the activity
    val owner = remember(screen) {
        if (screen?.isLegacy == false || activityOwner == null) {
            ScreenViewModelStoreOwner(activityOwner)
        } else {
            activityOwner
        }
    }
    DisposableEffect(owner) {
        onDispose { (owner as? ScreenViewModelStoreOwner)?.viewModelStore?.clear() }
    }
    CompositionLocalProvider(LocalViewModelStoreOwner provides owner, content = content)
}

/**
 * Each screen owns its viewModels, so leaving a screen can't destroy those of the next one.
 */
private class ScreenViewModelStoreOwner(
    activityOwner: ViewModelStoreOwner?
) : ViewModelStoreOwner, HasDefaultViewModelProviderFactory {
    private val defaults = activityOwner as? HasDefaultViewModelProviderFactory

    override val viewModelStore = ViewModelStore()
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
