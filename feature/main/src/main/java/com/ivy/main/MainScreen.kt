package com.ivy.main

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ivy.analysis.AnalysisTab
import com.ivy.home.HomeTab
import com.ivy.legacy.data.model.InsightPage
import com.ivy.legacy.data.model.MainTab
import com.ivy.legacy.ivyWalletCtx
import com.ivy.legacy.utils.onScreenStart
import com.ivy.navigation.MainScreen
import com.ivy.settings.MoreTab
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitMove
import com.ivy.ui.kit.transform
import kotlin.math.abs

/** The three tabs. The dock that changes them belongs to [WalletFrame]. */
@ExperimentalFoundationApi
@Composable
fun BoxWithConstraintsScope.MainScreen(screen: MainScreen) {
    val viewModel: MainViewModel = viewModel()
    val ivyContext = ivyWalletCtx()
    val tab = ivyContext.mainTab
    val latestTab by rememberUpdatedState(tab)
    val towardsEnd = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    val slideDistance = with(LocalDensity.current) { TabSlide.roundToPx() } * towardsEnd
    val calm = Kit.calm
    // Each tab keeps its scroll while another one is shown
    val tabs = rememberSaveableStateHolder()

    onScreenStart {
        viewModel.start(screen)
    }

    AnimatedContent(
        modifier = Modifier
            .fillMaxSize()
            .tabSwipe { toLeft ->
                val step = if (toLeft) towardsEnd else -towardsEnd
                MainTab.entries.getOrNull(latestTab.ordinal + step)?.let {
                    // A swipe comes to the part of Insight that is next to where it starts
                    if (it == MainTab.ANALYSIS) {
                        ivyContext.insightPage =
                            if (latestTab == MainTab.HOME) InsightPage.Categories else InsightPage.Report
                    }
                    viewModel.selectTab(it)
                }
            },
        targetState = tab,
        transitionSpec = {
            val move = when {
                calm -> KitMove.None
                targetState > initialState -> KitMove.TabNext
                else -> KitMove.TabPrevious
            }
            move.transform(slideDistance)
        },
        label = "tab"
    ) { shownTab ->
        tabs.SaveableStateProvider(shownTab.name) {
            Box(modifier = Modifier.fillMaxSize()) {
                when (shownTab) {
                    MainTab.HOME -> this@MainScreen.HomeTab()
                    MainTab.ANALYSIS -> this@MainScreen.AnalysisTab()
                    MainTab.MORE -> this@MainScreen.MoreTab()
                }
            }
        }
    }
}

/**
 * A flat swipe of at least 56 that is 1.6 times as wide as it is high. What scrolls sideways inside
 * the page takes the finger first.
 */
@Suppress("ModifierComposed")
private fun Modifier.tabSwipe(onSwipe: (toLeft: Boolean) -> Unit): Modifier = composed {
    val latest by rememberUpdatedState(onSwipe)
    // Where the finger came down: the drag only starts some way from there
    val down = remember { arrayOf(Offset.Zero) }
    pointerInput(Unit) {
        awaitEachGesture {
            down[0] = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial).position
        }
    }.pointerInput(Unit) {
        var last = Offset.Zero
        detectHorizontalDragGestures(
            onDragStart = { last = it },
            onDragEnd = {
                val way = last - down[0]
                if (abs(way.x) >= SwipeWay.toPx() && abs(way.x) >= SwipeFlatness * abs(way.y)) {
                    latest(way.x < 0)
                }
            },
        ) { change, _ ->
            last = change.position
        }
    }
}

private val TabSlide = 20.dp
private val SwipeWay = 56.dp
private const val SwipeFlatness = 1.6f
