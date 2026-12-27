package com.ivy.ui.kit.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.kitFade
import com.ivy.ui.kit.kitTap
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterIsInstance

private const val PressFade = 300
private const val PressedScale = .97f

/** A row under the finger: sf at once, gone in 0.3 s; [selected] keeps it. 10 wider than the row at both sides, r 18. */
@Suppress("ModifierComposable")
@Composable
fun Modifier.kitPressRow(interaction: InteractionSource, selected: Boolean = false): Modifier {
    val color = Kit.colors.sf
    val alpha = remember { Animatable(if (selected) 1f else 0f) }
    val rest by rememberUpdatedState(if (selected) 1f else 0f)
    LaunchedEffect(interaction) {
        interaction.interactions.filterIsInstance<PressInteraction>().collectLatest {
            if (it is PressInteraction.Press) alpha.snapTo(1f) else alpha.animateTo(rest, kitFade(PressFade))
        }
    }
    LaunchedEffect(selected) { alpha.animateTo(rest, kitFade(PressFade)) }
    return drawBehind {
        if (alpha.value > 0f) {
            val wider = 10.dp.toPx()
            drawRoundRect(
                color = color,
                topLeft = Offset(-wider, 0f),
                size = Size(size.width + 2 * wider, size.height),
                cornerRadius = CornerRadius(18.dp.toPx()),
                alpha = alpha.value,
            )
        }
    }
}

/** A button under the finger: scale .97, 0.2 s. */
@Suppress("ModifierComposable")
@Composable
fun Modifier.kitPressScale(interaction: InteractionSource): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) PressedScale else 1f, kitTap(), label = "press")
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
