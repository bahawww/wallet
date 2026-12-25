package com.ivy.home

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

/**
 * How far the blue panel is scrolled under the bar. The panel is the first item of the list. What
 * changes with every pixel is only for drawing, and the rest changes at one place of the scroll.
 */
@Stable
internal class PanelScroll(
    private val list: LazyListState,
    private val density: Density,
    private val statusBar: WindowInsets,
) {
    /** From the top of the display to the end of the panel, in pixels. 0 before the first layout. */
    var panelHeight by mutableIntStateOf(0)

    /** Of the label and the big number, in pixels. */
    var headerHeight by mutableIntStateOf(0)

    /** Until then the place of the panel is a guess, so what depends on it must not be animated. */
    val isMeasured: Boolean by derivedStateOf { panelHeight > 0 && headerHeight > 0 }

    /** The panel is behind the content of the bar. */
    val isBehindBar: Boolean by derivedStateOf { panelEnd() >= barTop() + with(density) { BarMiddle.toPx() } }

    /** The big number is out of sight, so the bar has to show it. */
    val isNumberGone: Boolean by derivedStateOf {
        list.firstVisibleItemIndex > 0 ||
            (headerHeight > 0 && scrolled() > headerHeight - with(density) { NumberBottom.toPx() })
    }

    /** From 1 to 0 while the end of the panel passes behind the bar. */
    fun shareBehindBar(): Float {
        val start = barTop() + with(density) { MixStart.toPx() }
        return ((panelEnd() - start) / with(density) { MixDistance.toPx() }).coerceIn(0f, 1f)
    }

    private fun barTop(): Int = statusBar.getTop(density)

    private fun scrolled(): Int = list.firstVisibleItemScrollOffset

    /** The place of the end of the panel on the display. */
    private fun panelEnd(): Float = when {
        list.firstVisibleItemIndex > 0 -> 0f
        // Home opens at its top, and there the panel is behind the bar
        panelHeight == 0 -> Float.MAX_VALUE
        else -> (panelHeight - scrolled()).toFloat()
    }
}

@Composable
internal fun rememberPanelScroll(list: LazyListState): PanelScroll {
    val density = LocalDensity.current
    val statusBar = WindowInsets.statusBars
    return remember(list, density, statusBar) { PanelScroll(list, density, statusBar) }
}

// Below the status bar
private val BarMiddle = 34.dp
private val MixStart = 14.dp
private val MixDistance = 40.dp

// The digits end above the end of their line
private val NumberBottom = 14.dp
