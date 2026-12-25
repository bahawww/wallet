package com.ivy.piechart

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ivy.ui.component.visibleShares
import com.ivy.ui.motion.movement
import kotlinx.collections.immutable.ImmutableList

/** How a total is divided over the categories. A tap selects a part, or all when it is selected already. */
@Composable
internal fun CategoryStrip(
    parts: ImmutableList<ChartShare>,
    selected: ChartShare?,
    onSelect: (ChartShare) -> Unit,
    modifier: Modifier = Modifier,
) {
    val widths = remember(parts) { visibleShares(parts.map { it.amount }) }
    Row(
        // The parts have room to grow, so nothing around them moves
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        parts.forEachIndexed { index, part ->
            val isSelected = selected != null && part.overlaps(selected)
            val description = "${part.name()}, ${percentText(part.share)}"
            Spacer(
                Modifier
                    .weight(widths[index])
                    .fillMaxHeight()
                    .selectable(
                        selected = isSelected,
                        role = Role.Button,
                        // The part itself answers the tap
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onSelect(part) }
                    )
                    .semantics { contentDescription = description }
                    .stripPart(
                        color = part.tone.on(MaterialTheme.colorScheme),
                        isFirst = index == 0,
                        isLast = index == parts.lastIndex,
                        isSelected = isSelected,
                        isPale = selected != null && !isSelected
                    )
            )
        }
    }
}

@Composable
private fun Modifier.stripPart(
    color: Color,
    isFirst: Boolean,
    isLast: Boolean,
    isSelected: Boolean,
    isPale: Boolean,
): Modifier {
    val growth = animateFloatAsState(if (isSelected) 1f else 0f, movement(SelectMillis), label = "Height")
    val opacity = animateFloatAsState(if (isPale) PaleOpacity else 1f, movement(SelectMillis), label = "Opacity")
    return drawWithCache {
        val isRtl = layoutDirection == LayoutDirection.Rtl
        val inner = CornerRadius(5.dp.toPx())
        val outer = CornerRadius(15.dp.toPx())
        val left = if (if (isRtl) isLast else isFirst) outer else inner
        val right = if (if (isRtl) isFirst else isLast) outer else inner
        val path = Path()
        onDrawBehind {
            val height = 30.dp.toPx() + 10.dp.toPx() * growth.value
            val top = (size.height - height) / 2
            path.rewind()
            path.addRoundRect(
                RoundRect(
                    rect = Rect(0f, top, size.width, top + height),
                    topLeft = left,
                    topRight = right,
                    bottomRight = right,
                    bottomLeft = left
                )
            )
            drawPath(
                path = path,
                brush = Brush.verticalGradient(
                    0f to lerp(color, Color.White, TopLight),
                    1f to color,
                    startY = top,
                    endY = top + height
                ),
                alpha = opacity.value
            )
        }
    }
}

internal const val SelectMillis = 300
private const val PaleOpacity = 0.3f
private const val TopLight = 0.1f
