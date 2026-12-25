package com.ivy.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.ivy.design.system.FitAmountText
import com.ivy.design.system.HiddenAmount
import com.ivy.design.system.PartsOfTotal
import com.ivy.design.system.action
import com.ivy.design.system.bigNumber
import com.ivy.design.system.hero
import com.ivy.design.system.heroAccent
import com.ivy.design.system.heroDots
import com.ivy.design.system.pairNumber
import com.ivy.design.system.partOfTotal
import com.ivy.design.system.rowDetail
import com.ivy.design.system.tabularNumbers
import com.ivy.legacy.ui.component.PartOfTotal
import com.ivy.legacy.ui.component.stripOf
import com.ivy.legacy.ui.component.transaction.Minus
import com.ivy.legacy.ui.component.transaction.shortDate
import com.ivy.legacy.utils.format
import com.ivy.ui.R
import com.ivy.ui.chart.ChartLine
import com.ivy.ui.chart.ChartPlot
import com.ivy.ui.chart.ChartPoint
import com.ivy.ui.chart.DottedLine
import com.ivy.ui.chart.LineChart
import com.ivy.ui.chart.rememberChartDrawing
import com.ivy.ui.component.NumberHeader
import com.ivy.ui.component.OnBluePaper
import com.ivy.ui.component.PartsStrip
import com.ivy.ui.component.StripPart
import com.ivy.ui.component.TopBarHeight
import com.ivy.ui.component.bluePaper
import java.util.UUID
import kotlin.math.abs
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * The blue panel: what there is, where it is, and how fast it is spent. It reaches behind the bar and
 * the status bar. [heldPoint] is the point of the chart that is read at the start, for screenshots.
 */
@Composable
internal fun HomePanel(
    state: HomeState,
    width: Dp,
    onBalanceClick: () -> Unit,
    onAccountClick: (UUID) -> Unit,
    onOtherAccountsClick: () -> Unit,
    onAddAccount: () -> Unit,
    onHeaderHeight: (Int) -> Unit,
    modifier: Modifier = Modifier,
    heldPoint: Int? = null,
) {
    val currency = state.baseData.baseCurrency
    val amountText = { amount: Double -> if (state.hideBalance) HiddenAmount else amount.shown(currency) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .bluePaper()
            .statusBarsPadding()
            // The panel has its place before the numbers are known, so nothing jumps when they come
            .graphicsLayer { alpha = if (state.isLoading) 0f else 1f }
            .padding(top = TopBarHeight, bottom = 24.dp)
    ) {
        OnBluePaper {
            NumberHeader(
                modifier = Modifier
                    .testTag("home_balance")
                    .onSizeChanged { onHeaderHeight(it.height) }
                    .padding(start = 16.dp, top = 16.dp, end = 16.dp),
                label = stringResource(R.string.total_balance),
                currency = currency,
                onClick = onBalanceClick,
                // White on blue looks bolder than it is
                style = MaterialTheme.typography.bigNumber.copy(fontWeight = FontWeight(450))
            ) { style, place ->
                FitAmountText(
                    // Large digits have space at their start. This puts them in line with the label
                    modifier = place.offset(x = (-2).dp),
                    text = amountText(state.balance),
                    style = style
                )
            }
            AccountsStrip(
                modifier = Modifier.padding(start = 24.dp, top = 14.dp, end = 24.dp),
                parts = state.parts
            )
            AccountsLegend(
                modifier = Modifier.padding(horizontal = 18.dp),
                parts = state.parts,
                isEmpty = !state.hasTransactions,
                width = width,
                currency = currency,
                amountText = amountText,
                onAccountClick = onAccountClick,
                onOtherAccountsClick = onOtherAccountsClick,
                onAddAccount = onAddAccount
            )
            SpendingChart(
                spending = state.spending,
                isEmpty = !state.hasTransactions,
                amountText = amountText,
                heldPoint = heldPoint
            )
        }
    }
}

@Composable
private fun AccountsStrip(parts: ImmutableList<PartOfTotal>, modifier: Modifier = Modifier) {
    val strip = stripOf(parts)
    PartsStrip(
        modifier = modifier,
        parts = if (strip.any { it.share > 0f }) {
            strip
        } else {
            persistentListOf(StripPart(key = "", share = 1f, color = MaterialTheme.colorScheme.atRest))
        }
    )
}

@Composable
private fun AccountsLegend(
    parts: ImmutableList<PartOfTotal>,
    isEmpty: Boolean,
    width: Dp,
    currency: String,
    amountText: (Double) -> String,
    onAccountClick: (UUID) -> Unit,
    onOtherAccountsClick: () -> Unit,
    onAddAccount: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val names = parts.map { it.name ?: stringResource(R.string.other) }
    val amounts = parts.map { amountText(it.amount) }
    // With four accounts the user knows how to add one
    val offersAccount = isEmpty && parts.size < PartsOfTotal
    val count = parts.size + if (offersAccount) 1 else 0
    val isOneRow = if (offersAccount) {
        count <= 2
    } else {
        // Hidden amounts are shorter, and nothing may move when they are shown
        fitInOneRow(names, amounts = parts.map { it.amount.shown(currency) }, width = width)
    }
    val columns = if (isOneRow) count else 2
    val colors = MaterialTheme.colorScheme
    Column(modifier = modifier.heightIn(min = LegendHeight)) {
        for (start in 0 until count step columns.coerceAtLeast(1)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (index in start until start + columns) {
                    val place = if (isOneRow) Modifier else Modifier.weight(1f)
                    val part = parts.getOrNull(index)
                    when {
                        part != null -> LegendItem(
                            modifier = place,
                            name = names[index],
                            amount = amounts[index],
                            color = if (isEmpty) colors.atRest else colors.partOfTotal(index),
                            onClick = {
                                if (part.name == null) onOtherAccountsClick() else onAccountClick(part.accounts.first())
                            }
                        )

                        index < count -> AddAccount(modifier = place, onClick = onAddAccount)
                        else -> Spacer(place)
                    }
                }
            }
        }
    }
}

