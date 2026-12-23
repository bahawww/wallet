package com.ivy.navigation

import android.annotation.SuppressLint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner

@SuppressLint("ComposeCompositionLocalUsage")
private val LocalNavigation = compositionLocalOf<Navigation> { error("No LocalNavigation") }

@Composable
fun NavigationRoot(
    navigation: Navigation,
    navGraph: @Composable (screen: Screen?) -> Unit
) {
    CompositionLocalProvider(
        LocalNavigation provides navigation,
    ) {
        val screen = navigation.currentScreen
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
        CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
            navGraph(screen)
        }
    }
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
