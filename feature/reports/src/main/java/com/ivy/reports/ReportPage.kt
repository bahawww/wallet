package com.ivy.reports

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.Ref
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ivy.base.model.TransactionType
import com.ivy.design.system.active
import com.ivy.design.system.onActive
import com.ivy.design.system.rowTitle
import com.ivy.legacy.data.AppBaseData
import com.ivy.legacy.data.LegacyDueSection
import com.ivy.legacy.ui.component.transaction.Minus
import com.ivy.legacy.ui.component.transaction.transactions
import com.ivy.legacy.utils.format
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.ui.component.BarIconButton
import com.ivy.ui.component.FirstTransactionRow
import com.ivy.ui.component.LoadingState
import com.ivy.ui.component.NumberHeader
import com.ivy.ui.component.PrimaryButton
import com.ivy.ui.component.TabBottomSpace
import com.ivy.ui.component.TabScaffold
import com.ivy.ui.rememberScrollPositionListState
import com.ivy.wallet.domain.pure.data.IncomeExpensePair
import com.ivy.wallet.ui.theme.modal.ChoosePeriodModal
import com.ivy.wallet.ui.theme.modal.ChoosePeriodModalData
import kotlin.math.abs
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** The third page of the analysis: the total and the list of the transactions that match a filter. */
@Composable
fun BoxWithConstraintsScope.ReportPage(pages: @Composable () -> Unit) {
    val viewModel: ReportViewModel = viewModel()
    ReportUi(state = viewModel.uiState(), pages = pages, onEvent = viewModel::onEvent)
}

@Composable
internal fun BoxWithConstraintsScope.ReportUi(
    state: ReportScreenState,
    pages: @Composable () -> Unit,
    onEvent: (ReportScreenEvent) -> Unit
) {
    var periodModal by remember { mutableStateOf<ChoosePeriodModalData?>(null) }
    val listState = rememberScrollPositionListState(key = "reports")
    StartAtTop(filter = state.filter, listState = listState)

    TabScaffold(
        title = stringResource(R.string.analysis),
        actions = { ReportActions(enabled = state.hasTransactions, onEvent = onEvent) }
    ) { innerPadding ->
        val parts = remember(state.filter, state.accounts, state.categories) {
            state.filter?.toDraft(state.accounts, state.categories)?.parts().orEmpty().toImmutableList()
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding(),
                bottom = innerPadding.calculateBottomPadding() + TabBottomSpace
            )
        ) {
            item(key = "pages") {
                Box(Modifier.padding(horizontal = 16.dp)) { pages() }
            }
            when {
                !state.hasTransactions -> firstTransaction(state)
                // The first report is on its way
                state.filter == null -> Unit
                else -> {
                    // The chips have an invisible edge for the fingers
                    total(state, spaceBelow = 20.dp)
                    item(key = "filters") {
                        ActiveFilters(
                            period = state.filter.period,
                            parts = parts,
                            currency = state.baseCurrency,
                            tags = state.tags,
                            onPeriodClick = {
                                periodModal = state.filter.period?.let { ChoosePeriodModalData(period = it) }
                            },
                            onRemove = { onEvent(ReportScreenEvent.OnRemovePart(it)) }
                        )
                    }
                    matches(state, parts, onEvent)
                }
            }
        }
    }

    if (state.loading) {
        val description = stringResource(R.string.generating_report)
        LoadingState(
            Modifier.semantics {
                contentDescription = description
                liveRegion = LiveRegionMode.Polite
            }
        )
    }

    ChoosePeriodModal(
        modal = periodModal,
        dismiss = { periodModal = null },
        updateSharedPeriod = false
    ) { period ->
        state.filter?.let { onEvent(ReportScreenEvent.OnFilter(it.copy(period = period))) }
    }

    FilterSheet(state = state, onEvent = onEvent)
}

/** Another filter is another list. The same one, after coming back to it, keeps its place. */
@Composable
private fun StartAtTop(filter: ReportFilter?, listState: LazyListState) {
    val shown = remember { Ref<ReportFilter>() }
    SideEffect {
        if (shown.value != null && shown.value != filter) listState.requestScrollToItem(0)
        shown.value = filter
    }
}

@Composable
private fun ReportActions(enabled: Boolean, onEvent: (ReportScreenEvent) -> Unit) {
    val context = LocalContext.current
    BarIconButton(
        icon = R.drawable.ic_filter,
        contentDescription = stringResource(R.string.filter),
        enabled = enabled,
        onClick = { onEvent(ReportScreenEvent.OnFilterSheetVisible(true)) }
    )
    BarIconButton(
        icon = R.drawable.ic_export,
        contentDescription = stringResource(R.string.export_to_csv),
        enabled = enabled,
        onClick = { onEvent(ReportScreenEvent.OnExport(context)) }
    )
}

