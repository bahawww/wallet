package com.ivy.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.design.system.iconCircle
import com.ivy.design.system.onIconCircle

/**
 * Decorative icon at the start of a row. It is neutral. Give it a [contentColor] only where the color
 * explains a chart on the same screen.
 */
@Composable
fun IconCircle(
    @DrawableRes icon: Int,
    modifier: Modifier = Modifier,
    size: Dp = IconCircleSize,
    containerColor: Color = MaterialTheme.colorScheme.iconCircle,
    contentColor: Color = MaterialTheme.colorScheme.onIconCircle,
) {
    Box(
        modifier = modifier
            .size(size)
            .background(color = containerColor, shape = CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            modifier = Modifier.size(size * IconPart),
            painter = painterResource(icon),
            contentDescription = null,
            tint = contentColor
        )
    }
}

val IconCircleSize: Dp = 44.dp

/** Of the circle. */
const val IconPart = 0.52f
