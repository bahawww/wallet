package com.ivy.navigation

import android.annotation.SuppressLint
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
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
import com.ivy.ui.motion.ContainerStiffness
import com.ivy.ui.motion.LocalOpenedContainer
import com.ivy.ui.motion.LocalScreenVisibilityScope
import com.ivy.ui.motion.LocalSharedTransitionScope
import com.ivy.ui.motion.isScreenCurrent
import com.ivy.ui.motion.screenContainer

@SuppressLint("ComposeCompositionLocalUsage")
private val LocalNavigation = compositionLocalOf<Navigation> { error("No LocalNavigation") }

/**
 * Shows the current screen. A screen opened from a row or a button that has the same
 * [Screen.containerKey] grows out of it. When there is no such row on the display it fades in, and
 * a screen without a key slides in. The screen below stays in place and opaque until it is covered,
 * so nothing shows through.
 */
@Composable
fun NavigationRoot(
    navigation: Navigation,
    navGraph: @Composable (screen: Screen?) -> Unit
) {
    CompositionLocalProvider(LocalNavigation provides navigation) {
        SharedTransitionLayout {
            AnimatedContent(
                targetState = navigation.change.to,
                transitionSpec = {
                    ContentTransform(
                        targetContentEnter = EnterTransition.None,
                        initialContentExit = ExitTransition.KeepUntilTransitionsFinished,
                        targetContentZIndex = targetState.zIndex,
                        sizeTransform = null
                    )
                },
                label = "screen"
            ) { entry ->
                // Not for the rows on the opened screen itself, one of them can have the same key
                val openedContainer: () -> String? = remember(navigation, entry) {
                    {
                        navigation.change.upper?.takeIf { it != entry }?.screen?.containerKey
                    }
                }
                CompositionLocalProvider(
                    LocalOpenedContainer provides openedContainer,
                    LocalSharedTransitionScope provides this@SharedTransitionLayout,
                    LocalScreenVisibilityScope provides this@AnimatedContent,
                ) {
                    ScreenContainer(
                        entry = entry,
                        moving = navigation.change.isMoving(entry)
                    ) {
                        ScreenViewModels(entry?.screen) { navGraph(entry?.screen) }
                    }
                }
            }
        }
    }
}

private val ScreenEntry?.zIndex: Float
    get() = this?.depth?.toFloat() ?: 0f

@Composable
private fun ScreenContainer(
    entry: ScreenEntry?,
    moving: Boolean,
    content: @Composable () -> Unit
) {
    val transition = checkNotNull(LocalScreenVisibilityScope.current).transition
    val leaving = !isScreenCurrent()
    val shown = transition.animateFloat(
        transitionSpec = { ScreenSpring },
        label = "shown"
    ) { state ->
        if (moving && state != EnterExitState.Visible) 0f else 1f
    }
    val shape = remember(shown) { ScreenShape(shown) }
    val container = entry?.screen?.containerKey?.let { key ->
        checkNotNull(LocalSharedTransitionScope.current).rememberSharedContentState(key)
    }

    val focusManager = LocalFocusManager.current
    LaunchedEffect(leaving) {
        // Hides the keyboard now and not when the transition ends
        if (leaving) focusManager.clearFocus()
    }
    // Back must not reach the back handlers of a screen that is on its way out
    val lifecycleOwner = rememberLifecycleOwner(
        maxLifecycle = if (leaving) Lifecycle.State.CREATED else Lifecycle.State.RESUMED
    )

    val slideFrom = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    Box(
        modifier = Modifier
            .graphicsLayer {
                // The screen below is opaque at once, also when it was still on its way in
                if (!moving || container?.isMatchFound == true) return@graphicsLayer
                val hidden = 1f - shown.value
                if (container == null) {
                    // Opaque and from the edge, so the texts of two screens never overlap
                    translationX = hidden * size.width * slideFrom
                } else {
                    alpha = ((shown.value - FadeStart) / (FadeEnd - FadeStart)).coerceIn(0f, 1f)
                    scaleX = 1f - hidden * ScalePart
                    scaleY = scaleX
                }
            }
            .screenContainer(
                state = container,
                shape = shape,
                moving = moving,
                zIndex = entry.zIndex
            )
            .then(
                when {
                    !leaving -> Modifier
                    moving -> Modifier.clearAndSetSemantics {}.letTouchesThrough()
                    else -> Modifier.clearAndSetSemantics {}.ignoreTouches()
                }
            )
    ) {
        CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner, content = content)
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

/**
 * The screen below can be used while this one goes away. A sibling above always takes the touches,
 * so the content moves off the display and is drawn back in its place.
 */
private fun Modifier.letTouchesThrough(): Modifier = this
    .drawWithContent {
        translate(top = size.height * 2) { this@drawWithContent.drawContent() }
    }
    .graphicsLayer { translationY = -size.height * 2 }

/** Reads the progress while drawing, so the screen does not recompose on every frame. */
@Suppress("UnnecessaryPassThroughClass")
private class ScreenShape(private val shown: State<Float>) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline = RoundedCornerShape(ContainerCorner * (1f - shown.value))
        .createOutline(size, layoutDirection, density)
}

private const val ScalePart = 0.08f

// The part of the movement with both screens visible is short, because their texts overlap
private const val FadeStart = 0.1f
private const val FadeEnd = 0.4f
private val ContainerCorner = 28.dp

// The same movement as ContainerTransform, so that the corners and the bounds arrive together
private val ScreenSpring = spring(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = ContainerStiffness,
    visibilityThreshold = 0.001f
)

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
