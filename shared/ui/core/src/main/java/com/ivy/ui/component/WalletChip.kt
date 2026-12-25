package com.ivy.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ivy.design.system.action
import com.ivy.design.system.active
import com.ivy.design.system.chip
import com.ivy.design.system.onActive
import com.ivy.ui.R

/** Opens a choice, such as the month. It is in the bar of a screen. */
@Composable
fun ChoiceChip(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    BaseChip(
        modifier = modifier,
        minHeight = 40,
        onClick = onClick
    ) {
        // A long period must not push the arrow out
        ChipText(text, Modifier.weight(1f, fill = false))
        Icon(
            modifier = Modifier.size(18.dp),
            painter = painterResource(R.drawable.ic_chevron_down),
            contentDescription = null
        )
    }
}

/** A small button in the bar of a screen. */
@Composable
fun ActionChip(
    text: String,
    @DrawableRes icon: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BaseChip(modifier = modifier, minHeight = 40, onClick = onClick) {
        Icon(
            modifier = Modifier.size(18.dp),
            painter = painterResource(icon),
            contentDescription = null
        )
        ChipText(text)
    }
}

/** One of several options, of which any number can be selected. A long press edits the option. */
@Composable
fun OptionChip(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    icon: @Composable (() -> Unit)? = null,
) {
    BaseChip(
        modifier = modifier.semantics { selected = isSelected },
        minHeight = 44,
        onClick = onClick,
        onLongClick = onLongClick,
        color = if (isSelected) MaterialTheme.colorScheme.active else MaterialTheme.colorScheme.chip,
        contentColor = if (isSelected) {
            MaterialTheme.colorScheme.onActive
        } else {
            MaterialTheme.colorScheme.onSurface
        }
    ) {
        icon?.invoke()
        ChipText(text)
    }
}

/** Looks like an [OptionChip], but it does something and is never selected. */
@Composable
fun QuickChip(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable (() -> Unit)? = null,
) {
    BaseChip(modifier = modifier, minHeight = 44, onClick = onClick) {
        icon?.invoke()
        ChipText(text)
    }
}

/** Something that limits what the screen shows. A tap removes it. */
@Composable
fun RemovableChip(
    text: String,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    removeLabel: String,
    icon: @Composable (() -> Unit)? = null,
) {
    BaseChip(
        modifier = modifier,
        minHeight = 44,
        onClick = onRemove,
        padding = PaddingValues(start = if (icon == null) 14.dp else 11.dp, end = 10.dp)
    ) {
        icon?.invoke()
        ChipText(text, small = true)
        Icon(
            modifier = Modifier.size(17.dp),
            painter = painterResource(R.drawable.ic_close),
            contentDescription = removeLabel,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** A choice that always has a value, next to [RemovableChip]s. */
@Composable
fun OutlinedChip(
    text: String,
    @DrawableRes icon: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BaseChip(
        modifier = modifier,
        minHeight = 44,
        onClick = onClick,
        color = Color.Transparent,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.24f)),
        padding = PaddingValues(start = 11.dp, end = 14.dp)
    ) {
        Icon(
            modifier = Modifier.size(20.dp),
            painter = painterResource(icon),
            contentDescription = null
        )
        ChipText(text, small = true)
    }
}

@Composable
private fun BaseChip(
    onClick: () -> Unit,
    minHeight: Int,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.chip,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    border: BorderStroke? = null,
    padding: PaddingValues = PaddingValues(horizontal = 14.dp),
    onLongClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .combinedClickable(
                role = Role.Button,
                onLongClickLabel = stringResource(R.string.edit).takeIf { onLongClick != null },
                onLongClick = onLongClick,
                onClick = onClick
            ),
        shape = CircleShape,
        color = color,
        contentColor = contentColor,
        border = border
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = minHeight.dp)
                .padding(padding),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            content()
        }
    }
}

@Composable
private fun ChipText(text: String, modifier: Modifier = Modifier, small: Boolean = false) {
    val style = MaterialTheme.typography.action
    Text(
        modifier = modifier,
        text = text,
        style = if (small) style.copy(fontSize = 14.sp) else style,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}
