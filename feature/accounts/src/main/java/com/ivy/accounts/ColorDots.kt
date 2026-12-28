package com.ivy.accounts

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitCardColors
import com.ivy.ui.kit.KitTime
import com.ivy.ui.kit.kitFade
import com.ivy.ui.kit.kitTap

private val DotsTop = 20.dp
private val DotsBottom = 10.dp
private val DotsHeight = 52.dp
private val Dot = 32.dp
private val DotLine = 1.dp
private val Ring = 42.dp
private val RingLine = 2.dp

// The row is wider than the page, so the first and last dot stand at its edges
private val Bleed = 8.dp
private val BleedNarrow = 4.6.dp
private val NarrowWindow = 380.dp
private const val PressedScale = .92f

/** In the order of [KitCardColors]. */
private val ColorNames = listOf(
    R.string.k3_accountedit_color_red,
    R.string.k3_accountedit_color_yellow,
    R.string.k3_accountedit_color_green,
    R.string.k3_accountedit_color_teal,
    R.string.k3_accountedit_color_blue,
    R.string.k3_accountedit_color_purple,
    R.string.k3_accountedit_color_gray,
    R.string.k3_accountedit_color_black,
)

/** The eight colors of a card. [selected] null: the card has the color of its brand. */
@Composable
internal fun ColorDots(selected: Int?, onPick: (Int) -> Unit) {
    val bleed = if (Kit.window.size.width <= NarrowWindow) BleedNarrow else Bleed
    Row(
        modifier = Modifier
            .padding(top = DotsTop, bottom = DotsBottom)
            .layout { measurable, constraints ->
                val side = bleed.roundToPx()
                val width = constraints.maxWidth + 2 * side
                val row = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                layout(constraints.maxWidth, row.height) { row.place(-side, 0) }
            }
            .height(DotsHeight)
            .selectableGroup(),
    ) {
        KitCardColors.forEachIndexed { index, color ->
            val interaction = remember { MutableInteractionSource() }
            val isPressed by interaction.collectIsPressedAsState()
            val scale by animateFloatAsState(
                if (isPressed) PressedScale else 1f,
                kitTap(KitTime.PressAdd),
                label = "press",
            )
            val ring by animateFloatAsState(
                if (index == selected) 1f else 0f,
                kitFade(),
                label = "ring",
            )
            val name = stringResource(ColorNames[index])
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .selectable(
                        selected = index == selected,
                        interactionSource = interaction,
                        indication = null,
                        role = Role.RadioButton,
                        onClick = { onPick(index) },
                    )
                    .semantics { contentDescription = name }
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(Ring)
                        .graphicsLayer { alpha = ring }
                        .border(RingLine, Kit.colors.on, CircleShape)
                )
                Box(
                    Modifier
                        .size(Dot)
                        .background(color.card, CircleShape)
                        .border(DotLine, Kit.colors.edge, CircleShape)
                )
            }
        }
    }
}
