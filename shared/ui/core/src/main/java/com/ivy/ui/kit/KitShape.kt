package com.ivy.ui.kit

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset

object KitSize {
    /** Left and right of every page. */
    val Side = 20.dp

    /** The add button of the rail, and its distance from the left of the window. */
    val RailAdd = 56.dp
    val RailAddSide = 12.dp

    /** The widest content, button and popup on a wide window. */
    val MaxContent = 480.dp
    val MaxButton = 360.dp
    val MaxPopup = 330.dp

    val Bar = 56.dp

    /** From the status bar to the content: the bar and a gap of 4. */
    val BarSpace = 60.dp
    val Touch = 48.dp
    val Row = 62.dp
    val RowGap = 14.dp
    val Button = 54.dp
    val Dock = 62.dp
    val DockItem = 50.dp
    val Segment = 48.dp
    val Pill = 36.dp
    val Field = 56.dp
    val Tile = 42.dp

    /** Icons: in a tile 0.55 of the tile. */
    val Icon = 24.dp
    val IconAdd = 26.dp
    val IconMenu = 22.dp
    val IconMid = 20.dp
    val IconGo = 18.dp
    val IconSmall = 16.dp
}

object KitRadius {
    val Tile = RoundedCornerShape(12.dp)
    val Item = RoundedCornerShape(16.dp)

    /** Row under the finger, account card, pill, text field. */
    val Row = RoundedCornerShape(18.dp)
    val Paper = RoundedCornerShape(22.dp)
    val Menu = RoundedCornerShape(24.dp)
    val Button = RoundedCornerShape(27.dp)
    val Sheet = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
    val Dock = RoundedCornerShape(31.dp)
    val Popup = RoundedCornerShape(32.dp)

    /** The page that follows the finger from the edge. */
    val Page = RoundedCornerShape(36.dp)
}

/** The size classes of the window, with the system bars in it. [k] is the font size of the phone. */
@Immutable
data class KitWindowSize(val size: DpSize, val k: Float) {
    val pendek = size.height < 850.dp
    val rapat = size.height < 700.dp
    val rendah = size.height < 600.dp
    val mepet = size.height < 430.dp
    val lebar = size.width >= 600.dp
    val besar = k >= 1.5f
    val susun = size.width.value / k < 276f
}

/** [drops] and [inners] from the top one to the lowest one, as in CSS. */
@Immutable
class KitShadow(val drops: List<Shadow>, val inners: List<Shadow> = emptyList())

@Immutable
class KitShadows(dark: Boolean) {
    private val ink = Color(0xFF151719)
    private val ring = if (dark) line(1.dp, Color.White, .11f) else null

    /** Paper and other objects that lie on the page. */
    val lift = if (ring != null) {
        KitShadow(
            drops = listOf(ring, css(18, 34, -10, Color.Black, .7f)),
            inners = listOf(css(1, 0, 0, Color.White, .05f)),
        )
    } else {
        KitShadow(listOf(line(1.dp, ink, .07f), css(1, 2, 0, ink, .05f), css(14, 30, -10, ink, .14f)))
    }

    /** What floats: dock, add button, buttons of the add menu. */
    val soft = if (ring != null) {
        KitShadow(listOf(ring, css(10, 26, -6, Color.Black, .6f)))
    } else {
        KitShadow(listOf(line(1.dp, ink, .06f), css(1, 2, 0, ink, .04f), css(8, 24, -6, ink, .12f)))
    }

    /** Hold menu, held row and the two choices of a handle. */
    val menu = if (dark) {
        KitShadow(listOf(line(1.dp, Color.White, .09f), css(22, 44, -16, Color.Black, 1f)))
    } else {
        KitShadow(listOf(line(.5.dp, ink, .12f), css(22, 44, -16, Color(0xFF0A0A0E), .34f)))
    }

    val popup = KitShadow(
        listOf(
            line(.5.dp, if (dark) Color.White else ink, if (dark) .13f else .12f),
            css(28, 60, -18, Color(0xFF0A0A0E), .42f)
        )
    )

    /** The moving part of a segmented control. */
    val thumb = KitShadow(
        listOf(
            line(.5.dp, if (dark) Color.White else ink, if (dark) .13f else .12f),
            css(1, 3, 0, Color.Black, .08f)
        )
    )

    /** Account card in the wallet. */
    val card = KitShadow(
        drops = listOf(css(-3, 10, 0, Color.Black, .2f)),
        inners = listOf(css(1, 0, 0, Color.White, .35f), line(.5.dp, Color.Black, .12f)),
    )
}

/** "0 [y]px [blur]px [spread]px" of CSS. Half of a CSS blur is the deviation, here 0.577 of the radius. */
fun css(y: Int, blur: Int, spread: Int, color: Color, alpha: Float): Shadow = Shadow(
    radius = (blur * CssBlur).dp,
    color = color.copy(alpha = alpha),
    spread = spread.dp,
    offset = DpOffset(0.dp, y.dp),
)

private fun line(width: Dp, color: Color, alpha: Float): Shadow =
    Shadow(radius = 0.dp, color = color.copy(alpha = alpha), spread = width)

private const val CssBlur = 0.866f

/** Before the background. A [shape] with unequal corners only takes shadows without a negative spread. */
fun Modifier.kitDrops(shadow: KitShadow, shape: Shape): Modifier =
    shadow.drops.asReversed().fold(this) { all, one -> all.dropShadow(shape, one) }

/** After the background. */
fun Modifier.kitInners(shadow: KitShadow, shape: Shape): Modifier =
    shadow.inners.asReversed().fold(this) { all, one -> all.innerShadow(shape, one) }

/** Extra room on every side of an alpha layer so shadows drawn outside the bounds are not clipped. */
val ShadowLayerRoom = 60.dp
val MenuLayerRoom = 76.dp
val PopupLayerRoom = 96.dp

/** Measures the content larger by [room] on every side and keeps its place and size for the page. */
fun Modifier.roomAround(room: Dp): Modifier = layout { measurable, constraints ->
    val extra = room.roundToPx()
    val placeable = measurable.measure(constraints.offset(2 * extra, 2 * extra))
    layout(placeable.width - 2 * extra, placeable.height - 2 * extra) { placeable.place(-extra, -extra) }
}

/**
 * A [graphicsLayer] whose offscreen buffer is [room] larger on every side so shadows drawn outside the bounds
 * are not cut while alpha is below 1. Position, size, tap area, and transform origin stay relative to the content.
 */
fun Modifier.kitShadowLayer(
    room: Dp = ShadowLayerRoom,
    block: GraphicsLayerScope.() -> Unit,
): Modifier {
    if (room == 0.dp) return graphicsLayer(block)
    return roomAround(room)
        .graphicsLayer {
            block()
            val extra = room.roundToPx().toFloat()
            val width = size.width - 2f * extra
            val height = size.height - 2f * extra
            val origin = transformOrigin
            val isMeasured = size.width > 0f && size.height > 0f
            val hasContent = width >= 0f && height >= 0f
            if (origin != TransformOrigin.Center && isMeasured && hasContent) {
                transformOrigin = TransformOrigin(
                    pivotFractionX = (extra + origin.pivotFractionX * width) / size.width,
                    pivotFractionY = (extra + origin.pivotFractionY * height) / size.height,
                )
            }
            if (alpha < 1f) compositingStrategy = CompositingStrategy.Offscreen
        }
        .padding(room)
}
