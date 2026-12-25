package com.ivy.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.design.api.LocalTimeConverter
import com.ivy.design.api.LocalTimeFormatter
import com.ivy.design.api.LocalTimeProvider
import com.ivy.design.system.HiddenAmount
import com.ivy.design.system.LocalAmountsHidden
import com.ivy.home.customerjourney.CustomerJourneyCard
import com.ivy.legacy.ivyWalletCtx
import com.ivy.legacy.ui.component.transaction.transactions
import com.ivy.navigation.AccountsScreen
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.SearchScreen
import com.ivy.navigation.TransactionsScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.component.DarkBelowStatusBar
import com.ivy.ui.component.FirstTransactionRow
import com.ivy.ui.component.TabBottomSpace
import com.ivy.ui.component.isScrolledPast
import com.ivy.ui.motion.backdropSource
import com.ivy.ui.motion.rememberBackdrop
import com.ivy.ui.rememberScrollPositionListState
import com.ivy.wallet.ui.theme.modal.ChoosePeriodModal
import com.ivy.wallet.ui.theme.modal.ChoosePeriodModalData
import com.ivy.wallet.ui.theme.modal.DeleteModal
import com.ivy.wallet.ui.theme.modal.edit.AccountModal
import com.ivy.wallet.ui.theme.modal.edit.AccountModalData

@Composable
fun BoxWithConstraintsScope.HomeTab() {
    val viewModel: HomeViewModel = screenScopedViewModel()

    HomeUi(viewModel.uiState(), viewModel::onEvent)
}

/** [heldPoint] is the point of the chart that is read at the start, for screenshots. */
@Composable
internal fun BoxWithConstraintsScope.HomeUi(
    uiState: HomeState,
    onEvent: (HomeEvent) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberScrollPositionListState(key = "home_lazy_column"),
    heldPoint: Int? = null,
) {
    val nav = navigation()
    val currency = uiState.baseData.baseCurrency
    var choosePeriodModal: ChoosePeriodModalData? by remember { mutableStateOf(null) }
    var accountModal: AccountModalData? by remember { mutableStateOf(null) }
    var skipAllModalVisible by remember { mutableStateOf(false) }

    val backdrop = rememberBackdrop()
    val panel = rememberPanelScroll(listState)
    DarkBelowStatusBar { panel.isBehindBar }

    Box(modifier = modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalAmountsHidden provides uiState.hideBalance) {
            HomeList(
                modifier = Modifier
                    .backdropSource(backdrop)
                    .background(MaterialTheme.colorScheme.surface),
                uiState = uiState,
                onEvent = onEvent,
                listState = listState,
                width = this@HomeUi.maxWidth,
                panel = panel,
                heldPoint = heldPoint,
                onAddAccount = {
                    accountModal = AccountModalData(account = null, baseCurrency = currency, balance = 0.0)
                },
                onSkipAll = { skipAllModalVisible = true }
            )
        }
        HomeBar(
            panel = panel,
            isScrolled = listState.isScrolledPast(ScrimFrom),
            backdrop = backdrop,
            period = uiState.period.toDisplayShort(
                startDateOfMonth = ivyWalletCtx().startDayOfMonth,
                timeConverter = LocalTimeConverter.current,
                timeProvider = LocalTimeProvider.current,
                timeFormatter = LocalTimeFormatter.current,
            ),
            total = if (uiState.hideBalance) HiddenAmount else uiState.balance.shown(currency),
            isBalanceHidden = uiState.hideBalance,
            onPeriodClick = { choosePeriodModal = ChoosePeriodModalData(period = uiState.period) },
            onNextMonth = { onEvent(HomeEvent.SelectNextMonth) },
            onPreviousMonth = { onEvent(HomeEvent.SelectPreviousMonth) },
            onHideBalance = { onEvent(HomeEvent.SetHideBalance(it)) },
            onSearch = { nav.navigateTo(SearchScreen) }
        )
    }

    ChoosePeriodModal(
        modal = choosePeriodModal,
        dismiss = { choosePeriodModal = null },
        onPeriodSelected = { onEvent(HomeEvent.SetPeriod(it)) }
    )
    AccountModal(
        modal = accountModal,
        onCreateAccount = { onEvent(HomeEvent.CreateAccount(it)) },
        onEditAccount = { _, _ -> },
        dismiss = { accountModal = null }
    )
    DeleteModal(
        visible = skipAllModalVisible,
        title = stringResource(R.string.confirm_skip_all),
        description = stringResource(R.string.confirm_skip_all_description),
        dismiss = { skipAllModalVisible = false }
    ) {
        onEvent(HomeEvent.SkipAllPlanned(uiState.overdue.trns))
        skipAllModalVisible = false
    }
}

