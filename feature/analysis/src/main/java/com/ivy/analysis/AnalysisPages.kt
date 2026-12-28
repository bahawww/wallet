package com.ivy.analysis

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ivy.legacy.data.model.InsightPage
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitMove
import com.ivy.ui.kit.component.Segmented
import com.ivy.ui.kit.transform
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
    val shift = with(LocalDensity.current) { PageShift.roundToPx() } * towardsEnd
    val calm = Kit.calm
    fun next(toLeft: Boolean): InsightPage? =
        InsightPage.entries.getOrNull(page.ordinal + if (toLeft) towardsEnd else -towardsEnd)

    AnimatedContent(
        modifier = modifier
            .fillMaxSize()
            .pageSwipe(canSwipe = { next(it) != null }) { toLeft -> next(toLeft)?.let(onSelect) },
        targetState = page,
        transitionSpec = {
            val move = when {
                calm -> KitMove.None
                targetState > initialState -> KitMove.TabNext
                else -> KitMove.TabPrevious
            }
            move.transform(shift)
        },
        label = "insight"
    ) { shown ->
        Box(Modifier.fillMaxSize()) {
            content(shown) {
                Segmented(
                    items = listOf(
                        stringResource(R.string.k3_common_category),
                        stringResource(R.string.k3_common_trend),
                        stringResource(R.string.k3_common_report),
                    ),
                    selected = shown.ordinal,
                    onSelect = { onSelect(InsightPage.entries[it]) },
                )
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

private val PageShift = 20.dp
private val SwipeWay = 56.dp
private const val SwipeFlatness = 1.6f
