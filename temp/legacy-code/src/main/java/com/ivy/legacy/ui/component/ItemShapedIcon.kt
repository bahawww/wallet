package com.ivy.legacy.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import com.ivy.design.system.iconCircle
import com.ivy.design.system.onIconCircle
import com.ivy.ui.R
import com.ivy.ui.component.IconCircleSize
import com.ivy.ui.component.IconPart
import com.ivy.wallet.ui.theme.components.ItemIconSDefaultIcon

@Composable
fun AccountIcon(
    iconName: String?,
    modifier: Modifier = Modifier,
    size: Dp = IconCircleSize,
) {
    ItemIconCircle(iconName, R.drawable.ic_custom_account, modifier, size)
}

/** Give it a [tint] only where the color explains a chart on the same screen. */
@Composable
fun CategoryIcon(
    iconName: String?,
    modifier: Modifier = Modifier,
    size: Dp = IconCircleSize,
    tint: Color = MaterialTheme.colorScheme.onIconCircle,
) {
    ItemIconCircle(iconName, R.drawable.ic_custom_category, modifier, size, tint)
}

@Composable
private fun ItemIconCircle(
    iconName: String?,
    @DrawableRes defaultIcon: Int,
    modifier: Modifier,
    size: Dp,
    tint: Color = MaterialTheme.colorScheme.onIconCircle,
) {
    Box(
        modifier = modifier
            .size(size)
            .background(color = MaterialTheme.colorScheme.iconCircle, shape = CircleShape),
        contentAlignment = Alignment.Center
    ) {
        ItemIconSDefaultIcon(
            modifier = Modifier.size(size * IconPart),
            iconName = iconName,
            defaultIcon = defaultIcon,
            tint = tint
        )
    }
}
