package com.ivy.transactions

import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.IntState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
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
import com.ivy.ui.component.LoadingState
import com.ivy.ui.component.WalletScaffold
import com.ivy.ui.motion.isScreenCurrent
import com.ivy.ui.motion.rememberOpeningParts
import com.ivy.ui.rememberScrollPositionListState
import com.ivy.wallet.domain.data.TransactionHistoryDateDivider
import com.ivy.wallet.domain.pure.data.IncomeExpensePair
import com.ivy.wallet.ui.theme.components.DeleteButton
import com.ivy.wallet.ui.theme.modal.ChoosePeriodModal
import com.ivy.wallet.ui.theme.modal.ChoosePeriodModalData
import com.ivy.wallet.ui.theme.modal.DeleteConfirmationModal
import com.ivy.wallet.ui.theme.modal.DeleteModal
import com.ivy.wallet.ui.theme.modal.edit.AccountModal
import com.ivy.wallet.ui.theme.modal.edit.AccountModalData
import com.ivy.wallet.ui.theme.modal.edit.CategoryModal
import com.ivy.wallet.ui.theme.modal.edit.CategoryModalData
import com.ivy.wallet.ui.theme.wallet.PeriodSelector
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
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
            stringResource(R.string.excluded)
        } else {
            null
        },
        onBack = { nav.back() },
        actions = {
            if ((account != null || category != null) && !isTransfers) {
                EditAndDeleteButtons(
                    onEdit = {
                        if (account != null) {
                            openAccountModal(adjustBalance = false)
                        } else {
                            categoryModalData = CategoryModalData(
                                category = category,
                                autoFocusKeyboard = false
                            )
                        }
                    },
                    onDelete = { onEvent(TransactionsEvent.OnDeleteModal1Visible(true)) }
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

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("item_stats_lazy_column"),
            state = rememberScrollPositionListState(
                key = "item_stats_lazy_column",
                params = (screen.accountId ?: screen.categoryId).toString()
            ),
            contentPadding = innerPadding,
        ) {
            item(key = "hero") {
                TransactionsHero(
                    state = state,
                    onBalanceClick = { openAccountModal(adjustBalance = true) },
                    onTypeClick = { type ->
                        account?.let {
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

            // Transactions that were picked by another screen do not follow a period
            if (!state.initWithTransactions) {
                item(key = "period") {
                    PeriodSelector(
                        modifier = Modifier.fillMaxWidth(),
                        period = state.period,
                        onPreviousMonth = { onEvent(TransactionsEvent.PreviousMonth(screen)) },
                        onNextMonth = { onEvent(TransactionsEvent.NextMonth(screen)) },
                        onShowChoosePeriodModal = {
                            onEvent(
                                TransactionsEvent.OnChoosePeriodModalData(
                                    ChoosePeriodModalData(period = state.period)
                                )
                            )
                        }
                    )
                }
            }

            val quickAddTypes = state.quickAddTypes()
            if (quickAddTypes.isNotEmpty()) {
                item(key = "quick_actions") {
                    QuickActions(
                        types = quickAddTypes,
                        onAdd = { type ->
                            nav.navigateTo(
                                EditTransactionScreen(
                                    initialTransactionId = null,
                                    type = type,
                                    accountId = screen.onlyAccountId(),
                                    categoryId = screen.categoryId
                                )
                            )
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

            transactions(
                baseData = AppBaseData(state.baseCurrency, state.accounts, state.categories),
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
                lastItemSpacer = 24.dp,
                historyRows = historyParts.intValue,
                onPayOrGet = { onEvent(TransactionsEvent.PayOrGet(screen, it)) },
                onSkipTransaction = { onEvent(TransactionsEvent.SkipTransaction(screen, it)) },
                onSkipAllTransactions = { onEvent(TransactionsEvent.SetSkipAllModalVisible(true)) },
                emptyStateTitle = emptyStateTitle,
                emptyStateText = emptyStateText,
                shouldShowAccountSpecificColorInTransactions = state.showAccountColorsInTransactions
            )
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun EditAndDeleteButtons(
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    IconButton(onClick = onEdit, shapes = IconButtonDefaults.shapes()) {
        Icon(
            painter = painterResource(R.drawable.ic_edit),
            contentDescription = stringResource(R.string.edit)
        )
    }
    DeleteButton(onClick = onDelete)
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
private const val PreviewCurrency = "IDR"

@Composable
private fun previewAccount() = Account(
    name = "Cash",
    color = MaterialTheme.colorScheme.tertiary.toArgb(),
    currency = PreviewCurrency,
    icon = "cash",
    id = UUID(0L, 1L)
)

@Composable
private fun previewCategory() = Category(
    name = NotBlankTrimmedString.unsafe("Groceries"),
    color = ColorInt(MaterialTheme.colorScheme.secondary.toArgb()),
    icon = IconAsset.unsafe("groceries"),
    id = CategoryId(UUID(0L, 2L)),
    orderNum = 0.0,
)

@Composable
private fun previewState(
    account: Account?,
    category: Category?,
    history: Boolean = true,
): TransactionsState {
    val cash = previewAccount()
    val groceries = previewCategory()
    fun transaction(id: Long, type: TransactionType, amount: Long, title: String?) = Transaction(
        id = UUID(1L, id),
        accountId = cash.id,
        categoryId = groceries.id.value.takeIf { type == TransactionType.EXPENSE },
        type = type,
        amount = BigDecimal.valueOf(amount),
        title = title,
        dateTime = Instant.parse("2023-01-12T09:00:00Z")
    )
    return TransactionsState(
        screen = TransactionsScreen(accountId = account?.id, categoryId = category?.id?.value),
        isLoading = false,
        period = TimePeriod(month = Month.monthsList().first(), year = 2023),
        baseCurrency = PreviewCurrency,
        currency = PreviewCurrency,
        categories = persistentListOf(groceries),
        accounts = persistentListOf(cash),
        account = account,
        category = category,
        balance = if (account != null) 12_450_000.0 else -462_000.0,
        balanceBaseCurrency = null,
        income = if (account != null) 8_000_000.0 else 0.0,
        expenses = 462_000.0,
        initWithTransactions = false,
        treatTransfersAsIncomeExpense = false,
        history = if (history) {
            listOfNotNull(
                TransactionHistoryDateDivider(
                    date = LocalDate.of(2023, 1, 12),
                    income = if (account != null) 8_000_000.0 else 0.0,
                    expenses = 450_000.0
                ),
                transaction(1L, TransactionType.INCOME, 8_000_000L, "Salary")
                    .takeIf { account != null },
                transaction(2L, TransactionType.EXPENSE, 450_000L, "Weekly shopping"),
                TransactionHistoryDateDivider(LocalDate.of(2023, 1, 11), 0.0, 12_000.0),
                transaction(3L, TransactionType.EXPENSE, 12_000L, null),
            ).toPersistentList()
        } else {
            persistentListOf()
        },
        upcoming = persistentListOf(),
        upcomingExpanded = false,
        upcomingIncome = 0.0,
        upcomingExpenses = 0.0,
        overdue = persistentListOf(
            transaction(4L, TransactionType.EXPENSE, 250_000L, "Netflix").copy(
                dateTime = null,
                dueDate = Instant.parse("2023-01-10T09:00:00Z")
            )
        ).takeIf { history } ?: persistentListOf(),
        overdueExpanded = true,
        overdueIncome = 0.0,
        overdueExpenses = 250_000.0,
        enableDeletionButton = false,
        skipAllModalVisible = false,
        deleteModal1Visible = false,
        choosePeriodModal = null,
        showAccountColorsInTransactions = false
    )
}

@Preview
@Composable
private fun PreviewAccount(theme: Theme = Theme.LIGHT) {
    IvyWalletPreview(theme) {
        UI(
            state = previewState(account = previewAccount(), category = null)
        )
    }
}

@Preview
@Composable
private fun PreviewCategory(theme: Theme = Theme.LIGHT) {
    IvyWalletPreview(theme) {
        UI(
            state = previewState(account = null, category = previewCategory())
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
                account = previewAccount().copy(
                    name = "Savings for the new house",
                    includeInBalance = false
                ),
                category = null,
                history = false
            ).copy(
                baseCurrency = "USD",
                balance = 9_999_999_999_999.0,
                balanceBaseCurrency = 610_000_000.0,
                income = 9_999_999_999_999.0,
                expenses = 0.0
            )
        )
    }
}

/** For screenshot testing */
@Composable
fun TransactionsUiTest(isDark: Boolean) {
    PreviewAccount(if (isDark) Theme.DARK else Theme.LIGHT)
}

/** For screenshot testing */
@Composable
fun CategoryTransactionsUiTest(isDark: Boolean) {
    PreviewCategory(if (isDark) Theme.DARK else Theme.LIGHT)
}

/** For screenshot testing */
@Composable
fun LongEmptyAccountUiTest(isDark: Boolean) {
    PreviewLongEmptyAccount(if (isDark) Theme.DARK else Theme.LIGHT, amoledDark = isDark)
}

private fun TransactionsScreen.onlyAccountId(): UUID? =
    accountId ?: accountIdFilterList.singleOrNull()
