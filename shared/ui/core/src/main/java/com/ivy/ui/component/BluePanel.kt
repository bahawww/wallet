package com.ivy.ui.component

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.dp
import com.ivy.design.system.hero
import com.ivy.design.system.onHeroScheme
import com.ivy.ui.R

/** The paper of the brand blue. It covers the content's area and [above] it. */
@Suppress("ModifierComposable")
@Composable
fun Modifier.bluePaper(above: () -> Float = { 0f }): Modifier {
    val color = MaterialTheme.colorScheme.hero
    val grain = ImageBitmap.imageResource(R.drawable.paper_grain)
    return drawWithCache {
        val shader = ImageShader(grain, TileMode.Repeated, TileMode.Repeated)
        // The tile has the same size on every display, and it stays still on the paper
        shader.setLocalMatrix(
            android.graphics.Matrix().apply {
                val scale = GrainTile.toPx() / grain.width
                setScale(scale, scale)
            }
        )
        val paper = ShaderBrush(shader)
        val corner = CornerRadius(PanelCorner.toPx())
        onDrawBehind {
            // The corners at the top are out of sight
            val hidden = corner.y + above()
            val area = Size(size.width, size.height + hidden)
            drawRoundRect(color, topLeft = Offset(0f, -hidden), size = area, cornerRadius = corner)
            drawRoundRect(paper, topLeft = Offset(0f, -hidden), size = area, cornerRadius = corner)
        }
    }
}

/** Content on [bluePaper]: everything that takes the color of the text gets white. */
@Composable
fun OnBluePaper(content: @Composable () -> Unit) {
    val page = MaterialTheme.colorScheme
    val colors = remember(page) { page.onHeroScheme() }
    MaterialTheme(colorScheme = colors) {
        CompositionLocalProvider(LocalContentColor provides colors.onSurface, content = content)
    }
}

/** Only for the bottom corners of the panel at the top of Home. */
val PanelCorner = 32.dp
private val GrainTile = 256.dp
