package com.ivy.trends

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ivy.design.system.FitAmountText
import com.ivy.design.system.income
import com.ivy.legacy.utils.format
import com.ivy.legacy.utils.formatLocal
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.component.EmptyState
import com.ivy.ui.component.LoadingState
import com.ivy.ui.component.WalletScaffold
import kotlinx.collections.immutable.toImmutableList
import kotlin.math.abs

private const val HiddenAmount = "****"

@Composable
fun TrendsScreenImpl() {
    val viewModel: TrendsViewModel = screenScopedViewModel()
    TrendsUi(state = viewModel.uiState(), onEvent = viewModel::onEvent)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TrendsUi(state: TrendsState, onEvent: (TrendsEvent) -> Unit) {
    val nav = navigation()
    WalletScaffold(
        title = stringResource(R.string.trends),
        onBack = { nav.back() }
    ) { innerPadding ->
        when (val content = state.content) {
            TrendsContent.Loading -> LoadingState(Modifier.padding(innerPadding))
            TrendsContent.Empty -> EmptyState(
                modifier = Modifier.padding(innerPadding),
                icon = R.drawable.ic_vue_chart_trend_up,
                title = stringResource(R.string.trends_empty),
                text = stringResource(R.string.trends_empty_text)
            )

            is TrendsContent.Failed -> EmptyState(
                modifier = Modifier.padding(innerPadding),
                icon = R.drawable.ic_vue_chart_trend_up,
                title = stringResource(R.string.trends_failed),
                text = content.message
            ) {
                Button(
                    onClick = { onEvent(TrendsEvent.Retry) },
                    shapes = ButtonDefaults.shapes()
                ) {
                    Text(text = stringResource(R.string.trends_retry))
                }
            }

            is TrendsContent.Chart -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(innerPadding)
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                RangePicker(state.range, onSelect = { onEvent(TrendsEvent.SelectRange(it)) })
                Charts(state.range, content, onSelect = { onEvent(TrendsEvent.SelectMonth(it)) })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RangePicker(selected: TrendsRange, onSelect: (TrendsRange) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    ) {
        TrendsRange.entries.forEach { range ->
            ToggleButton(
                checked = range == selected,
                onCheckedChange = { onSelect(range) },
                modifier = Modifier
                    .weight(1f)
                    .semantics { role = Role.RadioButton },
                // Room for the text of three buttons next to each other on a narrow screen
                contentPadding = PaddingValues(horizontal = 8.dp),
                shapes = when (range) {
                    TrendsRange.SixMonths -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    TrendsRange.TwelveMonths -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    TrendsRange.All -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                }
            ) {
                Text(
                    text = range.months?.let {
                        pluralStringResource(R.plurals.trends_months, it, it)
                    } ?: stringResource(R.string.trends_all),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ColumnScope.Charts(range: TrendsRange, data: TrendsContent.Chart, onSelect: (Int) -> Unit) {
    val month = data.months[data.selected]
    val flowScale = remember(data.months, data.hideIncome) {
        chartScale(
            data.months.flatMap {
                if (data.hideIncome) listOf(it.expense) else listOf(it.income, it.expense)
            }
        )
    }
    val balanceScale = remember(data.months) { chartScale(data.months.map { it.balance }) }
    val frame = ChartFrame(
        months = data.months,
        selected = data.selected,
        // A new range starts at the current month again
        scroll = key(range) { rememberScrollState() },
        axisWidth = axisWidth(
            (flowScale.ticks + if (data.hideBalance) emptyList() else balanceScale.ticks)
                .toImmutableList(),
            data.currency
        ),
        currency = data.currency,
        onSelect = onSelect
    )

    val period = periodLabel(month)
    val income = stringResource(R.string.income)
    val expenses = stringResource(R.string.expenses)
    val difference = stringResource(R.string.trends_difference)
    fun money(amount: Double, hidden: Boolean, sign: String = ""): String = if (hidden) {
        "$HiddenAmount ${data.currency}"
    } else {
        "$sign${amount.format(data.currency)} ${data.currency}"
    }

    val incomeAmount = money(month.income, data.hideIncome, sign = if (month.income > 0) "+" else "")
    val expenseAmount = money(month.expense, hidden = false)
    val net = month.income - month.expense
    // Either of the two hidden numbers could be read from it
    val netAmount = money(
        amount = abs(net),
        hidden = data.hideIncome || data.hideBalance,
        sign = if (net > 0) "+" else if (net < 0) "-" else ""
    )
    val average = data.averageExpense?.let {
        stringResource(R.string.trends_average_spending, money(it, hidden = false))
    }
    val flowTitle = stringResource(R.string.trends_income_and_expenses)
    ChartCard(title = flowTitle, period = period) {
        AmountRow(
            label = income,
            amount = incomeAmount,
            dot = MaterialTheme.colorScheme.income.takeUnless { data.hideIncome },
            color = MaterialTheme.colorScheme.income
        )
        AmountRow(label = expenses, amount = expenseAmount, dot = MaterialTheme.colorScheme.tertiary)
        AmountRow(label = difference, amount = netAmount)
        FlowChart(
            modifier = Modifier.padding(vertical = 12.dp),
            frame = frame,
            scale = flowScale,
            hideIncome = data.hideIncome,
            description = "$flowTitle. $period. $income: $incomeAmount. " +
                "$expenses: $expenseAmount. $difference: $netAmount. ${average.orEmpty()}"
        )
        if (average != null) {
            Text(
                text = average,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    val balanceTitle = stringResource(R.string.total_balance)
    val moment = if (data.selected == data.months.lastIndex) {
        stringResource(R.string.trends_now)
    } else {
        stringResource(R.string.trends_end_of, period)
    }
    val balanceAmount = money(month.balance, data.hideBalance)
    ChartCard(title = balanceTitle, period = moment) {
        FitAmountText(
            modifier = Modifier.fillMaxWidth(),
            text = balanceAmount,
            style = MaterialTheme.typography.headlineMediumEmphasized
        )
        BalanceChart(
            modifier = Modifier.padding(top = 12.dp),
            frame = frame,
            scale = balanceScale,
            hideBalance = data.hideBalance,
            description = "$balanceTitle. $moment: $balanceAmount"
        )
    }
}

/** A month that starts on the 1st has its name, another one its first and last day. */
private fun periodLabel(month: MonthTrend): String = if (month.from.dayOfMonth == 1) {
    month.from.formatLocal("MMMM yyyy")
} else {
    "${month.from.formatLocal("MMM d")} - ${month.to.formatLocal("MMM d, yyyy")}"
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ChartCard(title: String, period: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
                text = period,
                style = MaterialTheme.typography.titleMediumEmphasized
            )
            content()
        }
    }
}

/** [dot] is the color of the bar of this amount. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AmountRow(
    label: String,
    amount: String,
    dot: Color? = null,
    color: Color = Color.Unspecified,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(8.dp)
                .background(dot ?: Color.Transparent, CircleShape)
        )
        Text(
            modifier = Modifier.padding(start = 8.dp, end = 12.dp),
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FitAmountText(
            modifier = Modifier.weight(1f),
            text = amount,
            style = MaterialTheme.typography.titleMediumEmphasized,
            color = color,
            textAlign = TextAlign.End
        )
    }
}
