package com.ivy.main

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import com.ivy.ui.R
import com.ivy.ui.component.floatingShadow
import com.ivy.ui.motion.movement
import kotlin.math.abs

private val WavySize = 72.dp
private const val PlusToCrossDegrees = 45f
private const val ShapeMillis = 320
private const val PressedMorph = 0.5f
private const val SwipeSideThreshold = 40
private const val SwipeUpThreshold = 60

/**
 * A round plus that opens the add menu. It is only wavy while it is pressed or the menu is open, and
 * then the plus is a cross.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AddButton(
    state: AddMenuState,
    actions: AddActions,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val expanded = state.expanded
    val haptic = LocalHapticFeedback.current
    val latestActions = rememberUpdatedState(actions)
    val shapes = remember { Morph(MaterialShapes.Circle, MaterialShapes.Cookie9Sided) }
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val morph = animateFloatAsState(
        targetValue = when {
            pressed -> PressedMorph
            expanded -> 1f
            else -> 0f
        },
        animationSpec = movement(ShapeMillis),
        label = "add button shape"
    )
    val rotation = animateFloatAsState(
        targetValue = if (expanded) PlusToCrossDegrees else 0f,
        animationSpec = movement(ShapeMillis),
        label = "plus to cross"
    )
    Box(
        modifier = modifier
            .floatingShadow(CircleShape)
            .size(AddButtonSize)
            .drawMorph(shapes, morph, MaterialTheme.colorScheme.primary)
            .clip(CircleShape)
            .then(if (enabled) Modifier.quickAddGestures(latestActions) else Modifier)
            .testTag("fab_add")
            .clickable(
                interactionSource = interactionSource,
                enabled = enabled,
                indication = ripple(color = MaterialTheme.colorScheme.onPrimary),
                role = Role.Button,
                onClick = {
                    if (!expanded) haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                    state.expanded = !expanded
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            modifier = Modifier
                .size(28.dp)
                .graphicsLayer { rotationZ = rotation.value },
            painter = painterResource(R.drawable.ic_add),
            contentDescription = stringResource(if (expanded) R.string.close else R.string.add_new),
            tint = MaterialTheme.colorScheme.onPrimary
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun Modifier.drawMorph(morph: Morph, progress: State<Float>, color: Color): Modifier =
    drawBehind {
        val path = morph.toPath(progress.value)
        val grown = 1f + (WavySize / AddButtonSize - 1f) * progress.value
        scale(grown) {
            // The path is 1 x 1
            scale(size.width, size.height, pivot = Offset.Zero) { drawPath(path, color) }
        }
    }

/** Swipe up from the button to skip the menu: straight up, up-left or up-right. */
private fun Modifier.quickAddGestures(actions: State<AddActions>): Modifier =
    pointerInput(Unit) {
        var dragOffset = Offset.Zero
        var handled = false

        detectDragGestures(
            onDragStart = {
                dragOffset = Offset.Zero
                handled = false
            },
            onDrag = { _, dragAmount ->
                dragOffset += dragAmount
                if (!handled && dragOffset.y < -SwipeUpThreshold) {
                    handled = true
                    when {
                        abs(dragOffset.x) <= SwipeSideThreshold -> actions.value.expense()
                        dragOffset.x < 0 -> actions.value.income()
                        else -> actions.value.transfer()
                    }
                }
            }
        )
    }
