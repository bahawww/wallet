package com.ivy.trends

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.ivy.design.system.FitAmountText
import com.ivy.design.system.cardNumber
import com.ivy.design.system.divider
import com.ivy.design.system.growsLess
import com.ivy.design.system.numberLabel
import com.ivy.design.system.pairNumber
import com.ivy.design.system.rowAmount
import com.ivy.design.system.tabularNumbers
import com.ivy.legacy.ui.component.transaction.Minus
import com.ivy.legacy.ui.component.transaction.shortDate
import com.ivy.legacy.utils.format
import com.ivy.legacy.utils.hideZeroDecimalsOfIdr
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.component.ConnectedChoice
import com.ivy.ui.component.EmptyState
import com.ivy.ui.component.LoadingState
import com.ivy.ui.component.NumberHeader
import com.ivy.ui.component.PrimaryButton
import com.ivy.ui.component.TabBottomSpace
import com.ivy.ui.component.TabScaffold
import com.ivy.ui.component.WalletCard
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.round

private const val HiddenAmount = "****"
private const val LoadingPart = 0.5f

/** The second page of the analysis: how spending and the balance change over time. */
@Composable
fun TrendsPage(pages: @Composable () -> Unit) {
    val viewModel: TrendsViewModel = screenScopedViewModel()
    TrendsUi(state = viewModel.uiState(), pages = pages, onEvent = viewModel::onEvent)
}

@Composable
internal fun TrendsUi(
    state: TrendsState,
    pages: @Composable () -> Unit,
    onEvent: (TrendsEvent) -> Unit,
    listState: LazyListState = rememberLazyListState(),
) {
    TabScaffold(title = stringResource(R.string.analysis)) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(
                start = 16.dp,
                top = innerPadding.calculateTopPadding(),
                end = 16.dp,
                bottom = innerPadding.calculateBottomPadding() + TabBottomSpace
            )
        ) {
            item(key = "pages") { pages() }
            when (val content = state.content) {
                TrendsContent.Loading -> item(key = "loading") {
                    LoadingState(Modifier.fillParentMaxHeight(LoadingPart))
                }

                TrendsContent.Empty -> item(key = "empty") {
                    EmptyState(
                        icon = R.drawable.ic_line_trend_up,
                        title = stringResource(R.string.trends_empty),
                        text = stringResource(R.string.trends_empty_text)
                    )
                }

                is TrendsContent.Failed -> item(key = "failed") {
                    EmptyState(
                        icon = R.drawable.ic_line_trend_up,
                        title = stringResource(R.string.trends_failed),
                        text = content.message
                    ) {
                        PrimaryButton(
                            text = stringResource(R.string.trends_retry),
                            onClick = { onEvent(TrendsEvent.Retry) }
                        )
                    }
                }

                is TrendsContent.Chart -> charts(state, content, onEvent)
            }
        }
    }
}

private fun LazyListScope.charts(
    state: TrendsState,
    chart: TrendsContent.Chart,
    onEvent: (TrendsEvent) -> Unit,
) {
    val month = state.month ?: chart.months.lastIndex
    val onSelect = { index: Int? -> onEvent(TrendsEvent.SelectMonth(index)) }
    item(key = "days") {
        DaySpending(
            days = chart.days,
            currency = chart.currency,
            held = state.day?.coerceAtMost(chart.days.today),
            onRead = { onEvent(TrendsEvent.ReadDay(it)) }
        )
    }
    item(key = "range") {
        ConnectedChoice(
            modifier = Modifier.padding(top = 28.dp),
            options = TrendsRange.entries,
            selected = state.range,
            onSelect = { onEvent(TrendsEvent.SelectRange(it)) },
            label = { range ->
                range.months?.let { pluralStringResource(R.plurals.trends_months, it, it) }
                    ?: stringResource(R.string.trends_all)
            }
        )
    }
    // The mark of the selected month does not slide from one range to another
    item(key = "balance") {
        key(state.range) { BalanceCard(chart, month, onSelect) }
    }
    item(key = "flow") {
        key(state.range) { FlowCard(chart, month, onSelect) }
    }
}

@Composable
private fun DaySpending(days: DayTrend, currency: String, held: Int?, onRead: (Int?) -> Unit) {
    val date = shortDate()
    val average = averageText(days.average, currency)
    val averageLabel = stringResource(R.string.trends_average_per_day)
    val widest = remember(days, currency, average) {
        (days.expenses.map { it.format(currency) } + average).maxBy { it.length }
    }
    Column {
        NumberHeader(
            modifier = Modifier.padding(top = 20.dp, bottom = 22.dp),
            label = held?.let { days.date(it).format(date) } ?: averageLabel
        ) { style, place ->
            FitAmountText(
                modifier = place,
                text = held?.let { days.expenses[it].format(currency) } ?: average,
                style = style,
                fitText = widest
            )
        }
        WalletCard {
            val highest = stringResource(
                R.string.trends_highest_day,
                days.expenses[days.highest].format(currency),
                days.date(days.highest).format(date)
            )
            DayChart(
                modifier = Modifier.padding(CardPadding),
                days = days,
                held = held,
                description = "${stringResource(R.string.expenses)}. $averageLabel: $average. $highest",
                onRead = onRead
            )
        }
    }
}

