package com.ivy.trends

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ivy.design.system.FitAmountText
import com.ivy.design.system.belowSpending
import com.ivy.design.system.spending
import com.ivy.design.system.usualSpending
import com.ivy.legacy.ui.component.transaction.shortDate
import com.ivy.legacy.utils.format
import com.ivy.legacy.utils.hideZeroDecimalsOfIdr
import com.ivy.ui.R
import com.ivy.ui.chart.ChartFill
import com.ivy.ui.chart.ChartLine
import com.ivy.ui.chart.ChartPlot
import com.ivy.ui.chart.ChartPoint
import com.ivy.ui.chart.DottedLine
import com.ivy.ui.chart.LineChart
import com.ivy.ui.chart.rememberChartDrawing
import com.ivy.ui.component.NumberHeader
import com.ivy.ui.component.WalletCard
import java.time.LocalDate
import kotlinx.collections.immutable.persistentListOf

/**
 * What is spent on a usual day of the period, or what was spent on the day under the finger.
 * [heldAtFirst] is for screenshots.
 */
@Composable
internal fun SpendingSection(
    chart: SpendingChart,
    currency: String,
    modifier: Modifier = Modifier,
    heldAtFirst: Int? = null,
) {
    val spending = chart.spending
    var held by remember(chart) { mutableStateOf(heldAtFirst) }
    val day = held?.let(spending.days::getOrNull)
    // The setting changes every amount
    val decimals = hideZeroDecimalsOfIdr
    val widest = remember(spending, currency, decimals) {
        (spending.days.map { it.amount.format(currency) } + averageText(spending.averagePerDay, currency))
            .maxBy { it.length }
    }
    Column(modifier) {
        SpendingHeader(
            label = day?.let { nameOf(it, spending.today) } ?: stringResource(R.string.trends_average_per_day),
            amount = day?.amount?.format(currency) ?: averageText(spending.averagePerDay, currency),
            widest = widest
        )
        WalletCard {
            SpendingLine(
                chart = chart,
                held = held,
                description = descriptionOf(spending, currency),
                onHold = { held = it }
            )
        }
    }
}

@Composable
internal fun SpendingHeader(label: String, amount: String, modifier: Modifier = Modifier, widest: String = amount) {
    NumberHeader(
        modifier = modifier.padding(top = 20.dp, bottom = 20.dp),
        label = label
    ) { style, place ->
        FitAmountText(
            modifier = place,
            text = amount,
            style = style,
            fitText = widest
        )
    }
}

@Composable
private fun SpendingLine(chart: SpendingChart, held: Int?, description: String, onHold: (Int?) -> Unit) {
    val spending = chart.spending
    val days = spending.days
    val colors = MaterialTheme.colorScheme
    val lines = remember(chart, colors) {
        if (days.isEmpty()) persistentListOf() else persistentListOf(ChartLine(chart.line, colors.spending))
    }
    val average = remember(chart, colors) {
        chart.averageHeight?.let {
            DottedLine(persistentListOf(ChartPoint(DottedFrom, it), ChartPoint(1f, it)), colors.usualSpending)
        }
    }
    val selected = held ?: days.lastIndex
    LineChart(
        modifier = Modifier.semantics {
            contentDescription = description
            role = Role.Image
        },
        lines = lines,
        selected = selected.coerceAtLeast(0),
        plot = Plot,
        ring = colors.surfaceContainerLow,
        drawing = rememberChartDrawing("trends_days", version = spending.from to spending.to),
        // A period that is still to come has no line, and nothing to read
        onRead = { x ->
            onHold(x?.takeIf { days.isNotEmpty() }?.let { indexAt(it, spending.count).coerceAtMost(days.lastIndex) })
        },
        dotted = average,
        fill = remember(chart, colors) {
            // The days to come are drawn as if they were usual ones
            ChartFill(colors.belowSpending, endHeight = chart.averageHeight).takeIf { days.isNotEmpty() }
        }
    ) {
        val sameMonth = spending.from.withDayOfMonth(1) == spending.to.withDayOfMonth(1)
        val date = shortDate()
        val start = spending.from.format(shortDate(year = spending.from.year != spending.to.year))
        fun nameOf(day: LocalDate): String = if (sameMonth) day.dayOfMonth.toString() else day.format(date)
        val ends = remember(spending, date) {
            listOf(AxisName(0f, start), AxisName(1f, nameOf(spending.to))).takeIf { spending.count > 1 }.orEmpty()
        }
        ChartAxis(
            held = days.getOrNull(selected)?.let { AxisName(placeOf(selected, spending.count), nameOf(it.from)) },
            inset = 16.dp,
            names = { _, _ -> ends }
        )
    }
}

/** Today, yesterday, or the day of the week and the date. A long period has more than one day here. */
@Composable
private fun nameOf(day: DaySpending, today: LocalDate): String {
    val year = day.from.year != today.year
    return when {
        day.from != day.to -> "${day.from.format(shortDate())} - ${day.to.format(shortDate(year = year))}"
        day.from == today -> stringResource(R.string.today)
        day.from == today.minusDays(1) -> stringResource(R.string.yesterday)
        else -> day.from.format(shortDate(weekday = true, year = year))
    }
}

/** What the line shows, for screen readers. */
@Composable
private fun descriptionOf(spending: Spending, currency: String): String {
    val total = "${stringResource(R.string.expenses)}: ${spending.total.format(currency)}"
    val highest = spending.highest?.takeIf { it.amount > 0.0 && spending.isPerDay } ?: return total
    val average = "${stringResource(R.string.trends_average_per_day)}: ${averageText(spending.averagePerDay, currency)}"
    val most = stringResource(
        R.string.trends_highest_day,
        highest.amount.format(currency),
        highest.from.format(shortDate())
    )
    return "$total. $average. $most"
}

private val Plot = ChartPlot(height = 132.dp, top = 14.dp, bottom = 16.dp)

/** The first dot is whole, not cut by the edge of the card. */
private const val DottedFrom = 0.01f
