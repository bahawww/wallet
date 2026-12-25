package com.ivy.design.system

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import kotlin.math.roundToInt

/**
 * Takes exactly the height of one line in each of the [styles]. Some characters make a line of text
 * higher than its line height, and what is below a value that changes under the finger must not move.
 */
fun Modifier.exactHeight(vararg styles: TextStyle): Modifier = layout { measurable, constraints ->
    val content = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
    val exact = styles.sumOf { lineHeightOf(it).roundToInt() }
    layout(content.width, exact) {
        content.placeRelative(0, (exact - content.height) / 2)
    }
}

/** In pixels. Android makes large text grow less than small text, and a line grows with its text. */
fun Density.lineHeightOf(style: TextStyle): Float =
    style.fontSize.toPx() * (style.lineHeight.value / style.fontSize.value)
