package com.ivy.trends

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.design.api.LocalTimeConverter
import com.ivy.design.api.LocalTimeFormatter
import com.ivy.design.api.LocalTimeProvider
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.ivyWalletCtx
import com.ivy.legacy.utils.format
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.component.ChoiceChip
import com.ivy.ui.component.ConnectedChoice
import com.ivy.ui.component.EmptyState
import com.ivy.ui.component.FirstTransactionRow
import com.ivy.ui.component.LoadingState
import com.ivy.ui.component.PrimaryButton
import com.ivy.ui.component.TabBottomSpace
import com.ivy.ui.component.TabScaffold
import com.ivy.ui.kit.filter.InsightActions
import com.ivy.wallet.ui.theme.modal.ChoosePeriodModal
import com.ivy.wallet.ui.theme.modal.ChoosePeriodModalData

private const val LoadingPart = 0.5f

/** The second page of the analysis: how spending and the balance change over time. */
@Composable
@Suppress("UnusedParameter") // Tren of 3.0 uses it
fun TrendsPage(pages: @Composable () -> Unit, actions: InsightActions = InsightActions()) {
    val viewModel: TrendsViewModel = screenScopedViewModel()
    TrendsUi(state = viewModel.uiState(), pages = pages, onEvent = viewModel::onEvent)
}

/** [heldDay] and [heldMonth] show a chart as if a finger was on it, for screenshots. */
@Composable
internal fun TrendsUi(
    state: TrendsState,
    pages: @Composable () -> Unit,
    onEvent: (TrendsEvent) -> Unit,
    listState: LazyListState = rememberLazyListState(),
    heldDay: Int? = null,
    heldMonth: Int? = null,
) {
    var periodModal by remember { mutableStateOf<ChoosePeriodModalData?>(null) }
    TabScaffold(
        title = stringResource(R.string.analysis),
        actions = {
            PeriodChip(period = state.period, onClick = { periodModal = ChoosePeriodModalData(period = state.period) })
        }
    ) { innerPadding ->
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
            item(key = "pages", contentType = "choice") { pages() }
            when (val content = state.content) {
                TrendsContent.Loading -> item(key = "loading") {
                    LoadingState(Modifier.fillParentMaxHeight(LoadingPart))
                }

                is TrendsContent.Empty -> empty(content.currency)
                is TrendsContent.Failed -> failed(content.message, onRetry = { onEvent(TrendsEvent.Retry) })
                is TrendsContent.Charts -> charts(
                    charts = content,
                    range = state.range,
                    onSelectRange = { onEvent(TrendsEvent.SelectRange(it)) },
                    heldDay = heldDay,
                    heldMonth = heldMonth
                )
            }
        }
        BoxWithConstraints {
            ChoosePeriodModal(
                modal = periodModal,
                dismiss = { periodModal = null },
                onPeriodSelected = { onEvent(TrendsEvent.SelectPeriod(it)) }
            )
        }
    }
}

@Composable
private fun PeriodChip(period: TimePeriod, onClick: () -> Unit) {
    ChoiceChip(
        // The dates of a period without a name leave room for the title
        modifier = Modifier.widthIn(max = 212.dp),
        text = period.toDisplayShort(
            startDateOfMonth = ivyWalletCtx().startDayOfMonth,
            timeConverter = LocalTimeConverter.current,
            timeProvider = LocalTimeProvider.current,
            timeFormatter = LocalTimeFormatter.current,
        ),
        onClick = onClick
    )
}

private fun LazyListScope.empty(currency: String) {
    item(key = "empty") {
        SpendingHeader(label = stringResource(R.string.expenses), amount = 0.0.format(currency))
    }
    item(key = "first") {
        val nav = navigation()
        FirstTransactionRow(
            onClick = {
                nav.navigateTo(EditTransactionScreen(initialTransactionId = null, type = TransactionType.EXPENSE))
            }
        )
    }
}

private fun LazyListScope.failed(message: String, onRetry: () -> Unit) {
    item(key = "failed") {
        EmptyState(
            icon = R.drawable.ic_line_trend_up,
            title = stringResource(R.string.trends_failed),
            text = message
        ) {
            PrimaryButton(text = stringResource(R.string.trends_retry), onClick = onRetry)
        }
    }
}

private fun LazyListScope.charts(
    charts: TrendsContent.Charts,
    range: TrendsRange,
    onSelectRange: (TrendsRange) -> Unit,
    heldDay: Int?,
    heldMonth: Int?,
) {
    item(key = "days", contentType = "days") {
        SpendingSection(chart = charts.spending, currency = charts.currency, heldAtFirst = heldDay)
    }
    item(key = "range", contentType = "choice") {
        ConnectedChoice(
            modifier = Modifier.padding(top = 28.dp),
            options = TrendsRange.entries,
            selected = range,
            onSelect = onSelectRange,
            label = { option ->
                stringResource(
                    when (option) {
                        TrendsRange.SixMonths -> R.string.trends_six_months
                        TrendsRange.TwelveMonths -> R.string.trends_twelve_months
                        TrendsRange.All -> R.string.trends_all
                    }
                )
            }
        )
    }
    item(key = "balance", contentType = "balance") {
        BalanceCard(charts, range, Modifier.padding(top = CardGap), heldMonth)
    }
    item(key = "flow", contentType = "flow") {
        FlowCard(charts, range, Modifier.padding(top = CardGap), heldMonth)
    }
    charts.months.averageExpense?.let { average ->
        item(key = "average", contentType = "average") {
            AverageCard(average, charts.currency, Modifier.padding(top = CardGap))
        }
    }
}

private val CardGap = 12.dp
