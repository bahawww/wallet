package com.ivy.ui.kit.component

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.model.TileUi

/** [selected] = pri/onpri. [isQuiet] = icon on2: below an empty CoinDent. Radius and icon follow [size]: 42 in rows, 58 in the category grid, 60 in a popup. Not read aloud. */
@Composable
fun KitTile(
    tile: TileUi,
    modifier: Modifier = Modifier,
    size: Dp = KitSize.Tile,
    selected: Boolean = false,
    isQuiet: Boolean = false
) {
    TODO("03 KitTile")
}

/** `KitTile(TileUi.Plain(icon))`. */
@Composable
fun PlainTile(
    @DrawableRes icon: Int,
    modifier: Modifier = Modifier,
    size: Dp = KitSize.Tile,
    selected: Boolean = false
) =
    KitTile(TileUi.Plain(icon), modifier, size, selected)
