package com.ivy.loans

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight // kit-ok: for Kit.type.style
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.component.KitTile

/** What stands on the small ticket of a person. [isQuiet] = a loan that is paid off. */
@Immutable
internal data class SlipText(
    val name: String,
    val progress: String?,
    val amount: String,
    val isQuiet: Boolean,
)

/** Sizes of the ticket head; [isNarrow] = a content of 340 or less. */
@Immutable
internal data class SlipSizes(val side: Dp, val gap: Dp)

internal fun slipSizes(isNarrow: Boolean): SlipSizes =
    if (isNarrow) SlipSizes(side = 14.dp, gap = 10.dp) else SlipSizes(side = 16.dp, gap = 14.dp)

private const val AmountSize = 18f
private const val AmountSpacing = -.035f
private const val AmountLine = 1.3f
private const val NameLines = 3

@Composable
private fun amountStyle(): TextStyle =
    Kit.type.style(AmountSize, Kit.type.k, AmountLine, FontWeight.SemiBold, AmountSpacing) // kit-ok: size of utang.md

/** The progress gets this much smaller before the amounts go below, as in the picture at 360 dp. */
private const val SmallestProgress = .88f
private const val ProgressStep = .01f

/** True when the amount of one of [slips] does not fit beside its name: then all amounts go below. */
@Composable
internal fun isSlipStacked(slips: ImmutableList<SlipText>, sizes: SlipSizes, width: Dp): Boolean {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val name = Kit.type.row
    val sub = Kit.type.sub
    val amount = amountStyle()
    fun widthOf(text: String, style: TextStyle): Dp =
        with(density) { measurer.measure(text, style, maxLines = 1).size.width.toDp() }
    val room = width - sizes.side * 2 - KitSize.Tile - sizes.gap * 2
    return slips.any {
        val progress = it.progress?.let { text -> widthOf(text, sub) * SmallestProgress } ?: 0.dp
        maxOf(widthOf(it.name, name), progress) + widthOf(it.amount, amount) > room
    }
}

/** The head of the small ticket: tile, name, progress and what is left. */
@Composable
internal fun SlipHead(slip: SlipText, sizes: SlipSizes, isStacked: Boolean, modifier: Modifier = Modifier) {
    val colors = Kit.colors
    val amount = @Composable {
        BasicText(
            text = slip.amount,
            style = amountStyle().copy(color = if (slip.isQuiet) colors.on2 else colors.on),
            maxLines = 1,
        )
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = sizes.side),
        horizontalArrangement = Arrangement.spacedBy(sizes.gap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KitTile(loanTile(slip.name))
        Column(Modifier.weight(1f)) {
            BasicText(
                text = slip.name,
                style = Kit.type.row.copy(color = colors.on),
                maxLines = NameLines,
                overflow = TextOverflow.Ellipsis,
            )
            slip.progress?.let {
                val sub = Kit.type.sub
                BasicText(
                    text = it,
                    style = sub.copy(color = colors.on2),
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(
                        minFontSize = sub.fontSize * SmallestProgress,
                        maxFontSize = sub.fontSize,
                        stepSize = sub.fontSize * ProgressStep,
                    ),
                )
            }
            if (isStacked) amount()
        }
        if (!isStacked) amount()
    }
}
