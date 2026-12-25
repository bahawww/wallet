package com.ivy.savingsgoals

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ivy.design.system.track

/** How far something is, as a slim line. The [level] is read while drawing, so it can move cheaply. */
@Composable
internal fun ProgressBar(
    level: () -> Float,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val track = MaterialTheme.colorScheme.track
    Spacer(
        modifier
            .fillMaxWidth()
            .height(6.dp)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(level(), 0f..1f) }
            .drawBehind {
                val radius = CornerRadius(size.height / 2)
                drawRoundRect(color = track, cornerRadius = radius)
                val width = size.width * level()
                if (width > 0f) {
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(
                            x = if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f,
                            y = 0f
                        ),
                        size = Size(width, size.height),
                        cornerRadius = radius
                    )
                }
            }
    )
}
