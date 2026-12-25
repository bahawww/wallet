package com.ivy.settings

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
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.ivy.design.system.iconCircle
import com.ivy.design.system.onIconCircle
import com.ivy.ui.component.IconCircleSize

/** The circle of a menu or settings row. Its icon is larger than the one of a list of data. */
@Composable
internal fun MenuIcon(
    @DrawableRes icon: Int,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onIconCircle,
) {
    Box(
        modifier = modifier
            .size(IconCircleSize)
            .background(MaterialTheme.colorScheme.iconCircle, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            modifier = Modifier.size(24.dp),
            painter = painterResource(icon),
            contentDescription = null,
            tint = tint
        )
    }
}

/** For the title of the first card: the bar above it is room enough. */
internal fun Modifier.firstGroupTitle(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val cut = FirstTitleCut.roundToPx()
    layout(placeable.width, placeable.height - cut) { placeable.place(0, -cut) }
}

private val FirstTitleCut = 22.dp
