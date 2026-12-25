package com.ivy.trends

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.ivy.design.system.FitAmountText
import com.ivy.design.system.HiddenAmount
import com.ivy.design.system.belowSpending
import com.ivy.design.system.cardNumber
import com.ivy.design.system.exactHeight
import com.ivy.design.system.growsLess
import com.ivy.design.system.incomeLine
import com.ivy.design.system.numberLabel
import com.ivy.design.system.pairNumber
import com.ivy.design.system.rowAmount
import com.ivy.design.system.spending
import com.ivy.design.system.tabularNumbers
import com.ivy.legacy.ui.component.transaction.Minus
import com.ivy.legacy.ui.component.transaction.shortDate
import com.ivy.legacy.utils.format
import com.ivy.legacy.utils.hideZeroDecimalsOfIdr
import com.ivy.ui.R
import com.ivy.ui.chart.ChartFill
import com.ivy.ui.chart.ChartLine
import com.ivy.ui.chart.ChartPlot
import com.ivy.ui.chart.LineChart
import com.ivy.ui.chart.rememberChartDrawing
import com.ivy.ui.component.WalletCard
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf


/** The total balance at the end of every month. [heldAtFirst] is for screenshots. */
@Composable
internal fun BalanceCard(
    charts: TrendsContent.Charts,
    range: TrendsRange,
    modifier: Modifier = Modifier,
    heldAtFirst: Int? = null,
) {
    val chart = charts.months
    val colors = MaterialTheme.colorScheme
    var held by remember(chart) { mutableStateOf(heldAtFirst) }
    val selected = held ?: chart.months.lastIndex
    val month = chart.months[selected]

    fun amountOf(month: MonthTrend): String = when {
        charts.hideBalance -> HiddenAmount
        month.balance < 0 -> Minus + abs(month.balance).format(charts.currency)
        else -> month.balance.format(charts.currency)
    }

    val label = if (selected == chart.months.lastIndex) {
        stringResource(R.string.total_balance)
    } else {
        stringResource(R.string.trends_balance_end_of, endOf(month, chart))
    }
    WalletCard(modifier) {
        Column(Modifier.padding(start = 16.dp, top = 18.dp, end = 16.dp)) {
            CardLabel(label)
            val style = MaterialTheme.typography.cardNumber.growsLess()
            FitAmountText(
                modifier = Modifier
                    .fillMaxWidth()
                    .exactHeight(style),
                text = amountOf(month),
                style = style,
                fitText = widestAmount(charts, ::amountOf)
            )
        }
        MonthLines(
            name = "trends_balance",
            range = range,
            months = chart.months,
            lines = remember(chart, colors) { persistentListOf(ChartLine(chart.balance, colors.spending)) },
            selected = selected,
            description = descriptionOf(charts, stringResource(R.string.total_balance), ::amountOf),
            onHold = { held = it }
        )
    }
}

/** What came in and what was spent in every month. [heldAtFirst] is for screenshots. */
@Composable
internal fun FlowCard(
    charts: TrendsContent.Charts,
    range: TrendsRange,
    modifier: Modifier = Modifier,
    heldAtFirst: Int? = null,
) {
    val chart = charts.months
    val colors = MaterialTheme.colorScheme
    var held by remember(chart) { mutableStateOf(heldAtFirst) }
    val selected = held ?: chart.months.lastIndex
    val month = chart.months[selected]
    val label = nameOf(month, chart)
    val income = stringResource(R.string.income)
    val expenses = stringResource(R.string.expenses)

    fun incomeOf(month: MonthTrend): String =
        if (chart.income == null) HiddenAmount else month.income.format(charts.currency)

    fun expenseOf(month: MonthTrend): String = month.expense.format(charts.currency)

    WalletCard(modifier) {
        Column(Modifier.padding(start = 16.dp, top = 18.dp, end = 16.dp)) {
            CardLabel(label)
            Row(
                modifier = Modifier.padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(28.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                FlowAmount(
                    modifier = Modifier.weight(1f, fill = false),
                    label = income,
                    amount = incomeOf(month),
                    widest = widestAmount(charts, ::incomeOf),
                    // Its line is hidden too
                    color = colors.incomeLine.takeIf { chart.income != null }
                )
                FlowAmount(
                    modifier = Modifier.weight(1f, fill = false),
                    label = expenses,
                    amount = expenseOf(month),
                    widest = widestAmount(charts, ::expenseOf),
                    color = colors.spending
                )
            }
        }
        MonthLines(
            name = "trends_flow",
            range = range,
            months = chart.months,
            lines = remember(chart, colors) {
                val spent = ChartLine(chart.expenses, colors.spending)
                chart.income?.let { persistentListOf(spent, ChartLine(it, colors.incomeLine)) }
                    ?: persistentListOf(spent)
            },
            selected = selected,
            description = descriptionOf(charts, "$income, $expenses") { "${incomeOf(it)}, ${expenseOf(it)}" },
            onHold = { held = it }
        )
    }
}

@Composable
internal fun AverageCard(average: Double, currency: String, modifier: Modifier = Modifier) {
    WalletCard(modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp)
                .semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                modifier = Modifier.weight(1f),
                text = stringResource(R.string.trends_average_spending),
                style = MaterialTheme.typography.numberLabel.copy(lineBreak = LineBreak.Heading),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FitAmountText(text = averageText(average, currency), style = MaterialTheme.typography.rowAmount)
        }
    }
}

