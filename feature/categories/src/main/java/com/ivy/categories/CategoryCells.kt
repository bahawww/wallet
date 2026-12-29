package com.ivy.categories

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight // kit-ok: sizes of the spec
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ivy.ui.kit.frame.paneMark
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitShadow
import com.ivy.ui.kit.css
import com.ivy.ui.kit.kitDrops
import com.ivy.ui.kit.kitInners
import com.ivy.ui.kit.kitTap
import kotlin.math.roundToInt

private val TileSize = 76.dp
private val TileRadius = 22.dp
private val TileIcon = 35.dp
private val NameGap = 11.dp
private val AmountGap = 2.dp
private val ColumnGap = 4.dp
private val RowGap = 26.dp
private val DashStroke = 1.5.dp
private val DashOn = 3.dp
private val DashOff = 2.dp
private const val ShineAlpha = .13f
private const val ShineEnd = .55f
private const val PressedScale = .94f
private const val UnusedAlpha = .45f
private const val NameSize = 15
private const val AmountSize = 13.5f
private const val CellLine = 1.25f
private const val NameSpacing = -.02f
private const val AmountSpacing = -.01f
private const val LargeText = 1.5f
private const val LargeLines = 3
private const val Columns = 3
private const val LargeColumns = 2

private val TileInk = Color(0xFF141418) // kit-ok: the shadow of the tile, layar/atur-kategori.md
private val HairlineColor = Color.Black.copy(alpha = .1f) // kit-ok: the line around the tile
private val Hairline = Shadow(radius = 0.dp, color = HairlineColor, spread = .5.dp)

private val LightShadow = KitShadow(
    drops = listOf(css(1, 2, 0, TileInk, .08f), css(10, 18, -8, TileInk, .24f)),
    inners = listOf(Hairline),
)

private val DarkShadow = KitShadow(drops = emptyList(), inners = listOf(Hairline))

/** Two columns with a large font, three without. */
@Composable
internal fun categoryColumns(): Int = if (Kit.type.k >= LargeText) LargeColumns else Columns

/** Cells of one width in rows. All cells have the same parent, so a dragged one can change its row. */
@Composable
internal fun CellGrid(columns: Int, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(content = content, modifier = modifier.fillMaxWidth()) { measurables, constraints ->
        val gap = ColumnGap.toPx()
        val rowGap = RowGap.roundToPx()
        val cell = (constraints.maxWidth - gap * (columns - 1)) / columns
        val placeables = measurables.map {
            it.measure(constraints.copy(minWidth = cell.roundToInt(), maxWidth = cell.roundToInt(), minHeight = 0))
        }
        val rows = placeables.chunked(columns)
        val heights = rows.map { row -> row.maxOf { it.height } }
        val height = heights.sum() + rowGap * (rows.size - 1).coerceAtLeast(0)
        layout(constraints.maxWidth, height) {
            var y = 0
            rows.forEachIndexed { index, row ->
                row.forEachIndexed { column, placeable ->
                    placeable.placeRelative((column * (cell + gap)).roundToInt(), y)
                }
                y += heights[index] + rowGap
            }
        }
    }
}

/**
 * One category: tile, name, and the lines of its amounts. [amounts] null = an unused one, empty =
 * the amount is still loading. [spoken] is read instead of the texts, null when [modifier] names the cell.
 */
@Composable
internal fun CategoryCell(
    name: String,
    @DrawableRes icon: Int,
    amounts: Amounts?,
    spoken: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tileModifier: Modifier = Modifier,
    selected: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) PressedScale else 1f, kitTap(), label = "press")
    Column(
        modifier = modifier
            .paneMark(selected = selected, radius = 24.dp, top = 10.dp, side = 0.dp, bottom = 8.dp)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                spoken?.let { contentDescription = it }
                role = Role.Button
                onClick {
                    onClick()
                    true
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CategoryTile(
            icon = icon,
            modifier = tileModifier.graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (amounts == null) UnusedAlpha else 1f
            },
        )
        CellName(name)
        if (amounts != null) {
            AmountLine(amounts.main, Modifier.padding(top = AmountGap))
            amounts.other?.let { AmountLine(it) }
        }
    }
}

/** The texts under a used category. [other] is the side of the other direction. */
internal data class Amounts(val main: String, val other: String?)

@Composable
private fun CategoryTile(@DrawableRes icon: Int, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(TileRadius)
    val shadow = if (Kit.colors.isDark) DarkShadow else LightShadow
    val shine = Brush.verticalGradient(
        0f to Color.White.copy(alpha = ShineAlpha), // kit-ok: the shine of the tile
        ShineEnd to Color.White.copy(alpha = 0f), // kit-ok: fades out
    )
    Box(
        modifier
            .size(TileSize)
            .kitDrops(shadow, shape)
            .clip(shape)
            .background(Kit.colors.tb)
            .background(shine)
            .kitInners(shadow, shape),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(icon),
            contentDescription = null,
            modifier = Modifier.size(TileIcon),
            colorFilter = ColorFilter.tint(Kit.colors.on),
        )
    }
}

@Composable
private fun nameStyle(): TextStyle = Kit.type
    .style(NameSize, Kit.type.k, CellLine, FontWeight.SemiBold, NameSpacing) // kit-ok: 15 w600 of the spec
    .copy(color = Kit.colors.on, textAlign = TextAlign.Center)

@Composable
private fun CellName(name: String) {
    BasicText(
        text = name,
        modifier = Modifier.padding(top = NameGap),
        style = nameStyle(),
        maxLines = if (Kit.type.k >= LargeText) LargeLines else 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Never cut: a long amount gets smaller until it is as wide as the cell. */
@Composable
private fun AmountLine(text: String, modifier: Modifier = Modifier) {
    val style = Kit.type
        .style(AmountSize, Kit.type.k, CellLine, FontWeight.Medium, AmountSpacing, tabular = true) // kit-ok: 13.5
        .copy(color = Kit.colors.on2)
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val room = constraints.maxWidth
        val width = measurer.measure(text, style, softWrap = false, maxLines = 1).size.width
        BasicText(
            text = text,
            style = if (width > room) style.shrunk(room.toFloat() / width) else style,
            softWrap = false,
            maxLines = 1,
        )
    }
}

private fun TextStyle.shrunk(by: Float): TextStyle = copy(fontSize = fontSize * by) // kit-ok: shrinks to fit

/** The one cell of a type without any category. */
@Composable
internal fun FirstCategoryCell(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val dash = Kit.colors.on3
    val label = stringResource(R.string.k3_category_first)
    Column(
        modifier
            .fillMaxWidth()
            .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(TileSize)
                .drawBehind {
                    val stroke = DashStroke.toPx()
                    val corner = TileRadius.toPx() - stroke / 2
                    drawRoundRect(
                        color = dash,
                        topLeft = Offset(stroke / 2, stroke / 2),
                        size = Size(size.width - stroke, size.height - stroke),
                        cornerRadius = CornerRadius(corner, corner),
                        style = Stroke(
                            width = stroke,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(DashOn.toPx(), DashOff.toPx())),
                        ),
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.kit_plus),
                contentDescription = null,
                modifier = Modifier.size(TileIcon),
                colorFilter = ColorFilter.tint(Kit.colors.on2),
            )
        }
        BasicText(label, Modifier.padding(top = NameGap), style = nameStyle())
    }
}
