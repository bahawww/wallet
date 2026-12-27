package com.ivy.ui.kit.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

/** [index] = the point that is read, -1 = none. It stays after the finger is up. While it is >= 0 the page does not swipe to the next tab. */
@Stable
class ChartScrubState internal constructor(index: Int) {
    var index: Int by mutableIntStateOf(index)
}

@Composable
fun rememberChartScrub(index: Int = -1): ChartScrubState = remember { ChartScrubState(index) }

/**
 * On the chart. [indexAt] = `{ x, width -> sheet.indexAt(x, width) }`, [read] = what TalkBack says for a point: "14 Des, 2.150.000".
 * The page puts [chartScrubEnd] on its root: a touch outside the chart sets the index back to -1.
 */
fun Modifier.chartScrub(
    state: ChartScrubState,
    points: Int,
    indexAt: (fraction: Float, widthDp: Float) -> Int,
    read: (Int) -> String,
): Modifier = TODO("03 ChartScrub")

fun Modifier.chartScrubEnd(state: ChartScrubState): Modifier = TODO("03 ChartScrub")