@Composable
private fun HomeList(
    uiState: HomeState,
    onEvent: (HomeEvent) -> Unit,
    listState: LazyListState,
    width: Dp,
    panel: PanelScroll,
    heldPoint: Int?,
    onAddAccount: () -> Unit,
    onSkipAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val nav = navigation()
    val hasOverdue = uiState.overdue.trns.isNotEmpty()
    val emptyMonthText = stringResource(
        R.string.no_transactions_description,
        uiState.period.toDisplayLong(
            startDateOfMonth = ivyWalletCtx().startDayOfMonth,
            timeProvider = LocalTimeProvider.current,
            timeConverter = LocalTimeConverter.current,
            timeFormatter = LocalTimeFormatter.current,
        )
    )
    val isEmpty = !uiState.hasTransactions && !hasOverdue
    // A payment that is late is more important than a tip
    val tip = uiState.customerJourneyCard?.takeIf { !hasOverdue }
    // The titles in the list bring a part of the gap with them
    val gapBelowPanel = when {
        isEmpty || tip != null -> 30.dp
        hasOverdue -> 14.dp
        else -> 3.dp
    }
    val bottomSpace = TabBottomSpace +
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_lazy_column"),
        state = listState
    ) {
        item(key = "panel", contentType = "panel") {
            HomePanel(
                modifier = Modifier
                    .padding(bottom = gapBelowPanel)
                    .onSizeChanged { panel.panelHeight = it.height },
                state = uiState,
                width = width,
                heldPoint = heldPoint,
                onBalanceClick = {
                    if (uiState.hideBalance) {
                        onEvent(HomeEvent.HiddenBalanceClick)
                    } else {
                        nav.navigateTo(AccountsScreen)
                    }
                },
                onAccountClick = { nav.navigateTo(TransactionsScreen(accountId = it)) },
                onOtherAccountsClick = { nav.navigateTo(AccountsScreen) },
                onAddAccount = onAddAccount,
                onHeaderHeight = { panel.headerHeight = it }
            )
        }
        if (uiState.isLoading) return@LazyColumn

        tip?.let { card ->
            item(key = "tip", contentType = "tip") {
                CustomerJourneyCard(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    card = card,
                    onDismiss = { onEvent(HomeEvent.DismissCustomerJourneyCard(card)) }
                )
            }
        }
        if (isEmpty) {
            item(key = "first_transaction", contentType = "first_transaction") {
                FirstTransactionRow(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    onClick = {
                        nav.navigateTo(
                            EditTransactionScreen(initialTransactionId = null, type = TransactionType.EXPENSE)
                        )
                    }
                )
            }
            item(key = "below_first_transaction") { Spacer(Modifier.height(bottomSpace)) }
            return@LazyColumn
        }
        transactions(
            baseData = uiState.baseData,
            upcoming = null,
            setUpcomingExpanded = {},
            overdue = uiState.overdue,
            setOverdueExpanded = { onEvent(HomeEvent.SetOverdueExpanded(it)) },
            history = uiState.history,
            emptyStateText = emptyMonthText,
            lastItemSpacer = bottomSpace,
            shouldShowAccountSpecificColorInTransactions = uiState.shouldShowAccountSpecificColorInTransactions,
            onPayOrGet = { onEvent(HomeEvent.PayOrGetPlanned(it)) },
            onSkipTransaction = { onEvent(HomeEvent.SkipPlanned(it)) },
            onSkipAllTransactions = { onSkipAll() }
        )
    }
}

private val ScrimFrom = 12.dp
