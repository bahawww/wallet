@file:Suppress("CompositionLocalAllowlist")

package com.ivy.ui.kit

import androidx.compose.runtime.State
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** Progress and side of the Insight page that is coming in. Null means the page is already in place. */
class InsightEnter(
    val progress: State<Float>,
    /** True when the new page is the one on the end side of the old page. */
    val fromEnd: Boolean,
)

val LocalInsightEnter = staticCompositionLocalOf<InsightEnter?> { null }

private val InsightShift = 20.dp

/** Slides this content 20 dp into place while it appears. Does nothing outside an Insight page change. */
fun Modifier.insightEnter(): Modifier = composed {
    val enter = LocalInsightEnter.current ?: return@composed this
    val towardsEnd = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    val sign = if (enter.fromEnd) towardsEnd else -towardsEnd
    val shift = with(LocalDensity.current) { InsightShift.toPx() }
    // A see-through layer cuts what is drawn outside of it: shadows, the sheets below, the row of chips
    kitShadowLayer(ShadowLayerRoom) {
        val progress = enter.progress.value
        alpha = progress
        translationX = sign * (1f - progress) * shift
    }
}
