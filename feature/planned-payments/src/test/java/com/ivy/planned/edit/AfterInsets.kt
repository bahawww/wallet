package com.ivy.planned.edit

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity

/**
 * Composes [content] once the bars have their size. A page at the end of its scroll is measured without them
 * in the first frame, and stops short of the end.
 */
@Composable
internal fun AfterInsets(content: @Composable () -> Unit) {
    if (WindowInsets.navigationBars.getBottom(LocalDensity.current) > 0) content()
}
