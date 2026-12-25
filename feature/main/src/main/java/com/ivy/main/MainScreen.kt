package com.ivy.main

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ivy.analysis.AnalysisTab
import com.ivy.home.HomeTab
import com.ivy.legacy.data.model.MainTab
import com.ivy.legacy.ivyWalletCtx
import com.ivy.legacy.utils.horizontalSwipeListener
import com.ivy.legacy.utils.onScreenStart
import com.ivy.legacy.utils.rememberSwipeListenerState
import com.ivy.navigation.MainScreen
import com.ivy.settings.MoreTab
import com.ivy.ui.motion.movement

/** The three tabs. The dock that changes them belongs to [WalletFrame]. */
@ExperimentalFoundationApi
@Composable
fun BoxWithConstraintsScope.MainScreen(screen: MainScreen) {
    val viewModel: MainViewModel = viewModel()
    val tab = ivyWalletCtx().mainTab
    val latestTab by rememberUpdatedState(tab)
    val slideDistance = with(LocalDensity.current) { TabSlide.roundToPx() }
    val towardsEnd = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1

    onScreenStart {
        viewModel.start(screen)
    }

    val swipeBy = { offset: Int ->
        MainTab.entries.getOrNull(latestTab.ordinal + offset)?.let(viewModel::selectTab)
        Unit
    }
    AnimatedContent(
        modifier = Modifier
            .fillMaxSize()
            .horizontalSwipeListener(
                sensitivity = SwipeSensitivity,
                state = rememberSwipeListenerState(),
                onSwipeLeft = { swipeBy(towardsEnd) },
                onSwipeRight = { swipeBy(-towardsEnd) }
            ),
        targetState = tab,
        transitionSpec = {
            val from = (if (targetState > initialState) 1 else -1) * towardsEnd * slideDistance
            ContentTransform(
                targetContentEnter = fadeIn(movement(TabMillis, TabDelayMillis)) +
                    slideInHorizontally(movement(TabMillis, TabDelayMillis)) { from },
                // Gone before the new one can be read, so two titles are never mixed
                initialContentExit = fadeOut(tween(TabFadeOutMillis)) +
                    slideOutHorizontally(tween(TabFadeOutMillis)) { -from },
                sizeTransform = null
            )
        },
        label = "tab"
    ) { shownTab ->
        Box(modifier = Modifier.fillMaxSize()) {
            when (shownTab) {
                MainTab.HOME -> this@MainScreen.HomeTab()
                MainTab.ANALYSIS -> this@MainScreen.AnalysisTab()
                MainTab.MORE -> this@MainScreen.MoreTab()
            }
        }
    }
}

private const val SwipeSensitivity = 150
private const val TabMillis = 320
private const val TabDelayMillis = 40
private const val TabFadeOutMillis = 110
private val TabSlide = 20.dp