/** The lines and the names of the months. The first line has a fill. */
@Composable
private fun MonthLines(
    name: String,
    range: TrendsRange,
    months: ImmutableList<MonthTrend>,
    lines: ImmutableList<ChartLine>,
    selected: Int,
    description: String,
    onHold: (Int?) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val sides = with(LocalDensity.current) { Plot.sides.toPx() }
    var width by remember { mutableIntStateOf(1) }
    LineChart(
        modifier = Modifier
            .onSizeChanged { width = it.width.coerceAtLeast(1) }
            .semantics {
                contentDescription = description
                role = Role.Image
            },
        lines = lines,
        selected = selected,
        plot = Plot,
        ring = colors.surfaceContainerLow,
        drawing = rememberChartDrawing(name, version = range),
        onRead = { x -> onHold(x?.let { indexAt(it, months.size, sides / width) }) },
        fill = remember(colors) { ChartFill(colors.belowSpending) }
    ) {
        val locale = LocalConfiguration.current.locales[0]
        ChartAxis(
            held = AxisName(placeOf(selected, months.size), shortName(months[selected], locale)),
            inset = 8.dp,
            sides = Plot.sides,
            names = remember(months, locale) {
                { room, roomOf -> monthNames(months, locale, room, roomOf) }
            }
        )
    }
}

/** As many months as have room for their name, or years when the history is long. */
private fun monthNames(
    months: List<MonthTrend>,
    locale: Locale,
    width: Float,
    roomOf: (String) -> Float,
): List<AxisName> {
    val widest = months.takeLast(Year).maxOf { roomOf(shortName(it, locale)) }
    val step = nameStep(months.size, distance = width * placeOf(1, months.size), name = widest)
    return (months.lastIndex downTo 0 step step).map { index ->
        val month = months[index]
        AxisName(
            x = placeOf(index, months.size),
            text = if (step < Year) shortName(month, locale) else month.month.year.toString()
        )
    }
}

private fun shortName(month: MonthTrend, locale: Locale): String =
    month.month.format(DateTimeFormatter.ofPattern("LLL", locale)).replaceFirstChar { it.titlecase(locale) }

/** [color] is that of its line, if it is there. */
@Composable
private fun FlowAmount(
    label: String,
    amount: String,
    widest: String,
    color: Color?,
    modifier: Modifier = Modifier,
) {
    val style = MaterialTheme.typography.pairNumber.copy(
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.01).em
    )
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    // What is next to it stays in its place when the amount changes
    val width = remember(widest, style, density) {
        with(density) { measurer.measure(widest, style.tabularNumbers(), maxLines = 1).size.width.toDp() }
    }
    Column(modifier.semantics(mergeDescendants = true) {}) {
        val labelStyle = MaterialTheme.typography.numberLabel.copy(fontSize = 14.sp, lineHeight = 18.sp)
        Row(
            modifier = Modifier.exactHeight(labelStyle),
            verticalAlignment = Alignment.CenterVertically
        ) {
            color?.let {
                Spacer(
                    Modifier
                        .padding(end = 7.dp)
                        .size(9.dp)
                        .background(it, CircleShape)
                )
            }
            Text(
                text = label,
                style = labelStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        FitAmountText(
            modifier = Modifier
                .widthIn(min = width)
                .exactHeight(style),
            text = amount,
            style = style,
            fitText = widest
        )
    }
}

@Composable
private fun CardLabel(text: String) {
    val style = MaterialTheme.typography.numberLabel
    Text(
        modifier = Modifier.exactHeight(style),
        text = text,
        style = style,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

/** Sizes the digits, so that they keep their size from one month to the next. */
@Composable
private fun widestAmount(charts: TrendsContent.Charts, amountOf: (MonthTrend) -> String): String {
    // The setting changes every amount
    val decimals = hideZeroDecimalsOfIdr
    return remember(charts, decimals) { charts.months.months.map(amountOf).maxBy { it.length } }
}

/** What the lines show, for screen readers: they can't hold a finger on them. */
@Composable
private fun descriptionOf(charts: TrendsContent.Charts, title: String, amountOf: (MonthTrend) -> String): String {
    val locale = LocalConfiguration.current.locales[0]
    val decimals = hideZeroDecimalsOfIdr
    return remember(charts, title, locale, decimals) {
        "$title. " + charts.months.months.takeLast(Year).joinToString(separator = ". ") {
            "${shortName(it, locale)}: ${amountOf(it)}"
        }
    }
}

/** An average is rarely whole, so it is rounded where the user does not want to see decimals. */
internal fun averageText(average: Double, currency: String): String {
    val rounds = hideZeroDecimalsOfIdr && currency == "IDR"
    return (if (rounds) round(average) else average).format(currency)
}

/** A month that starts on the 1st has a name, another one has its first and last day. */
@Composable
private fun nameOf(month: MonthTrend, chart: MonthsChart): String {
    if (month.from.dayOfMonth != 1) return "${month.from.format(shortDate())} - ${endOf(month, chart)}"
    val locale = LocalConfiguration.current.locales[0]
    return month.from.format(monthFormat("LLLL", year = !isThisYear(month.to, chart)))
        .replaceFirstChar { it.titlecase(locale) }
}

/** The month or its last day, as a part of a sentence. */
@Composable
private fun endOf(month: MonthTrend, chart: MonthsChart): String {
    val year = !isThisYear(month.to, chart)
    return month.to.format(
        if (month.from.dayOfMonth == 1) monthFormat("MMMM", year) else shortDate(year = year)
    )
}

private fun isThisYear(date: LocalDate, chart: MonthsChart): Boolean = date.year == chart.months.last().to.year

@Composable
private fun monthFormat(pattern: String, year: Boolean): DateTimeFormatter {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale, pattern, year) {
        DateTimeFormatter.ofPattern(
            if (year) DateFormat.getBestDateTimePattern(locale, "yMMMM") else pattern,
            locale
        )
    }
}

private val Plot = ChartPlot(height = 150.dp, top = 16.dp, bottom = 28.dp, sides = 24.dp)
