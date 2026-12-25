package com.ivy.trends

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import com.ivy.design.system.income
import com.ivy.design.system.rowDetail
import com.ivy.ui.motion.holdToRead

private const val LightPage = 0.5f

private val ColorScheme.isLight: Boolean get() = surface.luminance() > LightPage

// The colors only tell the bars apart. Numbers do not have them
internal val ExpenseBar = Color(0xFFD9622B)
internal val ColorScheme.incomeBar: Color get() = if (isLight) income else Color(0xFF6CCB7F)
internal val ColorScheme.dayBar: Color get() = if (isLight) ExpenseBar else Color(0xFFFF9A73)

/** The column behind the selected month. */
internal val ColorScheme.selectedColumn: Color
    get() = if (isLight) onSurface.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.1f)

/** Days and months under a chart. */
internal val Typography.chartLabel: TextStyle
    get() = rowDetail.copy(fontSize = 13.sp, lineHeight = 17.sp)

/** Amounts next to a chart. */
internal val Typography.chartAmount: TextStyle
    get() = rowDetail.copy(fontSize = 12.5.sp, lineHeight = 17.sp)

/** Round at the top only. Draw it in a clip that ends at [bottom]. */
internal fun DrawScope.drawBar(
    color: Color,
    left: Float,
    width: Float,
    top: Float,
    bottom: Float,
    radius: Float,
) {
    drawRoundRect(
        color = color,
        topLeft = Offset(left, top),
        size = Size(width, bottom - top + radius),
        cornerRadius = CornerRadius(radius)
    )
}

/** [holdToRead] for a chart of days or months, with a tick for every one that the finger gets to. */
@Suppress("ModifierComposable")
@Composable
internal fun Modifier.holdToReadParts(partAt: (x: Float) -> Int, onRead: (part: Int?) -> Unit): Modifier {
    val haptics = LocalHapticFeedback.current
    var read by remember { mutableStateOf<Int?>(null) }
    return holdToRead { x ->
        val part = x?.let(partAt)
        if (part != read) {
            // The hold itself is felt already
            if (read != null && part != null) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
            }
            read = part
            onRead(part)
        }
    }
}
