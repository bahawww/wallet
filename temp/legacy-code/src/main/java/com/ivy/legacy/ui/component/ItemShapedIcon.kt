package com.ivy.legacy.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.design.system.OnUserColor
import com.ivy.design.system.userColor
import com.ivy.ui.R
import com.ivy.ui.component.IconShapes
import com.ivy.wallet.ui.theme.components.ItemIconSDefaultIcon

@Composable
fun AccountIcon(
    iconName: String?,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
) {
    ItemShapedIcon(iconName, R.drawable.ic_custom_account_s, color, IconShapes.account, modifier, size)
}

@Composable
fun CategoryIcon(
    iconName: String?,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
) {
    ItemShapedIcon(iconName, R.drawable.ic_custom_category_s, color, IconShapes.category, modifier, size)
}

/** The icon and the color that the user picked for an account or a category. */
@Composable
private fun ItemShapedIcon(
    iconName: String?,
    @DrawableRes defaultIcon: Int,
    color: Color,
    shape: Shape,
    modifier: Modifier,
    size: Dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .background(color = userColor(color), shape = shape),
        contentAlignment = Alignment.Center
    ) {
        ItemIconSDefaultIcon(
            modifier = Modifier.size(size * IconPart),
            iconName = iconName,
            defaultIcon = defaultIcon,
            tint = OnUserColor
        )
    }
}

private const val IconPart = 0.6f
