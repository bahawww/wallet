package com.ivy.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.IntState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.base.legacy.Theme
import com.ivy.base.legacy.Transaction
import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.design.api.LocalTimeConverter
import com.ivy.design.api.LocalTimeFormatter
import com.ivy.design.api.LocalTimeProvider
import com.ivy.design.system.screenTitle
import com.ivy.design.utils.thenIf
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.data.AppBaseData
import com.ivy.legacy.data.LegacyDueSection
import com.ivy.legacy.data.model.Month
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.ivyWalletCtx
import com.ivy.legacy.ui.component.transaction.transactions
import com.ivy.legacy.utils.horizontalSwipeListener
import com.ivy.legacy.utils.rememberSwipeListenerState
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.PieChartStatisticScreen
import com.ivy.navigation.TransactionsScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.component.BackButton
import com.ivy.ui.component.BarIconButton
import com.ivy.ui.component.FirstTransactionRow
import com.ivy.ui.component.LoadingState
import com.ivy.ui.component.NeutralButton
import com.ivy.ui.component.TabBottomSpace
import com.ivy.ui.component.TopBarHeight
import com.ivy.ui.component.TopBarTitle
import com.ivy.ui.component.WalletScaffold
import com.ivy.ui.component.isScrolledPast
import com.ivy.ui.motion.isScreenCurrent
import com.ivy.ui.motion.rememberOpeningParts
import com.ivy.ui.rememberScrollPositionListState
import com.ivy.wallet.domain.data.TransactionHistoryDateDivider
import com.ivy.wallet.domain.pure.data.IncomeExpensePair
import com.ivy.wallet.ui.theme.modal.ChoosePeriodModal
import com.ivy.wallet.ui.theme.modal.ChoosePeriodModalData
import com.ivy.wallet.ui.theme.modal.DeleteConfirmationModal
import com.ivy.wallet.ui.theme.modal.DeleteModal
import com.ivy.wallet.ui.theme.modal.edit.AccountModal
import com.ivy.wallet.ui.theme.modal.edit.AccountModalData
import com.ivy.wallet.ui.theme.modal.edit.CategoryModal
import com.ivy.wallet.ui.theme.modal.edit.CategoryModalData
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.delay

@Composable
fun BoxWithConstraintsScope.TransactionsScreen(screen: TransactionsScreen) {
    val viewModel: TransactionsViewModel = screenScopedViewModel()

    // The screen can come back before it is gone, when another one used the same view model
    val isCurrent = isScreenCurrent()
    LaunchedEffect(screen, isCurrent) {
        if (isCurrent) viewModel.start(screen)
    }

    UI(
        state = viewModel.stateOf(screen),
        onEvent = viewModel::onEvent
    )
}

/**
 * The viewModel is shared by all the screens of this type, so on the first frame of a screen, and
 * while it leaves, the state may be of another one. The screen never shows that.
 */
@Composable
private fun TransactionsViewModel.stateOf(screen: TransactionsScreen): TransactionsState {
    val current = uiState()
    val own = remember(screen) { mutableStateOf(openingState(screen)) }
    if (current.screen == screen) own.value = current
    return own.value
}

