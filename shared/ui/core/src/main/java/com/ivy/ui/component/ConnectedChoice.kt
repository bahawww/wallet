package com.ivy.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ivy.design.system.action
import com.ivy.design.system.active
import com.ivy.design.system.chip
import com.ivy.design.system.onActive
import com.ivy.ui.motion.movement

/**
 * Two to four exclusive options. The mark slides to the chosen one. When the choice changes the whole
 * page and every page draws it again, the pages share one [mark], so it slides across them.
 */
@Composable
fun <T> ConnectedChoice(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    testTag: (T) -> String = { "option_$it" },
    mark: State<Float> = rememberChoiceMark(options, selected),
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.chip, RoundedCornerShape(26.dp))
            .padding(ChoicePadding)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    if (selected !in options) return@drawBehind
                    val gap = ChoiceGap.toPx()
                    val width = (size.width - gap * (options.size - 1)) / options.size
                    val start = mark.value * (width + gap)
                    drawRoundRect(
                        color = colors.active,
                        topLeft = Offset(
                            x = if (layoutDirection == LayoutDirection.Rtl) size.width - start - width else start,
                            y = 0f
                        ),
                        size = Size(width, size.height),
                        cornerRadius = CornerRadius(ChoiceRadius.toPx())
                    )
                }
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(ChoiceGap)
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                val color by animateColorAsState(
                    targetValue = if (isSelected) colors.onActive else colors.onSurfaceVariant,
                    label = "Option"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(ChoiceRadius))
                        .selectable(
                            selected = isSelected,
                            role = Role.RadioButton,
                            onClick = { onSelect(option) }
                        )
                        .testTag(testTag(option))
                        .heightIn(min = 44.dp)
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val style = MaterialTheme.typography.action
                    Text(
                        text = label(option),
                        style = style,
                        color = color,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        autoSize = TextAutoSize.StepBased(
                            minFontSize = 10.sp,
                            maxFontSize = style.fontSize,
                            stepSize = 1.sp
                        )
                    )
                }
            }
        }
    }
}

/** Where the mark of a [ConnectedChoice] is, counted in options. */
@Composable
fun <T> rememberChoiceMark(options: List<T>, selected: T): State<Float> = animateFloatAsState(
    targetValue = options.indexOf(selected).coerceAtLeast(0).toFloat(),
    animationSpec = movement(MarkMillis),
    label = "Chosen option"
)

private const val MarkMillis = 380
private val ChoicePadding = 4.dp
private val ChoiceGap = 3.dp
private val ChoiceRadius = 22.dp
