package com.ivy.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.ivy.design.system.action
import com.ivy.design.system.active
import com.ivy.design.system.chip
import com.ivy.design.system.onActive
import com.ivy.ui.motion.movement

/**
 * Two to four exclusive options, each as wide as its text needs. The mark slides to the chosen one.
 * When the choice changes the whole page and every page draws it again, the pages share one [mark],
 * so it slides across them.
 */
@Composable
fun <T> ConnectedChoice(
    options: List<T>,
    selected: T?,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    testTag: (T) -> String = { "option_$it" },
    mark: State<Float> = rememberChoiceMark(options, selected),
) {
    val colors = MaterialTheme.colorScheme
    val labels = options.map { label(it) }
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.chip, RoundedCornerShape(26.dp))
            .padding(ChoicePadding)
    ) {
        val places = rememberPlaces(labels, constraints.maxWidth, MaterialTheme.typography.action)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    if (selected in options) drawMark(places, mark.value, colors.active)
                }
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(ChoiceGap)
        ) {
            options.forEachIndexed { index, option ->
                val isSelected = option == selected
                val color by animateColorAsState(
                    targetValue = if (isSelected) colors.onActive else colors.onSurfaceVariant,
                    label = "Option"
                )
                Box(
                    modifier = Modifier
                        .weight(places.widths[index])
                        .clip(RoundedCornerShape(ChoiceRadius))
                        .selectable(
                            selected = isSelected,
                            role = Role.RadioButton,
                            onClick = { onSelect(option) }
                        )
                        .testTag(testTag(option))
                        .heightIn(min = 44.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = labels[index],
                        style = places.style,
                        color = color,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/** The widths of the options in pixels, without the gaps, and one text style for all of them. */
@Immutable
private class ChoicePlaces(val widths: List<Float>, val style: TextStyle)

@Composable
private fun rememberPlaces(labels: List<String>, width: Int, style: TextStyle): ChoicePlaces {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    return remember(labels, width, style, density, measurer) {
        with(density) {
            val texts = labels.map {
                measurer.measure(text = it, style = style, maxLines = 1, softWrap = false).size.width.toFloat()
            }
            val space = width - ChoiceGap.toPx() * (labels.size - 1) - ChoiceSides.toPx() * 2 * labels.size
            // Large text gets smaller, and in all options by the same amount
            val scale = (space * FitTolerance / texts.sum()).coerceIn(SmallestScale, 1f)
            val rest = ((space - texts.sum() * scale) / labels.size).coerceAtLeast(0f)
            ChoicePlaces(
                widths = texts.map { it * scale + ChoiceSides.toPx() * 2 + rest },
                style = if (scale < 1f) style.copy(fontSize = style.fontSize * scale) else style
            )
        }
    }
}

/** [position] is counted in options. Between two of them the mark has a part of both widths. */
private fun DrawScope.drawMark(places: ChoicePlaces, position: Float, color: Color) {
    val widths = places.widths
    val gap = ChoiceGap.toPx()
    val from = position.toInt().coerceIn(widths.indices)
    val share = position - from
    val next = widths.getOrElse(from + 1) { widths[from] }
    val start = widths.take(from).sum() + gap * from + share * (widths[from] + gap)
    val width = lerp(widths[from], next, share)
    drawRoundRect(
        color = color,
        topLeft = Offset(
            x = if (layoutDirection == LayoutDirection.Rtl) size.width - start - width else start,
            y = 0f
        ),
        size = Size(width, size.height),
        cornerRadius = CornerRadius(ChoiceRadius.toPx())
    )
}

/** Where the mark of a [ConnectedChoice] is, counted in options. */
@Composable
fun <T> rememberChoiceMark(options: List<T>, selected: T?): State<Float> = animateFloatAsState(
    targetValue = options.indexOf(selected).coerceAtLeast(0).toFloat(),
    animationSpec = movement(MarkMillis),
    label = "Chosen option"
)

private const val MarkMillis = 380
private val ChoicePadding = 4.dp
private val ChoiceGap = 3.dp
private val ChoiceRadius = 22.dp
private val ChoiceSides = 8.dp
private const val SmallestScale = 0.6f

// A smaller font is not smaller by exactly the same amount
private const val FitTolerance = 0.98f