@Suppress("LongMethod")
@Composable
private fun BoxWithConstraintsScope.UI(
    state: TransactionsState,
    onEvent: (TransactionsEvent) -> Unit = {},
) {
    val screen = state.screen
    val nav = navigation()
    val account = state.account
    val category = state.category
    // The transfers of the reports come as a made-up category, which can not be edited
    val isTransfers = screen.unspecifiedCategory == true && screen.transactions.isNotEmpty()
    val canEdit = (account != null || category != null) && !isTransfers

    var categoryModalData: CategoryModalData? by remember { mutableStateOf(null) }
    var accountModalData: AccountModalData? by remember { mutableStateOf(null) }

    fun openAccountModal(adjustBalance: Boolean) {
        // The modal corrects the balance by the difference, so it needs the loaded one
        val balance = state.balance.takeUnless { state.isLoading } ?: return
        accountModalData = AccountModalData(
            account = account,
            baseCurrency = state.currency,
            balance = balance,
            adjustBalanceMode = adjustBalance,
            autoFocusKeyboard = false
        )
    }

    fun addTransaction(type: TransactionType) {
        nav.navigateTo(
            EditTransactionScreen(
                initialTransactionId = null,
                type = type,
                accountId = screen.accountId
            )
        )
    }

    val listState = rememberScrollPositionListState(
        key = "item_stats_lazy_column",
        params = (screen.accountId ?: screen.categoryId).toString()
    )
    val swipeListenerState = rememberSwipeListenerState()
    WalletScaffold(
        modifier = Modifier.thenIf(!state.initWithTransactions) {
            horizontalSwipeListener(
                sensitivity = 150,
                state = swipeListenerState,
                onSwipeLeft = { onEvent(TransactionsEvent.NextMonth(screen)) },
                onSwipeRight = { onEvent(TransactionsEvent.PreviousMonth(screen)) }
            )
        },
        title = account?.name
            ?: category?.name?.value
            ?: if (screen.unspecifiedCategory == true) stringResource(R.string.unspecified) else "",
        subtitle = if (account?.includeInBalance == false) {
            stringResource(R.string.not_in_total_balance)
        } else {
            null
        },
        onBack = { nav.back() },
        actions = {
            PeriodOrTotal(
                // Transactions that were picked by another screen do not follow a period
                period = state.period.takeUnless { state.initWithTransactions },
                total = state.total.amount?.let { amountText(it, state.currency) }.orEmpty(),
                isTotalShown = listState.isScrolledPast(HeaderBottom),
                onPeriodClick = {
                    onEvent(
                        TransactionsEvent.OnChoosePeriodModalData(
                            ChoosePeriodModalData(period = state.period)
                        )
                    )
                }
            )
            if (canEdit) {
                BarIconButton(
                    icon = R.drawable.ic_pencil,
                    contentDescription = stringResource(R.string.edit),
                    onClick = {
                        if (account != null) {
                            openAccountModal(adjustBalance = false)
                        } else {
                            categoryModalData = CategoryModalData(
                                category = category,
                                autoFocusKeyboard = false
                            )
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        val isSlow by produceState(initialValue = false, state.isLoading) {
            value = false
            if (state.isLoading) {
                delay(LoadingIndicatorDelayMillis)
                value = true
            }
        }
        val period = state.period.toDisplayLong(
            startDateOfMonth = ivyWalletCtx().startDayOfMonth,
            timeProvider = LocalTimeProvider.current,
            timeConverter = LocalTimeConverter.current,
            timeFormatter = LocalTimeFormatter.current,
        )
        val emptyStateTitle = stringResource(R.string.no_transactions)
        val emptyStateText = stringResource(R.string.no_transactions_for_period, period)
        val historyParts = rememberHistoryParts(state.isLoading)
        // The add button of the app floats over these screens
        val hasAddButton = screen.accountId != null || screen.categoryId != null

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("item_stats_lazy_column"),
            state = listState,
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding(),
                bottom = innerPadding.calculateBottomPadding() + if (hasAddButton) TabBottomSpace else 24.dp
            ),
        ) {
            item(key = "header") {
                TransactionsHeader(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    state = state,
                    onBalanceClick = { openAccountModal(adjustBalance = true) }
                )
            }
            if (state.isOfAccount) {
                item(key = "actions") {
                    AccountActions(
                        modifier = Modifier.padding(start = 16.dp, top = 20.dp, end = 16.dp),
                        onTransfer = { addTransaction(TransactionType.TRANSFER) },
                        onAdjustBalance = { openAccountModal(adjustBalance = true) }
                    )
                }
            }
            if (state.isNewAccount) {
                item(key = "first") {
                    FirstTransactionRow(
                        modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp),
                        onClick = { addTransaction(TransactionType.EXPENSE) }
                    )
                }
            } else if (state.hasBothDirections) {
                item(key = "money") {
                    MoneyInAndOut(
                        modifier = Modifier.padding(
                            start = 16.dp,
                            top = if (state.isOfAccount) 16.dp else 20.dp,
                            end = 16.dp
                        ),
                        state = state,
                        onTypeClick = account?.takeUnless { state.isLoading }?.let {
                            { type ->
                                nav.navigateTo(
                                    PieChartStatisticScreen(
                                        type = type,
                                        accountList = persistentListOf(it.id),
                                        filterExcluded = false,
                                        treatTransfersAsIncomeExpense =
                                        state.treatTransfersAsIncomeExpense
                                    )
                                )
                            }
                        }
                    )
                }
            }

            if (state.isLoading) {
                if (isSlow) {
                    item(key = "loading") {
                        LoadingState(Modifier.animateItem().padding(vertical = 48.dp))
                    }
                }
                return@LazyColumn
            }

            if (!state.isNewAccount) {
                transactions(
                    state = state,
                    historyRows = historyParts.intValue,
                    emptyStateTitle = emptyStateTitle,
                    emptyStateText = emptyStateText,
                    onEvent = onEvent
                )
            }
            if (canEdit) {
                item(key = "delete") {
                    NeutralButton(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, top = 24.dp, end = 16.dp)
                            .testTag("delete_button"),
                        text = stringResource(
                            if (account != null) R.string.delete_account else R.string.delete_category
                        ),
                        contentColor = MaterialTheme.colorScheme.error,
                        onClick = { onEvent(TransactionsEvent.OnDeleteModal1Visible(true)) }
                    )
                }
            }
        }
    }

    DeleteModals(
        account = account,
        category = category,
        updateAccountNameConfirmation = {
            onEvent(TransactionsEvent.UpdateAccountDeletionState(it))
        },
        enableDeletionButton = state.enableDeletionButton,
        onDelete = { onEvent(TransactionsEvent.Delete(screen)) },
        skipAllModalVisible = state.skipAllModalVisible,
        onSkipAllModalVisible = { onEvent(TransactionsEvent.SetSkipAllModalVisible(it)) },
        onSkipAllTransactions = { onEvent(TransactionsEvent.SkipTransactions(screen, it)) },
        overdue = state.overdue,
        deleteModal1Visible = state.deleteModal1Visible,
        setDeleteModal1Visible = { onEvent(TransactionsEvent.OnDeleteModal1Visible(it)) }
    )

    CategoryModal(
        modal = categoryModalData,
        onCreateCategory = { },
        onEditCategory = { onEvent(TransactionsEvent.EditCategory(it)) },
        dismiss = { categoryModalData = null }
    )

    AccountModal(
        modal = accountModalData,
        onCreateAccount = { },
        onEditAccount = { updatedAccount, newBalance ->
            onEvent(TransactionsEvent.EditAccount(screen, updatedAccount, newBalance))
        },
        dismiss = { accountModalData = null }
    )

    ChoosePeriodModal(
        modal = state.choosePeriodModal,
        dismiss = { onEvent(TransactionsEvent.OnChoosePeriodModalData(null)) }
    ) {
        onEvent(TransactionsEvent.SetPeriod(screen = screen, period = it))
    }
}

/**
 * A screen that comes back has its rows already. It needs all of them on the first frame, to find the
 * one that it was opened from.
 */
@Composable
private fun rememberHistoryParts(isLoading: Boolean): IntState {
    val wasLoading = remember { isLoading }
    return rememberOpeningParts(loaded = wasLoading && !isLoading)
}

private fun LazyListScope.transactions(
    state: TransactionsState,
    historyRows: Int,
    emptyStateTitle: String,
    emptyStateText: String,
    onEvent: (TransactionsEvent) -> Unit,
) {
    val screen = state.screen
    transactions(
        baseData = AppBaseData(state.baseCurrency, state.accounts, state.categories),
        forAccount = screen.accountId,
        dueCurrency = state.currency,
        upcoming = LegacyDueSection(
            trns = state.upcoming,
            stats = IncomeExpensePair(
                income = state.upcomingIncome.toBigDecimal(),
                expense = state.upcomingExpenses.toBigDecimal()
            ),
            expanded = state.upcomingExpanded
        ),
        setUpcomingExpanded = { onEvent(TransactionsEvent.SetUpcomingExpanded(it)) },
        overdue = LegacyDueSection(
            trns = state.overdue,
            stats = IncomeExpensePair(
                income = state.overdueIncome.toBigDecimal(),
                expense = state.overdueExpenses.toBigDecimal()
            ),
            expanded = state.overdueExpanded
        ),
        setOverdueExpanded = { onEvent(TransactionsEvent.SetOverdueExpanded(it)) },
        history = state.history,
        lastItemSpacer = 0.dp,
        historyRows = historyRows,
        onPayOrGet = { onEvent(TransactionsEvent.PayOrGet(screen, it)) },
        onSkipTransaction = { onEvent(TransactionsEvent.SkipTransaction(screen, it)) },
        onSkipAllTransactions = { onEvent(TransactionsEvent.SetSkipAllModalVisible(true)) },
        emptyStateTitle = emptyStateTitle,
        emptyStateText = emptyStateText,
        shouldShowAccountSpecificColorInTransactions = state.showAccountColorsInTransactions
    )
}

@Composable
private fun BoxWithConstraintsScope.DeleteModals(
    deleteModal1Visible: Boolean,
    setDeleteModal1Visible: (Boolean) -> Unit,
    account: Account?,
    category: Category?,
    updateAccountNameConfirmation: (String) -> Unit,
    enableDeletionButton: Boolean,
    onDelete: () -> Unit,
    skipAllModalVisible: Boolean,
    onSkipAllModalVisible: (Boolean) -> Unit,
    onSkipAllTransactions: (List<Transaction>) -> Unit,
    overdue: ImmutableList<Transaction>,
) {
    var deleteModal3Visible by remember { mutableStateOf(false) }

    DeleteModal(
        visible = deleteModal1Visible,
        title = stringResource(R.string.confirm_deletion),
        description = if (account != null) {
            stringResource(R.string.account_confirm_deletion_description)
        } else {
            stringResource(R.string.category_confirm_deletion_description)
        },
        dismiss = {
            setDeleteModal1Visible(false)
        }
    ) {
        deleteModal3Visible = true
    }

    DeleteConfirmationModal(
        visible = deleteModal3Visible,
        title = stringResource(id = R.string.confirm_deletion),
        description = if (account != null) {
            stringResource(
                id = R.string.account_confirm_deletion_type_account_name,
                account.name
            )
        } else {
            stringResource(R.string.please_type_category_name, category?.name?.value ?: "")
        },
        hint = stringResource(if (account != null) R.string.account_name else R.string.category_name),
        onAccountNameChange = updateAccountNameConfirmation,
        enableDeletionButton = enableDeletionButton,
        dismiss = {
            updateAccountNameConfirmation("")
            deleteModal3Visible = false
            setDeleteModal1Visible(false)
        }
    ) {
        onDelete()
        updateAccountNameConfirmation("")
        setDeleteModal1Visible(false)
    }

    DeleteModal(
        visible = skipAllModalVisible,
        title = stringResource(R.string.confirm_skip_all),
        description = stringResource(R.string.confirm_skip_all_description),
        dismiss = {
            onSkipAllModalVisible(false)
        }
    ) {
        onSkipAllTransactions(overdue)
        onSkipAllModalVisible(false)
    }
}

private const val LoadingIndicatorDelayMillis = 300L

/** The number of the header is gone when the list is scrolled this far. */
private val HeaderBottom = 96.dp

private const val PreviewCurrency = "IDR"

private fun previewAccount(id: Long, name: String, icon: String) = Account(
    name = name,
    color = Color.Gray.toArgb(),
    currency = PreviewCurrency,
    icon = icon,
    id = UUID(0L, id)
)

private fun previewCategory(id: Long, name: String, icon: String) = Category(
    name = NotBlankTrimmedString.unsafe(name),
    color = ColorInt(Color.Gray.toArgb()),
    icon = IconAsset.unsafe(icon),
    id = CategoryId(UUID(2L, id)),
    orderNum = 0.0,
)

private val previewBank = previewAccount(1L, "BCA", "bank")
private val previewSavings = previewAccount(2L, "Dana darurat", "savings")
private val previewSalary = previewCategory(1L, "Gaji", "cash")
private val previewFun = previewCategory(2L, "Hiburan", "games")
private val previewGroceries = previewCategory(3L, "Belanja", "groceries")

private fun previewTransaction(
    id: Long,
    title: String?,
    amount: Long,
    day: Int,
    category: Category? = null,
    type: TransactionType = TransactionType.EXPENSE,
) = Transaction(
    id = UUID(1L, id),
    accountId = previewBank.id,
    toAccountId = previewSavings.id.takeIf { type == TransactionType.TRANSFER },
    categoryId = category?.id?.value,
    type = type,
    amount = BigDecimal.valueOf(amount),
    title = title,
    dateTime = LocalDate.of(2023, 12, day).atTime(9, 0).toInstant(ZoneOffset.UTC)
)

private fun previewDay(day: Int, income: Double = 0.0, expenses: Double = 0.0) =
    TransactionHistoryDateDivider(LocalDate.of(2023, 12, day), income, expenses)

private val previewHistory = persistentListOf(
    previewDay(23, income = 10_000_000.0, expenses = 1_750_000.0),
    previewTransaction(1L, "Simpan ke Dana darurat", 1_750_000L, day = 23, type = TransactionType.TRANSFER),
    previewTransaction(2L, "Gaji Desember", 10_000_000L, 23, previewSalary, TransactionType.INCOME),
    previewDay(22, expenses = 120_000.0),
    previewTransaction(3L, "CGV", 120_000L, day = 22, category = previewFun),
    previewDay(21, expenses = 500_000.0),
    previewTransaction(4L, "Isi saldo GoPay", 500_000L, day = 21, type = TransactionType.TRANSFER),
    previewDay(20, expenses = 392_500.0),
    previewTransaction(5L, "Superindo", 312_500L, day = 20, category = previewGroceries),
    previewTransaction(6L, null, 80_000L, day = 20, category = previewGroceries),
)

@Composable
private fun previewState(account: Account?, category: Category? = null) = TransactionsState(
    screen = TransactionsScreen(accountId = account?.id, categoryId = category?.id?.value),
    isLoading = false,
    period = TimePeriod(month = Month.fromMonthValue(12), year = 2023),
    isThisMonth = true,
    baseCurrency = PreviewCurrency,
    currency = PreviewCurrency,
    categories = persistentListOf(previewSalary, previewFun, previewGroceries),
    accounts = persistentListOf(previewBank, previewSavings),
    account = account,
    isNewAccount = false,
    category = category,
    balance = 8_465_500.0,
    balanceBaseCurrency = null,
    income = 10_000_000.0,
    expenses = 5_398_500.0,
    initWithTransactions = false,
    treatTransfersAsIncomeExpense = false,
    history = previewHistory,
    upcoming = persistentListOf(),
    upcomingExpanded = false,
    upcomingIncome = 0.0,
    upcomingExpenses = 0.0,
    overdue = persistentListOf(),
    overdueExpanded = true,
    overdueIncome = 0.0,
    overdueExpenses = 0.0,
    enableDeletionButton = false,
    skipAllModalVisible = false,
    deleteModal1Visible = false,
    choosePeriodModal = null,
    showAccountColorsInTransactions = false
)

@Preview
@Composable
private fun PreviewAccount(theme: Theme = Theme.LIGHT) {
    IvyWalletPreview(theme) { UI(state = previewState(previewBank)) }
}

/** Before its first transaction. */
@Preview
@Composable
private fun PreviewNewAccount(theme: Theme = Theme.LIGHT) {
    IvyWalletPreview(theme) {
        UI(
            state = previewState(previewBank).copy(
                isNewAccount = true,
                balance = 0.0,
                income = 0.0,
                expenses = 0.0,
                history = persistentListOf()
            )
        )
    }
}

/** With a payment that is overdue, and expenses only. */
@Preview
@Composable
private fun PreviewCategory(theme: Theme = Theme.LIGHT) {
    IvyWalletPreview(theme) {
        UI(
            state = previewState(account = null, category = previewGroceries).copy(
                balance = -392_500.0,
                income = 0.0,
                expenses = 392_500.0,
                history = previewHistory.takeLast(3).toPersistentList(),
                overdue = persistentListOf(
                    previewTransaction(7L, "Langganan sayur", 250_000L, day = 1, category = previewGroceries)
                        .copy(dateTime = null, dueDate = Instant.parse("2023-12-10T09:00:00Z"))
                ),
                overdueExpenses = 250_000.0
            )
        )
    }
}

/** An account in another currency with the longest texts, and nothing in the period. */
@Preview(widthDp = 360, heightDp = 640, fontScale = 1.3f)
@Composable
private fun PreviewLongEmptyAccount(
    theme: Theme = Theme.LIGHT,
    amoledDark: Boolean = false,
) {
    IvyWalletPreview(theme, amoledDark) {
        UI(
            state = previewState(
                previewSavings.copy(
                    name = "Tabungan untuk rumah baru",
                    includeInBalance = false
                )
            ).copy(
                baseCurrency = "USD",
                balance = -9_999_999_999_999.0,
                balanceBaseCurrency = -610_000_000.0,
                income = 9_999_999_999_999.0,
                expenses = 0.0,
                history = persistentListOf()
            )
        )
    }
}

/** The two things that share a place in the bar. */
@Preview
@Composable
private fun PreviewBar(theme: Theme = Theme.LIGHT) {
    IvyWalletPreview(theme) {
        Column(Modifier.statusBarsPadding()) {
            listOf("Dana darurat" to 2_000_000.0, "BCA" to 9_999_999_999_999.0).forEach { (name, balance) ->
                listOf(false, true).forEach { isTotalShown ->
                    Row(
                        modifier = Modifier
                            .height(TopBarHeight)
                            .padding(start = 8.dp, end = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BackButton(onClick = {})
                        TopBarTitle(text = name, style = MaterialTheme.typography.screenTitle)
                        PeriodOrTotal(
                            period = TimePeriod(month = Month.fromMonthValue(12)),
                            total = amountText(balance, PreviewCurrency),
                            isTotalShown = { isTotalShown },
                            onPeriodClick = {}
                        )
                        BarIconButton(R.drawable.ic_pencil, stringResource(R.string.edit), onClick = {})
                    }
                }
            }
        }
    }
}

/** For screenshot testing */
@Composable
fun TransactionsUiTest(isDark: Boolean) = PreviewAccount(themeOf(isDark))

/** For screenshot testing */
@Composable
fun NewAccountUiTest(isDark: Boolean) = PreviewNewAccount(themeOf(isDark))

/** For screenshot testing */
@Composable
fun CategoryTransactionsUiTest(isDark: Boolean) = PreviewCategory(themeOf(isDark))

/** For screenshot testing */
@Composable
fun LongEmptyAccountUiTest(isDark: Boolean) =
    PreviewLongEmptyAccount(themeOf(isDark), amoledDark = isDark)

/** For screenshot testing */
@Composable
fun TransactionsBarUiTest(isDark: Boolean) = PreviewBar(themeOf(isDark))

private fun themeOf(isDark: Boolean) = if (isDark) Theme.DARK else Theme.LIGHT
