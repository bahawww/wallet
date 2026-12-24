package com.ivy.ui.component

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** Vertical arrangement of rows that belong to one group. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
val GroupedListArrangement: Arrangement.HorizontalOrVertical
    get() = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)

/**
 * A row of a connected group: the first and the last row have large outer corners and every row
 * changes shape while pressed. [index] and [count] are the place of the row in its group.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GroupedListItem(
    index: Int,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    leading: @Composable (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
    overline: @Composable (() -> Unit)? = null,
    supporting: @Composable (() -> Unit)? = null,
    colors: ListItemColors = groupedListItemColors(),
    headline: @Composable () -> Unit,
) {
    SegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
        modifier = modifier,
        enabled = enabled,
        onLongClick = onLongClick,
        leadingContent = leading,
        trailingContent = trailing,
        overlineContent = overline,
        supportingContent = supporting,
        colors = colors,
        content = headline
    )
}

/** A row of a connected group that turns an option on or off. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GroupedSwitchItem(
    index: Int,
    count: Int,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    leading: @Composable (() -> Unit)? = null,
    supporting: @Composable (() -> Unit)? = null,
    colors: ListItemColors = groupedListItemColors(),
    headline: @Composable () -> Unit,
) {
    GroupedListItem(
        index = index,
        count = count,
        onClick = { onCheckedChange(!checked) },
        modifier = modifier.semantics {
            role = Role.Switch
            toggleableState = ToggleableState(checked)
        },
        leading = leading,
        trailing = { Switch(checked = checked, onCheckedChange = null) },
        supporting = supporting,
        colors = colors,
        headline = headline
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun groupedListItemColors(
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
): ListItemColors = ListItemDefaults.segmentedColors(containerColor = containerColor)

/** Title above a group of rows. */
@Composable
fun GroupTitle(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    Text(
        modifier = modifier
            .padding(start = 16.dp, top = 24.dp, bottom = 8.dp)
            .semantics { heading() },
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = color
    )
}

/** Rounded corners that tighten while the surface is pressed. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun pressMorphShape(interactionSource: InteractionSource, resting: Dp, pressed: Dp): Shape {
    val isPressed by interactionSource.collectIsPressedAsState()
    val corner = animateDpAsState(
        targetValue = if (isPressed) pressed else resting,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "Press corner"
    )
    return remember(corner) { AnimatedCornerShape(corner) }
}

/** Reads the corner while drawing, so a press does not recompose the surface on every frame. */
private class AnimatedCornerShape(private val corner: State<Dp>) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline = RoundedCornerShape(corner.value.coerceAtLeast(0.dp))
        .createOutline(size, layoutDirection, density)
}
