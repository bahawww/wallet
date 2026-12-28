package com.ivy.exchangerates

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight // kit-ok: weights of kurs.md
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ivy.wallet.domain.data.IvyCurrency
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitRadius
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.component.BigNumber
import com.ivy.ui.kit.component.BigUnit
import com.ivy.ui.kit.frame.kitCurrencyName
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.kitTween
import com.ivy.ui.kit.component.KitPill
import com.ivy.ui.kit.component.KitPillSize
import com.ivy.ui.kit.component.kitPressRow
import com.ivy.ui.kit.kitSymbol
import kotlinx.coroutines.delay

@Immutable
internal data class RatesView(
    /** The code of what is typed, and of the result. */
    val input: String,
    val output: String,
    val typed: String,
    val result: Double,
    val resultText: String,
    val isTyping: Boolean,
)

internal class RatesActions(
    val onType: () -> Unit,
    val onSwap: () -> Unit,
    val onSelect: (String) -> Unit,
    val onEdit: (String) -> Unit,
    val onRetry: () -> Unit,
)

@Composable
internal fun rateName(code: String): String {
    val crypto = if (IvyCurrency.isCrypto(code)) IvyCurrency.fromCode(code) else null
    return crypto?.name ?: kitCurrencyName(code)
}

@Composable
internal fun RatesHero(view: RatesView, actions: RatesActions, swap: () -> Float) {
    val name = rateName(view.output)
    BigNumber(
        value = view.result,
        label = name,
        // Not the onClick of BigNumber: it draws an arrow beside the label
        modifier = Modifier
            .clickable(
                interactionSource = null,
                indication = null,
                role = Role.Button,
                onClick = actions.onType,
            )
            .graphicsLayer {
                translationY = (1 - swap()) * HeroFrom.toPx()
                alpha = swap()
            },
        currency = view.output,
        unit = BigUnit.Symbol,
        bottom = HeroBottom,
        typed = view.resultText,
        hasCursor = false,
    )
}

/** What is typed, and the swap. */
@Composable
internal fun InputPill(view: RatesView, actions: RatesActions, swap: () -> Float) {
    val colors = Kit.colors
    val kb = Kit.type.kb
    val number = Kit.type.style(PillText, kb, TextLine, FontWeight.SemiBold, Tracking, tabular = true) // kit-ok: 20sb
    val spoken = stringResource(R.string.k3_rates_a11y_input, view.typed, rateName(view.input))
    val swapName = stringResource(R.string.k3_rates_swap)
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(
            Modifier
                .height(PillHeight)
                .background(colors.sf, RoundedCornerShape(PillHeight / 2)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier
                    .fillMaxHeight()
                    .clickable(interactionSource = null, indication = null, onClick = actions.onType)
                    .clearAndSetSemantics { contentDescription = spoken }
                    .padding(start = KitSize.Side)
                    .graphicsLayer {
                        translationY = (1 - swap()) * -PillFrom.toPx()
                        alpha = swap()
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(
                    text = kitSymbol(view.input),
                    style = number.copy(color = colors.on2, fontWeight = FontWeight.Medium), // kit-ok: kurs.md
                )
                Spacer(Modifier.width(SymbolGap * kb))
                BasicText(text = view.typed, style = number.copy(color = colors.on), maxLines = 1)
                Spacer(Modifier.width(CursorGap))
                Box(
                    Modifier
                        .size(CursorWidth, CursorHeight * kb)
                        // The place is always there
                        .drawBehind { if (view.isTyping) drawRect(colors.on) },
                )
            }
            Box(
                Modifier
                    .size(SwapWidth, PillHeight)
                    .clickable(
                        interactionSource = null,
                        indication = null,
                        role = Role.Button,
                        onClick = actions.onSwap,
                    )
                    .semantics { contentDescription = swapName },
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.kit_swap),
                    contentDescription = null,
                    modifier = Modifier
                        .size(SwapIcon)
                        .graphicsLayer { rotationZ = (1 - swap()) * -HalfTurn },
                    colorFilter = ColorFilter.tint(colors.on2),
                )
            }
        }
        ResultAnnouncement(view.resultText)
    }
}

/** TalkBack reads the result once the typing has stopped. */
@Composable
private fun ResultAnnouncement(result: String) {
    var spoken by remember { mutableStateOf(result) }
    LaunchedEffect(result) {
        delay(AnnounceAfter)
        spoken = result
    }
    Box(
        Modifier
            .size(1.dp)
            .semantics {
                liveRegion = LiveRegionMode.Polite
                contentDescription = spoken
            },
    )
}

