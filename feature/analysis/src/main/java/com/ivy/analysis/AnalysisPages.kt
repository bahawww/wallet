package com.ivy.analysis

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ivy.legacy.data.model.InsightPage
import com.ivy.ui.R
import com.ivy.ui.kit.InsightEnter
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitTime
import com.ivy.ui.kit.LocalInsightEnter
import com.ivy.ui.kit.component.Segmented
import com.ivy.ui.kit.kitTween
import kotlin.math.abs

/**
 * The three parts of Insight. Each page draws [content]'s choice between them as its first row, comes
 * from the side of its place in the choice, and starts at its top. A swipe goes to the part next to
 * this one; at the two ends it is left to the tabs.
 */
@Composable
internal fun AnalysisPages(
    page: InsightPage,
    onSelect: (InsightPage) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (InsightPage, pages: @Composable () -> Unit) -> Unit,
) {
    val towardsEnd = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    val calm = Kit.calm
    fun next(toLeft: Boolean): InsightPage? =
        InsightPage.entries.getOrNull(page.ordinal + if (toLeft) towardsEnd else -towardsEnd)

    val marker = animateFloatAsState(
        targetValue = page.ordinal.toFloat(),
        animationSpec = kitTween(KitTime.Thumb),
        label = "marker",
    )
    var opened by remember { mutableStateOf(false) }
    val enter = remember(page, calm) { Animatable(if (!opened || calm) 1f else 0f) }
    var previous by remember { mutableStateOf(page) }
    var fromEnd by remember { mutableStateOf(true) }
    if (page != previous) {
        fromEnd = page.ordinal > previous.ordinal
        previous = page
    }
    SideEffect { opened = true }
    LaunchedEffect(enter) {
        enter.animateTo(1f, kitTween(KitTime.TabIn))
    }

    Box(
        modifier
            .fillMaxSize()
            .pageSwipe(canSwipe = { next(it) != null }) { toLeft -> next(toLeft)?.let(onSelect) },
    ) {
        CompositionLocalProvider(
            LocalInsightEnter provides InsightEnter(enter.asState(), fromEnd),
        ) {
            key(page) {
                content(page) {
                    Segmented(
                        items = listOf(
                            stringResource(R.string.k3_common_category),
                            stringResource(R.string.k3_common_trend),
                            stringResource(R.string.k3_common_report),
                        ),
                        selected = page.ordinal,
                        onSelect = { onSelect(InsightPage.entries[it]) },
                        marker = marker,
                    )
                }
            }
        }
    }
}

/**
 * A flat swipe of at least 56 that is 1.6 times as wide as it is high. It takes the finger only where
 * [canSwipe]; what scrolls sideways inside the page takes it first.
 */
@Suppress("ModifierComposed")
private fun Modifier.pageSwipe(
    canSwipe: (toLeft: Boolean) -> Boolean,
    onSwipe: (toLeft: Boolean) -> Unit,
): Modifier = composed {
    val can by rememberUpdatedState(canSwipe)
    val latest by rememberUpdatedState(onSwipe)
    pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val start = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
                if (can(over < 0)) change.consume()
            } ?: return@awaitEachGesture
            var last = start.position
            val isLifted = horizontalDrag(start.id) {
                last = it.position
                it.consume()
            }
            val way = last - down.position
            val isFlat = abs(way.x) >= SwipeWay.toPx() && abs(way.x) >= SwipeFlatness * abs(way.y)
            if (isLifted && isFlat) latest(way.x < 0)
        }
    }
}

private val SwipeWay = 56.dp
private const val SwipeFlatness = 1.6f
