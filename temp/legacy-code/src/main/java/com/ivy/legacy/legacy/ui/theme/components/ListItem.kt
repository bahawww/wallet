package com.ivy.domain.legacy.ui.theme.components

import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.size
import androidx.annotation.DrawableRes
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.ivy.design.system.contentColorOn
import com.ivy.wallet.ui.theme.components.ItemIconSDefaultIcon

@Composable
fun ListItem(
    icon: String?,
    @DrawableRes defaultIcon: Int,
    text: String,
    selectedColor: Color?,
    onClick: (selected: Boolean) -> Unit
) {
    val selected = selectedColor != null
    val contentColor = selectedColor?.let { contentColorOn(it) }
    FilterChip(
        selected = selected,
        onClick = {
            onClick(selected)
        },
        label = { Text(text) },
        leadingIcon = {
            ItemIconSDefaultIcon(
                modifier = Modifier.size(FilterChipDefaults.IconSize),
                iconName = icon,
                defaultIcon = defaultIcon,
                tint = contentColor ?: MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = selectedColor ?: MaterialTheme.colorScheme.secondaryContainer,
            selectedLabelColor = contentColor ?: MaterialTheme.colorScheme.onSecondaryContainer,
            selectedLeadingIconColor = contentColor ?: MaterialTheme.colorScheme.onSecondaryContainer
        )
    )
}
