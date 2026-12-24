package com.ivy.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The shape says what the icon stands for, so it reads without color. */
object IconShapes {
    /** Accounts: where money is kept. */
    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    val account: Shape
        @Composable get() = MaterialShapes.Cookie4Sided.toShape()

    /** Categories: what money is spent on. */
    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    val category: Shape
        @Composable get() = MaterialShapes.Circle.toShape()

    /** Features, settings, empty states. */
    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    val feature: Shape
        @Composable get() = MaterialShapes.Cookie9Sided.toShape()
}

/** Decorative icon on a colored shape. */
@Composable
fun ShapedIcon(
    @DrawableRes icon: Int,
    modifier: Modifier = Modifier,
    shape: Shape = IconShapes.feature,
    containerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    size: Dp = 40.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .background(color = containerColor, shape = shape),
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

private const val IconPart = 0.55f