/** Large text and long amounts need two columns. */
@Composable
private fun fitInOneRow(names: List<String>, amounts: List<String>, width: Dp): Boolean {
    val density = LocalDensity.current
    if ((width - 48.dp) / density.fontScale < MinRowWidth) return false
    val measurer = rememberTextMeasurer()
    val nameStyle = legendName()
    val amountStyle = legendAmount()
    return remember(names, amounts, width, density, nameStyle, amountStyle) {
        with(density) {
            fun widthOf(text: String, style: TextStyle) =
                measurer.measure(text = text, style = style, maxLines = 1, softWrap = false).size.width.toDp()

            val items = names.indices.map { index ->
                maxOf(
                    LegendDot + LegendDotGap + widthOf(names[index], nameStyle),
                    widthOf(amounts[index], amountStyle)
                ) + LegendItemSides * 2
            }
            items.fold(0.dp, Dp::plus) <= width - 36.dp
        }
    }
}

@Composable
private fun LegendItem(
    name: String,
    amount: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = LegendHeight)
            .padding(start = LegendItemSides, top = 10.dp, end = LegendItemSides, bottom = 8.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(LegendDotGap),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(LegendDot)
                    .background(color, CircleShape)
            )
            Text(
                text = name,
                style = legendName(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        FitAmountText(text = amount, style = legendAmount())
    }
}

@Composable
private fun AddAccount(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = LegendHeight)
            .padding(horizontal = LegendItemSides),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            modifier = Modifier.size(20.dp),
            painter = painterResource(R.drawable.ic_add),
            contentDescription = null
        )
        Text(
            text = stringResource(R.string.add_account),
            style = MaterialTheme.typography.action.copy(fontSize = 14.5.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** The spending of the period next to the usual one. The numbers below follow the finger on the chart. */
@Composable
private fun SpendingChart(
    spending: Spending?,
    isEmpty: Boolean,
    amountText: (Double) -> String,
    heldPoint: Int?,
) {
    var held by remember(spending) { mutableStateOf(heldPoint) }
    val colors = MaterialTheme.colorScheme
    val lines = remember(spending, isEmpty, colors) {
        val line = spending?.line?.takeIf { it.isNotEmpty() && !isEmpty }
        if (line == null) persistentListOf() else persistentListOf(ChartLine(line, colors.heroAccent))
    }
    val dots = when {
        isEmpty -> LineAtRest
        else -> spending?.usualLine?.takeIf { it.isNotEmpty() }
    }
    LineChart(
        modifier = Modifier.padding(vertical = 10.dp),
        lines = lines,
        selected = held ?: spending?.line?.lastIndex?.coerceAtLeast(0) ?: 0,
        plot = Plot,
        ring = colors.hero,
        drawing = rememberChartDrawing(
            chart = "home",
            // A new period is a new line. A new transaction only changes the one that is there
            version = spending?.takeIf { lines.isNotEmpty() }?.let { it.from to it.to }
        ),
        onRead = { x -> held = if (lines.isEmpty()) null else x?.let { spending?.indexAt(it) } },
        dotted = dots?.let { DottedLine(it, colors.heroDots) }
    )

    val shown = held?.let { spending?.points?.getOrNull(it) }
    val point = shown ?: spending?.latest
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        FooterNumber(
            modifier = Modifier.weight(1f),
            label = if (shown == null) {
                stringResource(R.string.home_spent)
            } else {
                val otherYear = shown.date.year != spending?.today?.year
                stringResource(R.string.to_date, shown.date.format(shortDate(year = otherYear)))
            },
            number = amountText(point?.total ?: 0.0)
        )
        point?.usual?.takeIf { !isEmpty }?.let {
            FooterNumber(
                modifier = Modifier.weight(1f),
                label = stringResource(R.string.home_usually),
                number = amountText(it),
                align = Alignment.End
            )
        }
    }
}

@Composable
private fun FooterNumber(
    label: String,
    number: String,
    modifier: Modifier = Modifier,
    align: Alignment.Horizontal = Alignment.Start,
) {
    Column(modifier = modifier, horizontalAlignment = align) {
        Text(
            text = label,
            style = MaterialTheme.typography.rowDetail.copy(fontSize = 14.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        FitAmountText(text = number, style = MaterialTheme.typography.pairNumber)
    }
}

@Composable
private fun legendName(): TextStyle = MaterialTheme.typography.rowDetail.copy(fontSize = 13.sp)

@Composable
private fun legendAmount(): TextStyle = MaterialTheme.typography.rowDetail
    .copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.02).em)
    .tabularNumbers()

/** An account can be in debt, and its minus is as wide as the one of the transactions. */
internal fun Double.shown(currency: String): String =
    (if (this < 0) Minus else "") + abs(this).format(currency)

// Nothing is recorded yet: a quiet line that only shows what will be here
private val LineAtRest = persistentListOf(
    ChartPoint(x = 0f, height = 0f),
    ChartPoint(x = 0.45f, height = 16f / 104f),
    ChartPoint(x = 1f, height = 54f / 104f)
)

/** A part of something that is not there yet. */
private val ColorScheme.atRest: Color
    get() = heroDots.copy(alpha = 0.38f)

private val Plot = ChartPlot(height = 122.dp, top = 10.dp, bottom = 8.dp)
private val LegendHeight = 58.dp
private val LegendItemSides = 6.dp
private val LegendDot = 8.dp
private val LegendDotGap = 5.dp
private val MinRowWidth = 300.dp
