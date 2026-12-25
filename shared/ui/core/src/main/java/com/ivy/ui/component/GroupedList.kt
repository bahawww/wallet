package com.ivy.ui.component

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.onSizeChanged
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
import com.ivy.design.system.divider
import com.ivy.design.system.rowDetail
import com.ivy.design.system.rowTitle
import com.ivy.design.system.rowValue

/** The rows of a card touch each other. A line between them is part of the row. */
val GroupedListArrangement: Arrangement.HorizontalOrVertical
    get() = Arrangement.spacedBy(0.dp)

/**
 * A row of a card. [index] and [count] are the place of the row in its card. The whole row is the
 * button. A row [onSheet] has no card, because the sheet is one already.
 */
@Composable
fun GroupedListItem(
    index: Int,
    count: Int,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    leading: @Composable (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
    overline: @Composable (() -> Unit)? = null,
    supporting: @Composable (() -> Unit)? = null,
    onSheet: Boolean = false,
    containerColor: Color = if (onSheet) {
        Color.Transparent
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    },
    headline: @Composable () -> Unit,
) {
    val container = if (onSheet) {
        Modifier
            .clip(RoundedCornerShape(SheetRowRadius))
            .drawBehind { drawRect(containerColor) }
    } else {
        Modifier.cardBackground(index, count, containerColor)
    }
    val startPadding = when {
        onSheet -> SheetRowPadding
        leading != null -> IconPadding
        else -> RowPadding
    }
    var leadingWidth by remember { mutableIntStateOf(0) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(container)
            .then(
                if (index == 0) {
                    Modifier
                } else {
                    // Starts where the text starts
                    Modifier.rowDivider {
                        startPadding.toPx() + if (leading != null) leadingWidth + RowGap.toPx() else 0f
                    }
                }
            )
            .then(
                if (onClick != null) {
                    Modifier.combinedClickable(
                        enabled = enabled,
                        role = Role.Button,
                        onLongClick = onLongClick,
                        onClick = onClick
                    )
                } else {
                    Modifier
                }
            )
            .heightIn(min = RowMinHeight)
            .alpha(if (enabled) 1f else DisabledAlpha)
            .padding(
                start = startPadding,
                top = 11.dp,
                end = if (onSheet) SheetRowPadding else RowPadding,
                bottom = 11.dp
            ),
        horizontalArrangement = Arrangement.spacedBy(RowGap),
        verticalAlignment = Alignment.CenterVertically
    ) {
        leading?.let {
            Box(Modifier.onSizeChanged { size -> leadingWidth = size.width }) { it() }
        }
        Column(modifier = Modifier.weight(1f)) {
            overline?.let { Detail(it) }
            ProvideTextStyle(MaterialTheme.typography.rowTitle, headline)
            supporting?.let { Detail(it) }
        }
        trailing?.let {
            CompositionLocalProvider(
                LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant
            ) {
                ProvideTextStyle(MaterialTheme.typography.rowValue) { Box { it() } }
            }
        }
    }
}

@Composable
private fun Detail(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant
    ) {
        ProvideTextStyle(MaterialTheme.typography.rowDetail, content)
    }
}

/** A line at the top of a row, from [start] to the edge of the card. */
@Composable
fun Modifier.rowDivider(start: Dp): Modifier = rowDivider { start.toPx() }

@Composable
private fun Modifier.rowDivider(start: DrawScope.() -> Float): Modifier {
    val color = MaterialTheme.colorScheme.divider
    return drawBehind {
        val inset = start()
        val isRtl = layoutDirection == LayoutDirection.Rtl
        drawRect(
            color = color,
            topLeft = Offset(if (isRtl) 0f else inset, 0f),
            size = Size(size.width - inset, 1.dp.toPx())
        )
    }
}

/** A row of a card that turns an option on or off. */
@Composable
fun GroupedSwitchItem(
    index: Int,
    count: Int,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    leading: @Composable (() -> Unit)? = null,
    supporting: @Composable (() -> Unit)? = null,
    onSheet: Boolean = false,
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
        trailing = { WalletSwitch(checked = checked) },
        supporting = supporting,
        onSheet = onSheet,
        headline = headline
    )
}

/** Title above a card. */
@Composable
fun GroupTitle(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    Text(
        modifier = modifier
            .padding(start = 8.dp, top = 26.dp, end = 8.dp, bottom = 9.dp)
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
    return remember(corner) {
        // Reads the corner while drawing, so a press does not recompose the surface on every frame
        object : Shape {
            override fun createOutline(
                size: Size,
                layoutDirection: LayoutDirection,
                density: Density
            ): Outline = RoundedCornerShape(corner.value.coerceAtLeast(0.dp))
                .createOutline(size, layoutDirection, density)
        }
    }
}

private val RowMinHeight = 66.dp
private val RowPadding = 16.dp
private val IconPadding = 14.dp
private val RowGap = 14.dp

// The content of a sheet has 16 dp around its rows and 24 dp around its text
private val SheetRowPadding = 8.dp
private val SheetRowRadius = 16.dp

private const val DisabledAlpha = 0.5f
