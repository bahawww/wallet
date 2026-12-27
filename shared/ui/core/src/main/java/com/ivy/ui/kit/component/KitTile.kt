package com.ivy.ui.kit.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight // kit-ok: for sizes made with Kit.type.style
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitCardColor
import com.ivy.ui.kit.KitLogo
import com.ivy.ui.kit.KitLogoTint
import com.ivy.ui.kit.KitRadius
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.inkOn
import com.ivy.ui.kit.kitLogoOf
import com.ivy.ui.kit.model.TileUi

private val GridTile = 58.dp
private val PopupTile = 60.dp
private const val IconPart = .55f
private const val LetterSize = 19
private const val PopupLetterSize = 26

/** [selected] = pri/onpri. [isQuiet] = icon on2: below an empty CoinDent. Radius and icon follow [size]: 42 in rows, 58 in the category grid, 60 in a popup. Not read aloud. */
@Suppress("CyclomaticComplexMethod")
@Composable
fun KitTile(
    tile: TileUi,
    modifier: Modifier = Modifier,
    size: Dp = KitSize.Tile,
    selected: Boolean = false,
    isQuiet: Boolean = false
) {
    val colors = Kit.colors
    val logo = (tile as? TileUi.Service)?.let { kitLogoOf(it.name) }
    val fill = when {
        selected -> colors.pri
        tile is TileUi.Account -> tile.color.tile
        // The popup is brighter than the tile in the dark
        size == PopupTile -> colors.raised
        tile is TileUi.Plain || tile is TileUi.Letter && tile.isPlain -> colors.sf
        else -> colors.tb
    }
    val ink = when {
        selected -> colors.onpri
        tile is TileUi.Account -> tile.color.ink()
        isQuiet -> colors.on2
        else -> colors.on
    }
    Box(
        modifier = modifier
            .size(size)
            .background(fill, tileShape(size))
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        val iconSize = if (size == GridTile) KitSize.IconAdd else size * IconPart
        when (tile) {
            is TileUi.Icon -> TileIcon(tile.res, iconSize, ink)
            is TileUi.Plain -> TileIcon(tile.res, iconSize, ink)
            is TileUi.Account -> TileIcon(tile.res, iconSize, ink)
            is TileUi.Letter -> Letter(tile.text, size, ink)
            is TileUi.Service -> when {
                logo != null -> Logo(logo, size, selected)
                tile.fallback != null -> TileIcon(tile.fallback, iconSize, ink)
                else -> Letter(tile.name.trim().take(1).uppercase(), size, ink)
            }
        }
    }
}

/** `KitTile(TileUi.Plain(icon))`. */
@Composable
fun PlainTile(
    @DrawableRes icon: Int,
    modifier: Modifier = Modifier,
    size: Dp = KitSize.Tile,
    selected: Boolean = false
): Unit =
    KitTile(TileUi.Plain(icon), modifier, size, selected)

private fun tileShape(size: Dp): Shape = when (size) {
    KitSize.Tile -> KitRadius.Tile
    GridTile -> RoundedCornerShape(17.dp)
    PopupTile -> KitRadius.Row
    else -> RoundedCornerShape(size * (12f / KitSize.Tile.value))
}

private fun KitCardColor.ink(): Color = if (brand) Color.White else inkOn(tile) // kit-ok: ink on a brand

@Composable
private fun TileIcon(@DrawableRes res: Int, size: Dp, color: Color) {
    Image(
        painter = painterResource(res),
        contentDescription = null,
        modifier = Modifier.size(size),
        colorFilter = ColorFilter.tint(color),
    )
}

@Composable
private fun Logo(logo: KitLogo, tileSize: Dp, selected: Boolean) {
    val colors = Kit.colors
    val res = if (colors.isDark && !selected) logo.darkRes ?: logo.res else logo.res
    val tint = when {
        selected -> colors.onpri
        logo.tint == KitLogoTint.On -> colors.on
        logo.tint == KitLogoTint.WhiteInDark && colors.isDark -> colors.on
        else -> null
    }
    Image(
        painter = painterResource(res),
        contentDescription = null,
        modifier = Modifier.size(tileSize * logo.part),
        colorFilter = tint?.let { ColorFilter.tint(it) },
    )
}

/** 19 in a row, 26 in a popup, without the font size of the phone. */
@Composable
private fun Letter(text: String, size: Dp, color: Color) {
    val px = if (size >= PopupTile) PopupLetterSize else LetterSize
    BasicText(
        text = text,
        style = Kit.type.style(px, 1f, 1f, FontWeight.SemiBold, -.03f).copy(color = color), // kit-ok: the letter of 03
        maxLines = 1,
    )
}