@Composable
internal fun RateRow(rate: RateUi, isSelected: Boolean, onClick: () -> Unit, onPrice: () -> Unit) {
    val colors = Kit.colors
    val interaction = remember { MutableInteractionSource() }
    val name = rateName(rate.code)
    Row(
        Modifier
            .fillMaxWidth()
            .kitPressRow(interaction)
            .selectable(
                selected = isSelected,
                interactionSource = interaction,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .heightIn(min = RowHeight)
            .padding(vertical = RowPadding),
        horizontalArrangement = Arrangement.spacedBy(KitSize.RowGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SymbolTile(kitSymbol(rate.code), isSelected)
        Column(Modifier.weight(1f)) {
            BasicText(
                text = name,
                style = Kit.type.row.copy(color = colors.on),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            // An own code is its own name
            if (name != rate.code) BasicText(text = rate.code, style = Kit.type.sub.copy(color = colors.on2))
        }
        Price(rate, name, isSelected, onPrice)
    }
}

@Composable
private fun SymbolTile(symbol: String, isSelected: Boolean) {
    val colors = Kit.colors
    val fill by animateColorAsState(if (isSelected) colors.pri else colors.sf, kitTween(SelectMillis), label = "tile")
    val ink by animateColorAsState(if (isSelected) colors.onpri else colors.on, kitTween(SelectMillis), label = "ink")
    val shown = symbol.take(SymbolSizes.size)
    Box(
        Modifier
            .size(KitSize.Tile)
            .background(fill, KitRadius.Tile)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        val size = SymbolSizes[(shown.length - 1).coerceAtLeast(0)]
        BasicText(
            text = shown,
            style = Kit.type.style(size, 1f, 1f, FontWeight.SemiBold, Tracking) // kit-ok: without scale, kurs.md
                .copy(color = ink),
            maxLines = 1,
        )
    }
}

@Composable
private fun Price(rate: RateUi, name: String, isSelected: Boolean, onClick: () -> Unit) {
    val colors = Kit.colors
    val price = rate.price?.let { numberText(priceNumber(it, rate.isOwn), kitLocale()) }
        ?: stringResource(R.string.k3_common_no_rate)
    val spoken = stringResource(R.string.k3_rates_a11y_edit, name, price)
    Column(
        Modifier
            .drawBehind {
                if (isSelected) {
                    val side = PricePillSide.toPx()
                    val top = PricePillTop.toPx()
                    drawRoundRect(
                        color = colors.sf,
                        topLeft = Offset(-side, -top),
                        size = Size(size.width + 2 * side, size.height + 2 * top),
                        cornerRadius = CornerRadius(PricePillCorner.toPx()),
                    )
                }
            }
            .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = spoken },
        horizontalAlignment = Alignment.End,
    ) {
        BasicText(text = price, style = Kit.type.amount.copy(color = colors.on), maxLines = 1)
        if (rate.isOwn) {
            BasicText(text = stringResource(R.string.k3_rates_own), style = Kit.type.sub.copy(color = colors.on2))
        }
    }
}

/** No rates yet and none could be fetched. */
@Composable
internal fun RatesOffline(onRetry: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = OfflineTop),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BasicText(
            text = stringResource(R.string.k3_rates_offline),
            style = Kit.type.body.copy(color = Kit.colors.on, fontWeight = FontWeight.SemiBold), // kit-ok: kurs.md
        )
        Spacer(Modifier.height(OfflineGap))
        KitPill(stringResource(R.string.k3_common_retry), onRetry, size = KitPillSize.Big)
    }
}

internal val RowHeight = 62.dp
private const val PillText = 20
private const val TextLine = 1.3f
private const val Tracking = -.03f
private const val AnnounceAfter = 500L
private const val SelectMillis = 200
private const val HalfTurn = 180f
private val SymbolSizes = listOf(19, 16, 13, 11)
private val RowPadding = 9.dp
private val HeroFrom = 26.dp
private val HeroBottom = 14.dp
private val PillFrom = 18.dp
private val PillHeight = 50.dp
private val SymbolGap = 4.dp
private val CursorGap = 1.dp
private val CursorWidth = 2.dp
private val CursorHeight = 19.dp
private val SwapWidth = 52.dp
private val SwapIcon = 22.dp
private val PricePillSide = 11.dp
private val PricePillTop = 7.dp
private val PricePillCorner = 18.dp
private val OfflineTop = 190.dp
private val OfflineGap = 16.dp
