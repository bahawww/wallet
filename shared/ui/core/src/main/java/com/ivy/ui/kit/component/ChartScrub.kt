package com.ivy.ui.kit.component

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.ivy.ui.kit.KitHaptic
import com.ivy.ui.kit.kitHaptic
import kotlin.math.abs
import kotlin.math.roundToInt

private val Across = 6.dp
private val Down = 8.dp

/** [index] = the point that is read, -1 = none. It stays after the finger is up. While it is >= 0 the page does not swipe to the next tab. */
@Stable
class ChartScrubState internal constructor(index: Int) {
    var index: Int by mutableIntStateOf(index)

    /** True while a finger is on the chart. */
    var isFingerDown: Boolean by mutableStateOf(false)
        internal set

    /** The finger that is on the chart: it is not a touch beside it. */
    internal var onChart: PointerId? = null
}

@Composable
fun rememberChartScrub(index: Int = -1): ChartScrubState = remember { ChartScrubState(index) }

/**
 * On the chart. [indexAt] = `{ x, width -> sheet.indexAt(x, width) }`, [read] = what TalkBack says for a point: "14 Des, 2.150.000".
 * The page puts [chartScrubEnd] on its root: a touch outside the chart sets the index back to -1.
 */
@Suppress("CyclomaticComplexMethod", "LoopWithTooManyJumpStatements")
fun Modifier.chartScrub(
    state: ChartScrubState,
    points: Int,
    indexAt: (fraction: Float, widthDp: Float) -> Int,
    read: (Int) -> String,
): Modifier = composed {
    val view = LocalView.current
    val count by rememberUpdatedState(points)
    val find by rememberUpdatedState(indexAt)
    fun show(index: Int) {
        val point = index.coerceIn(0, (count - 1).coerceAtLeast(0))
        if (count > 0 && point != state.index) {
            state.index = point
            view.kitHaptic(KitHaptic.Tick)
        }
    }
    semantics {
        if (points > 0) {
            val last = (points - 1).toFloat()
            val current = if (state.index < 0) last else state.index.toFloat()
            progressBarRangeInfo = ProgressBarRangeInfo(current, 0f..last, (points - 2).coerceAtLeast(0))
            if (state.index in 0 until points) stateDescription = read(state.index)
            setProgress {
                show(it.roundToInt())
                true
            }
        }
    }.pointerInput(state) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            state.onChart = down.id
            state.isFingerDown = true
            fun readAt(x: Float) = show(find((x / size.width).coerceIn(0f, 1f), size.width.toDp().value))
            var isReading = false
            var hasMoved = false
            try {
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    if (change.changedToUpIgnoreConsumed()) {
                        // A tap reads where it is
                        if (!isReading && !hasMoved && !change.isConsumed) readAt(change.position.x)
                        break
                    }
                    val moved = change.position - down.position
                    if (!isReading) {
                        // The page scrolls
                        if (change.isConsumed || abs(moved.y) > Down.toPx() && abs(moved.y) > abs(moved.x)) break
                        hasMoved = moved.getDistance() > viewConfiguration.touchSlop
                        isReading = abs(moved.x) >= Across.toPx()
                    }
                    if (isReading) {
                        readAt(change.position.x)
                        change.consume()
                    }
                }
            } finally {
                state.isFingerDown = false
            }
        }
    }
}

@Suppress("LoopWithTooManyJumpStatements")
fun Modifier.chartScrubEnd(state: ChartScrubState): Modifier = pointerInput(state) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        if (state.index < 0 || state.onChart == down.id) return@awaitEachGesture
        state.index = -1
        // This drag does not swipe to the next tab
        while (true) {
            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) break
            val step = change.positionChange()
            if (abs(step.x) > abs(step.y)) change.consume()
        }
    }
}
