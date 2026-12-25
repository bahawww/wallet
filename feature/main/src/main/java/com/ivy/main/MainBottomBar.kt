package com.ivy.main

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ivy.legacy.data.model.MainTab
import com.ivy.ui.motion.Backdrop
import com.ivy.ui.motion.movement

/**
 * The floating tabs with the add button beside them, and the add menu above. On a screen without tabs
 * the add button glides to the end, and it goes down when the screen has no use for it.
 */
@Composable
fun BoxScope.BottomBar(
    floating: Floating,
    tab: MainTab,
    backdrop: Backdrop,
    addMenu: AddMenuState,
    menuPrepared: Boolean,
    selectTab: (MainTab) -> Unit,
    addActions: AddActions,
) {
    val haptic = LocalHapticFeedback.current
    val latestFloating by rememberUpdatedState(floating)
    val hasTabs = floating == Floating.Tabs
    val isThere = floating != Floating.Nothing
    val tabsAlpha = visibility(hasTabs)
    val barAlpha = visibility(isThere)
    // 0 is beside the tabs, 1 is alone at the end
    val alone = remember { Animatable(if (hasTabs) 0f else 1f) }
    LaunchedEffect(hasTabs, isThere) {
        val target = if (hasTabs) 0f else 1f
        when {
            // It goes down from where it is
            !isThere -> Unit
            barAlpha.value == 0f -> alone.snapTo(target)
            else -> alone.animateTo(target, movement())
        }
    }

    AddMenu(state = addMenu, actions = addActions, prepared = menuPrepared && isThere)
    Layout(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .graphicsLayer {
                alpha = barAlpha.value
                translationY = (1f - barAlpha.value) * HiddenBelow.toPx()
                // An offscreen layer would cut off the shadows while the bar fades
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            .placedOnlyIf { barAlpha.value > 0f }
            .navigationBarsPadding()
            .padding(bottom = AddMargin),
        contents = listOf(
            {
                Box(
                    Modifier
                        .graphicsLayer {
                            alpha = tabsAlpha.value
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                        }
                        .placedOnlyIf { tabsAlpha.value > 0f }
                ) {
                    DockTabs(
                        selected = tab,
                        backdrop = backdrop,
                        onSelect = {
                            addMenu.expanded = false
                            if (it != tab && latestFloating == Floating.Tabs) {
                                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                selectTab(it)
                            }
                        }
                    )
                }
            },
            { AddButton(state = addMenu, actions = addActions, enabled = isThere) }
        )
    ) { (dockBox, addBox), constraints ->
        val gap = DockGap.roundToPx()
        val add = addBox.single().measure(Constraints())
        val room = constraints.maxWidth - 2 * DockSideMargin.roundToPx() - gap - add.width
        val dock = dockBox.single().measure(Constraints(maxWidth = room.coerceAtLeast(0)))
        val start = (constraints.maxWidth - dock.width - gap - add.width) / 2
        val height = maxOf(dock.height, add.height)
        layout(constraints.maxWidth, height) {
            dock.placeRelative(start, (height - dock.height) / 2)
            val beside = start + dock.width + gap
            val end = constraints.maxWidth - AddEndMargin.roundToPx() - add.width
            val towardsEnd = if (layoutDirection == LayoutDirection.Rtl) -1 else 1
            add.placeRelativeWithLayer(beside, (height - add.height) / 2) {
                translationX = alone.value * (end - beside) * towardsEnd
            }
        }
    }
}

@Composable
private fun visibility(visible: Boolean): State<Float> = animateFloatAsState(
    targetValue = if (visible) 1f else 0f,
    animationSpec = tween(FadeMillis),
    label = "bottom bar"
)

/** What is not placed is measured, but it is not drawn, touched or read by a screen reader. */
internal fun Modifier.placedOnlyIf(shown: () -> Boolean): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, placeable.height) { if (shown()) placeable.place(0, 0) }
}

private const val FadeMillis = 220
private val HiddenBelow = 40.dp
private val DockSideMargin = 12.dp
private val DockGap = 8.dp
private val AddEndMargin = 20.dp