private fun LazyListScope.total(state: ReportScreenState, spaceBelow: Dp) {
    item(key = "total") {
        NumberHeader(
            modifier = Modifier.padding(start = 16.dp, top = 20.dp, end = 16.dp, bottom = spaceBelow),
            label = stringResource(
                when (state.total.kind) {
                    ReportTotal.Kind.Nothing -> R.string.report_total
                    ReportTotal.Kind.Income -> R.string.income
                    ReportTotal.Kind.Expenses -> R.string.expenses
                    ReportTotal.Kind.Difference -> R.string.trends_difference
                    ReportTotal.Kind.Transfers -> R.string.account_transfers
                }
            ),
            number = state.total.text(state.baseCurrency)
        )
    }
}

/** Only a difference needs a sign, the label says it for the others. */
private fun ReportTotal.text(currency: String): String {
    val sign = when {
        kind != ReportTotal.Kind.Difference || amount == 0.0 -> ""
        amount > 0 -> "+"
        else -> Minus
    }
    return sign + abs(amount).format(currency)
}

private fun LazyListScope.firstTransaction(state: ReportScreenState) {
    total(state, spaceBelow = 20.dp)
    item(key = "first") {
        val nav = navigation()
        FirstTransactionRow(
            modifier = Modifier.padding(horizontal = 16.dp),
            onClick = {
                nav.navigateTo(
                    EditTransactionScreen(initialTransactionId = null, type = TransactionType.EXPENSE)
                )
            }
        )
    }
}

private fun LazyListScope.matches(
    state: ReportScreenState,
    parts: ImmutableList<FilterPart>,
    onEvent: (ReportScreenEvent) -> Unit
) {
    if (state.history.isEmpty() && state.upcomingTransactions.isEmpty() && state.overdueTransactions.isEmpty()) {
        item(key = "no_matches") {
            NoMatches(
                hasFilter = parts.isNotEmpty(),
                onClear = { onEvent(ReportScreenEvent.OnRemoveAllParts) }
            )
        }
        return
    }
    transactions(
        baseData = AppBaseData(
            baseCurrency = state.baseCurrency,
            categories = state.categories,
            accounts = state.accounts,
        ),
        upcoming = LegacyDueSection(
            trns = state.upcomingTransactions,
            stats = IncomeExpensePair(
                income = state.upcomingIncome.toBigDecimal(),
                expense = state.upcomingExpenses.toBigDecimal()
            ),
            expanded = state.upcomingExpanded
        ),
        setUpcomingExpanded = { onEvent(ReportScreenEvent.OnUpcomingExpanded(it)) },
        overdue = LegacyDueSection(
            trns = state.overdueTransactions,
            stats = IncomeExpensePair(
                income = state.overdueIncome.toBigDecimal(),
                expense = state.overdueExpenses.toBigDecimal()
            ),
            expanded = state.overdueExpanded
        ),
        setOverdueExpanded = { onEvent(ReportScreenEvent.OnOverdueExpanded(it)) },
        history = state.history,
        showDetails = true,
        lastItemSpacer = 0.dp,
        onPayOrGet = { onEvent(ReportScreenEvent.OnPayOrGetLegacy(it)) },
        emptyStateText = "",
        shouldShowAccountSpecificColorInTransactions = state.showAccountColorsInTransactions,
        onSkipTransaction = { onEvent(ReportScreenEvent.SkipTransactionLegacy(it)) },
        onSkipAllTransactions = { onEvent(ReportScreenEvent.SkipTransactionsLegacy(it)) }
    )
}

/** A month without any transaction has no filter to blame. */
@Composable
private fun NoMatches(hasFilter: Boolean, onClear: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 28.dp, top = 72.dp, end = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            modifier = Modifier.semantics { heading() },
            text = stringResource(R.string.no_transactions),
            style = MaterialTheme.typography.rowTitle.copy(
                fontSize = 18.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.SemiBold
            ),
            textAlign = TextAlign.Center
        )
        if (hasFilter) {
            PrimaryButton(
                modifier = Modifier
                    .padding(top = 22.dp)
                    .height(48.dp),
                text = stringResource(R.string.clean_filter),
                containerColor = MaterialTheme.colorScheme.active,
                contentColor = MaterialTheme.colorScheme.onActive,
                onClick = onClear
            )
        }
    }
}
