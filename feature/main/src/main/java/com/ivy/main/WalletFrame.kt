package com.ivy.main

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ivy.legacy.ivyWalletCtx
import com.ivy.navigation.AccountsScreen
import com.ivy.navigation.MainScreen
import com.ivy.navigation.Navigation
import com.ivy.navigation.Screen
import com.ivy.navigation.TransactionsScreen
import com.ivy.ui.component.LocalStatusBarGround
import com.ivy.ui.motion.backdropSource
import com.ivy.ui.motion.rememberBackdrop
import java.util.UUID
import kotlinx.coroutines.delay

/**
 * All screens of the app with the dock and the add button above them. The two are here and not on the
 * screens, so they stay where they are while the screens below them change.
 */
@Composable
fun BoxScope.WalletFrame(navigation: Navigation, screens: @Composable () -> Unit) {
    val floating = floatingOn(navigation.currentScreen)
    val backdrop = rememberBackdrop()
    val addMenu = remember { AddMenuState() }
    val statusBar = LocalStatusBarGround.current
    LaunchedEffect(floating) { addMenu.expanded = false }
    SideEffect { statusBar?.isCovered = addMenu.expanded }

    Box(
        modifier = Modifier
            .fillMaxSize()
            // A page that comes in on a wide display must not be seen beside the app
            .clipToBounds()
            .backdropSource(backdrop)
            .behindAddMenu(addMenu)
    ) {
        screens()
    }

    // The dock is not needed before the first screen with it, for example during the onboarding
    var needed by remember { mutableStateOf(floating != Floating.Nothing) }
    if (floating != Floating.Nothing) needed = true
    if (!needed) return

    val viewModel: MainViewModel = viewModel()
    val hasTemplates by viewModel.hasTemplates.observeAsState(false)
    // What the next tap needs is made ready after the first screen is done and before it comes
    var idle by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(IdleDelayMillis)
        idle = true
    }
    BottomBar(
        floating = floating,
        tab = ivyWalletCtx().mainTab,
        backdrop = backdrop,
        addMenu = addMenu,
        menuPrepared = idle,
        selectTab = viewModel::selectTab,
        addActions = rememberAddActions(
            navigation = navigation,
            accountId = (floating as? Floating.AddButton)?.accountId,
            categoryId = (floating as? Floating.AddButton)?.categoryId,
            hasTemplates = hasTemplates && floating == Floating.Tabs
        )
    )
}

/** What floats above a screen. */
@Immutable
sealed interface Floating {
    data object Nothing : Floating
    data object Tabs : Floating

    /** Only the add button. What it adds starts in the account or the category of the screen. */
    data class AddButton(val accountId: UUID? = null, val categoryId: UUID? = null) : Floating
}

private fun floatingOn(screen: Screen?): Floating = when (screen) {
    MainScreen -> Floating.Tabs
    AccountsScreen -> Floating.AddButton()
    is TransactionsScreen -> if (screen.accountId != null || screen.categoryId != null) {
        Floating.AddButton(screen.accountId, screen.categoryId)
    } else {
        Floating.Nothing
    }

    else -> Floating.Nothing
}

private const val IdleDelayMillis = 800L
