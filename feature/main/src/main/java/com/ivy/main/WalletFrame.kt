package com.ivy.main

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.data.model.MainTab
import com.ivy.legacy.ivyWalletCtx
import com.ivy.navigation.MainScreen
import com.ivy.navigation.Navigation
import com.ivy.navigation.PaneSide
import com.ivy.navigation.Screen
import com.ivy.ui.component.LocalStatusBarGround // kit-ok: 2.0 screens paint the status bar, the menu covers it
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.frame.KitLayout
import com.ivy.ui.kit.frame.LocalKitFold
import com.ivy.ui.kit.frame.kitBook
import com.ivy.ui.kit.frame.kitFoldLayout
import com.ivy.ui.kit.frame.rememberKitFold
import com.ivy.ui.kit.KitPlace
import com.ivy.ui.kit.benda.CoinPile
import com.ivy.ui.kit.benda.preloadGrain
import com.ivy.ui.kit.frame.KitAdd
import com.ivy.ui.kit.frame.KitFloating
import com.ivy.ui.kit.frame.KitTab
import com.ivy.ui.kit.frame.KitWindow
import com.ivy.ui.kit.frame.rememberKitWindowState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * All screens of the app in the window of 3.0: the dock and the add button are here and not on the
 * screens, so they stay where they are while the screens below them change.
 */
@Composable
fun BoxScope.WalletFrame(navigation: Navigation, screens: @Composable () -> Unit) {
    val viewModel: WalletFrameViewModel = viewModel()
    val hidesAmounts by viewModel.hidesAmounts.collectAsState()
    val hidesIncome by viewModel.hidesIncome.collectAsState()
    val isCalculatorOrder by viewModel.isCalculatorOrder.collectAsState()
    val ivyContext = ivyWalletCtx()
    val screen = navigation.currentScreen
    val tab = ivyContext.mainTab
    val fold = rememberKitFold()
    val layout = kitFoldLayout(Kit.window.size, fold)
    val isWide = layout != KitLayout.Phone && kitBook(Kit.window.size, fold)?.usesDock != true
    val floatingScreen = navigation.backTarget ?: screen
    val floating = if (isWide) {
        floatingOnRail(navigation.stack, tab, twoPane = layout == KitLayout.TwoPane)
    } else {
        floatingOn(floatingScreen, tab)
    }
    val actions = rememberAddActions(
        navigation = navigation,
        accountId = floating.accountId,
        categoryId = floating.categoryId,
        hasTemplates = viewModel.hasTemplates
    )
    val state = rememberKitWindowState()
    val statusBar = LocalStatusBarGround.current

    // What was open on the page before is closed, and what it can have changed is read again
    LaunchedEffect(screen, tab) {
        state.isMenuOpen = false
        state.overlay.onPage()
        viewModel.read()
    }
    SideEffect { statusBar?.isCovered = state.isMenuOpen }

    // Drawn once before the first wallet and the first jar need them
    val density = LocalDensity.current.density
    LaunchedEffect(density) {
        withContext(Dispatchers.Default) {
            preloadGrain(density)
            CoinPile.warm()
        }
    }

    CompositionLocalProvider(LocalKitFold provides fold) {
    KitWindow(
        floating = KitFloating(
            dock = floating.dock,
            tab = floating.tab,
            hasTemplates = viewModel.hasTemplates,
            onTab = {
                navigation.touchSide = PaneSide.Left
                navigation.openTab(ivyContext, it)
            },
            onAdd = {
                navigation.touchSide = PaneSide.Left
                floating.add?.let(navigation::navigateTo)
            },
            onAddMenu = {
                navigation.touchSide = PaneSide.Left
                actions.run(it)
            },
            addLabel = floating.addLabel?.let { stringResource(it) },
        ),
        // A page that comes in on a wide display must not be seen beside the app
        modifier = Modifier.clipToBounds(),
        state = state,
        hideAmounts = hidesAmounts,
        hideIncome = hidesIncome,
        baseCurrency = viewModel.baseCurrency,
        isCalculatorOrder = isCalculatorOrder,
        page = screens,
    )
    }
}

/** For NavigationRoot: where a screen is, so that it moves the right way. */
fun kitPlace(screen: Screen, ivyContext: IvyWalletCtx): KitPlace =
    placeOn(screen, ivyContext.mainTab, ivyContext.insightPage)

/** The dock: the root of the tab, with nothing left to go back to. */
private fun Navigation.openTab(ivyContext: IvyWalletCtx, tab: KitTab) {
    ivyContext.selectMainTab(
        when (tab) {
            KitTab.Home -> MainTab.HOME
            KitTab.Insight -> MainTab.ANALYSIS
            KitTab.More -> MainTab.MORE
        }
    )
    if (currentScreen != MainScreen) backTo(MainScreen) { it != MainScreen }
}

private fun AddActions.run(add: KitAdd): Unit = when (add) {
    KitAdd.Expense -> expense()
    KitAdd.Income -> income()
    KitAdd.Transfer -> transfer()
    KitAdd.Subscription -> plannedPayment()
    KitAdd.Template -> fromTemplate?.invoke() ?: Unit
}
