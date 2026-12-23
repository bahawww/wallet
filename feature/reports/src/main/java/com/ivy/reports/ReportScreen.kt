package com.ivy.reports

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ivy.base.legacy.Transaction
import com.ivy.base.legacy.stringRes
import com.ivy.base.model.TransactionType
import com.ivy.legacy.data.AppBaseData
import com.ivy.legacy.data.LegacyDueSection
import com.ivy.legacy.ui.component.transaction.transactions
import com.ivy.navigation.PieChartStatisticScreen
import com.ivy.navigation.ReportScreen
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.ui.component.EmptyState
import com.ivy.ui.component.GroupedSwitchItem
import com.ivy.ui.component.LoadingState
import com.ivy.ui.component.WalletScaffold
import com.ivy.ui.rememberScrollPositionListState
import com.ivy.wallet.domain.pure.data.IncomeExpensePair
import com.ivy.wallet.ui.theme.modal.ChoosePeriodModal
import com.ivy.wallet.ui.theme.modal.ChoosePeriodModalData

@ExperimentalFoundationApi
@Composable
fun BoxWithConstraintsScope.ReportScreen(
    screen: ReportScreen
) {
    val viewModel: ReportViewModel = viewModel()
    val state = viewModel.uiState()

    ReportUi(
        state = state,
        onEvent = viewModel::onEvent
    )
}

@Composable
internal fun BoxWithConstraintsScope.ReportUi(
    state: ReportScreenState,
    onEvent: (ReportScreenEvent) -> Unit = {}
) {
    val nav = navigation()
    val showFilter = { onEvent(ReportScreenEvent.OnFilterOverlayVisible(filterOverlayVisible = true)) }
    var periodModal by remember { mutableStateOf<ChoosePeriodModalData?>(null) }

    WalletScaffold(
        // Screen readers must not walk through the report behind the open filter
        modifier = if (state.filterOverlayVisible) Modifier.clearAndSetSemantics {} else Modifier,
        title = stringResource(R.string.reports),
        onBack = { nav.back() },
        actions = { ReportActions(state = state, onEvent = onEvent, onShowFilter = showFilter) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = rememberScrollPositionListState(key = "reports"),
            contentPadding = innerPadding
        ) {
            if (state.filter == null) {
                if (!state.loading) {
                    item { NoFilter(onShowFilter = showFilter) }
                }
            } else {
                item(key = "hero") { Hero(state) }
                item(key = "filters") {
                    ActiveFilters(
                        filter = state.filter,
                        accounts = state.accounts,
                        categories = state.categories,
                        allTags = state.allTags,
                        onPeriodClick = {
                            periodModal = state.filter.period?.let { ChoosePeriodModalData(period = it) }
                        },
                        onSetFilter = { onEvent(ReportScreenEvent.OnFilter(it)) }
                    )
                }
                if (state.showTransfersAsIncExpCheckbox) {
                    item(key = "transfers") {
                        GroupedSwitchItem(
                            modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 16.dp),
                            index = 0,
                            count = 1,
                            checked = state.treatTransfersAsIncExp,
                            onCheckedChange = {
                                onEvent(ReportScreenEvent.OnTreatTransfersAsIncomeExpense(it))
                            }
                        ) {
                            Text(stringResource(R.string.transfers_as_income_expense))
                        }
                    }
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
                    lastItemSpacer = 48.dp,
                    onPayOrGet = { onEvent(ReportScreenEvent.OnPayOrGetLegacy(it)) },
                    emptyStateTitle = stringRes(R.string.no_transactions),
                    emptyStateText = stringRes(R.string.no_transactions_for_your_filter),
                    shouldShowAccountSpecificColorInTransactions = state.showAccountColorsInTransactions,
                    onSkipTransaction = { onEvent(ReportScreenEvent.SkipTransactionLegacy(it)) },
                    onSkipAllTransactions = { onEvent(ReportScreenEvent.SkipTransactionsLegacy(it)) }
                )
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

    FilterOverlay(
        visible = state.filterOverlayVisible,
        baseCurrency = state.baseCurrency,
        accounts = state.accounts,
        categories = state.categories,
        filter = state.filter,
        allTags = state.allTags,
        onClose = {
            onEvent(ReportScreenEvent.OnFilterOverlayVisible(filterOverlayVisible = false))
        },
        onSetFilter = { onEvent(ReportScreenEvent.OnFilter(filter = it)) },
        onTagSearch = { onEvent(ReportScreenEvent.OnTagSearch(data = it)) }
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ReportActions(
    state: ReportScreenState,
    onEvent: (ReportScreenEvent) -> Unit,
    onShowFilter: () -> Unit
) {
    val context = LocalContext.current
    IconButton(
        onClick = { onEvent(ReportScreenEvent.OnExport(context = context)) },
        enabled = state.filter != null && !state.loading,
        shapes = IconButtonDefaults.shapes()
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_export_csv),
            contentDescription = stringResource(R.string.export)
        )
    }
    IconButton(onClick = onShowFilter, shapes = IconButtonDefaults.shapes()) {
        Icon(
            painter = painterResource(R.drawable.ic_filter_xs),
            contentDescription = stringResource(R.string.filter)
        )
    }
}

@Composable
private fun Hero(state: ReportScreenState) {
    val nav = navigation()
    val showChart = { type: TransactionType ->
        if (state.transactions.isNotEmpty()) {
            nav.navigateTo(
                PieChartStatisticScreen(
                    type = type,
                    transactions = state.transactions,
                    accountList = state.accountIdFilters,
                    treatTransfersAsIncomeExpense = state.treatTransfersAsIncExp
                )
            )
        }
    }
    val count = { type: TransactionType ->
        state.history.count { it is Transaction && it.type == type }
    }
    ReportHero(
        currency = state.baseCurrency,
        balance = state.balance,
        income = state.income,
        expenses = state.expenses,
        incomeCount = count(TransactionType.INCOME),
        expensesCount = count(TransactionType.EXPENSE),
        onIncomeClick = { showChart(TransactionType.INCOME) },
        onExpensesClick = { showChart(TransactionType.EXPENSE) }
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NoFilter(onShowFilter: () -> Unit) {
    EmptyState(
        icon = R.drawable.ic_filter_l,
        title = stringResource(R.string.no_filter),
        text = stringResource(R.string.invalid_filter_warning)
    ) {
        Button(
            onClick = onShowFilter,
            shapes = ButtonDefaults.shapes(),
            contentPadding = ButtonDefaults.ButtonWithIconContentPadding
        ) {
            Icon(
                modifier = Modifier.size(ButtonDefaults.IconSize),
                painter = painterResource(R.drawable.ic_filter_xs),
                contentDescription = null
            )
            Text(
                modifier = Modifier.padding(start = ButtonDefaults.IconSpacing),
                text = stringResource(R.string.set_filter)
            )
        }
    }
}
