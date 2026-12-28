package com.ivy.piechart

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.ivy.legacy.ui.kit.categoryTile
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.benda.CoinDent
import com.ivy.ui.kit.benda.CoinStack
import com.ivy.ui.kit.benda.coinCount
import com.ivy.ui.kit.benda.coinUnit
import com.ivy.ui.kit.benda.rememberCoinDrop
import com.ivy.ui.kit.component.KitTile
import com.ivy.ui.kit.frame.HiddenDots
import com.ivy.ui.kit.frame.LocalAmountsHidden
import com.ivy.ui.kit.frame.LocalBaseCurrency
import com.ivy.ui.kit.frame.LocalIncomeHidden
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.frame.spokenMoney
import com.ivy.ui.kit.kitFade
import com.ivy.ui.kit.kitShort
import com.ivy.ui.kit.model.TileUi
import kotlinx.collections.immutable.ImmutableList

private val WidestColumn = 104.dp
private val WidestStack = 64.dp
private val StackGap = 10.dp
private val DentGap = 20.dp

/** From this many columns on the stack and the tile leave air in their column. */
private const val CrowdedColumns = 6
private const val StackPart = .86f
private const val TilePart = .8f
private const val Faded = .35f
private const val SelectMillis = 300

/** A stack of coins for each category, with its tile. A tap on a column selects it. */
@Composable
internal fun CoinColumns(
    parts: ImmutableList<ChartPart>,
    selectedKey: String?,
    label: String,
    isIncome: Boolean,
    hasDropped: Boolean,
    onDrop: () -> Unit,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val unit = coinUnit(parts.maxOf { it.amount })
    val isHidden = LocalAmountsHidden.current || isIncome && LocalIncomeHidden.current
    val coin = if (isHidden) HiddenDots else kitShort(unit, LocalBaseCurrency.current, kitLocale())
    val description = stringResource(R.string.k3_insight_a11y_coins, label, spokenMoney(coin))
    val time = rememberCoinDrop(play = !hasDropped, stacks = parts.size)
    val drop by rememberUpdatedState(onDrop)
    LaunchedEffect(Unit) { drop() }

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .semantics { contentDescription = description }
    ) {
        val column = min(WidestColumn, maxWidth / parts.size)
        val isCrowded = parts.size >= CrowdedColumns
        val widestStack = min(WidestStack, if (isCrowded) column * StackPart else column)
        val widestTile = min(KitSize.Tile, if (isCrowded) column * TilePart else column)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            parts.forEachIndexed { index, part ->
                CoinColumn(
                    part = part,
                    isIncome = isIncome,
                    width = column,
                    isSelected = part.key == selectedKey,
                    isFaded = selectedKey != null && part.key != selectedKey,
                    tileSize = widestTile,
                    onClick = { onSelect(part.key) }
                ) {
                    CoinStack(
                        count = coinCount(part.amount, unit),
                        index = index,
                        dark = Kit.colors.isDark,
                        modifier = Modifier.width(widestStack),
                        time = time
                    )
                }
            }
        }
    }
}

@Composable
private fun CoinColumn(
    part: ChartPart,
    isIncome: Boolean,
    width: Dp,
    isSelected: Boolean,
    isFaded: Boolean,
    tileSize: Dp,
    onClick: () -> Unit,
    stack: @Composable () -> Unit,
) {
    val alpha by animateFloatAsState(if (isFaded) Faded else 1f, kitFade(SelectMillis), label = "coins")
    val said = stringResource(
        R.string.k3_common_pair,
        partName(part),
        spokenMoney(money(part.amount, isIncome = isIncome))
    )
    Column(
        modifier = Modifier
            .width(width)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .semantics {
                contentDescription = said
                selected = isSelected
            }
            // The shadow of a stack is wider than its column
            .graphicsLayer {
                this.alpha = alpha
                compositingStrategy = CompositingStrategy.ModulateAlpha
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        stack()
        Spacer(Modifier.height(StackGap))
        KitTile(partTile(part), size = tileSize)
    }
}

/** The empty places of the stacks, over the tiles of the first categories. */
@Composable
internal fun CoinDents(icons: ImmutableList<String?>, modifier: Modifier = Modifier) {
    val tiles = if (icons.isEmpty()) {
        listOf(TileUi.Icon(R.drawable.kit_cat_question))
    } else {
        icons.map { categoryTile(it) }
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val column = min(WidestColumn, maxWidth / tiles.size)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            tiles.forEach { tile ->
                Column(Modifier.width(column), horizontalAlignment = Alignment.CenterHorizontally) {
                    CoinDent(Kit.colors.isDark)
                    Spacer(Modifier.height(DentGap))
                    KitTile(tile, isQuiet = true)
                }
            }
        }
    }
}