@Composable
private fun BalanceCard(chart: TrendsContent.Chart, selected: Int, onSelect: (Int?) -> Unit) {
    val month = chart.months[selected]
    val label = if (selected == chart.months.lastIndex) {
        stringResource(R.string.total_balance)
    } else {
        stringResource(R.string.trends_balance_end_of, endOf(month, chart))
    }

    fun amountOf(month: MonthTrend): String = when {
        chart.hideBalance -> HiddenAmount
        month.balance < 0 -> Minus + abs(month.balance).format(chart.currency)
        else -> month.balance.format(chart.currency)
    }

    val amount = amountOf(month)
    ChartCard {
        CardLabel(label)
        FitAmountText(
            modifier = Modifier.fillMaxWidth(),
            text = amount,
            style = MaterialTheme.typography.cardNumber.growsLess(),
            fitText = widestAmount(chart, ::amountOf)
        )
        BalanceChart(
            modifier = Modifier.padding(top = 10.dp),
            chart = chart,
            selected = selected,
            description = "$label: $amount",
            onSelect = onSelect
        )
    }
}

@Composable
private fun FlowCard(chart: TrendsContent.Chart, selected: Int, onSelect: (Int?) -> Unit) {
    val month = chart.months[selected]
    val label = nameOf(month, chart)
    val income = stringResource(R.string.income)
    val expenses = stringResource(R.string.expenses)

    fun incomeOf(month: MonthTrend): String =
        if (chart.hideIncome) HiddenAmount else month.income.format(chart.currency)

    fun expenseOf(month: MonthTrend): String = month.expense.format(chart.currency)

    ChartCard {
        CardLabel(label)
        Row(
            modifier = Modifier.padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(28.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            FlowAmount(
                modifier = Modifier.weight(1f, fill = false),
                label = income,
                amount = incomeOf(month),
                widest = widestAmount(chart, ::incomeOf),
                // Its bars are hidden too
                color = MaterialTheme.colorScheme.incomeBar.takeUnless { chart.hideIncome }
            )
            FlowAmount(
                modifier = Modifier.weight(1f, fill = false),
                label = expenses,
                amount = expenseOf(month),
                widest = widestAmount(chart, ::expenseOf),
                color = ExpenseBar
            )
        }
        val average = chart.averageExpense?.let { averageText(it, chart.currency) }
        val averageLabel = stringResource(R.string.trends_average_spending)
        FlowChart(
            modifier = Modifier.padding(top = 10.dp),
            chart = chart,
            selected = selected,
            description = "$label. $income: ${incomeOf(month)}. $expenses: ${expenseOf(month)}." +
                average?.let { " $averageLabel: $it." }.orEmpty(),
            onSelect = onSelect
        )
        average?.let { AverageRow(label = averageLabel, amount = it) }
    }
}

/** [color] is that of its bars, if they are there. */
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            color?.let {
                Spacer(
                    Modifier
                        .padding(end = 7.dp)
                        .size(9.dp)
                        .background(it, RoundedCornerShape(3.dp))
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.numberLabel.copy(fontSize = 14.sp, lineHeight = 18.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        FitAmountText(
            modifier = Modifier.widthIn(min = width),
            text = amount,
            style = style,
            fitText = widest
        )
    }
}

@Composable
private fun AverageRow(label: String, amount: String) {
    Spacer(
        Modifier
            .padding(top = 16.dp)
            .fillMaxWidth()
            .height(1.dp)
            .background(MaterialTheme.colorScheme.divider)
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            modifier = Modifier.weight(1f),
            text = label,
            style = MaterialTheme.typography.numberLabel.copy(fontSize = 14.sp, lineHeight = 18.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FitAmountText(text = amount, style = MaterialTheme.typography.rowAmount)
    }
}

@Composable
private fun ChartCard(content: @Composable ColumnScope.() -> Unit) {
    WalletCard(modifier = Modifier.padding(top = 12.dp)) {
        Column(modifier = Modifier.padding(CardPadding), content = content)
    }
}

@Composable
private fun CardLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.numberLabel,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** Sizes the digits, so that they keep their size from one month to the next. */
@Composable
private fun widestAmount(chart: TrendsContent.Chart, amountOf: (MonthTrend) -> String): String {
    // The setting changes every amount
    val decimals = hideZeroDecimalsOfIdr
    return remember(chart, decimals) { chart.months.map(amountOf).maxBy { it.length } }
}

/** An average is rarely whole, so it is rounded where the user does not want to see decimals. */
private fun averageText(average: Double, currency: String): String {
    val rounds = hideZeroDecimalsOfIdr && currency == "IDR"
    return (if (rounds) round(average) else average).format(currency)
}

/** A month that starts on the 1st has a name, another one has its first and last day. */
@Composable
private fun nameOf(month: MonthTrend, chart: TrendsContent.Chart): String {
    if (month.from.dayOfMonth != 1) return "${month.from.format(shortDate())} - ${endOf(month, chart)}"
    val locale = LocalConfiguration.current.locales[0]
    return month.from.format(monthFormat("LLLL", year = !isThisYear(month, chart)))
        .replaceFirstChar { it.titlecase(locale) }
}

/** The month or its last day, as a part of a sentence. */
@Composable
private fun endOf(month: MonthTrend, chart: TrendsContent.Chart): String {
    val year = !isThisYear(month, chart)
    return month.to.format(
        if (month.from.dayOfMonth == 1) monthFormat("MMMM", year) else shortDate(year = year)
    )
}

private fun isThisYear(month: MonthTrend, chart: TrendsContent.Chart): Boolean =
    month.to.year == chart.months.last().to.year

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

private val CardPadding = PaddingValues(start = 16.dp, top = 18.dp, end = 16.dp, bottom = 16.dp)
