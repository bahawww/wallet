package com.ivy.transactions

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.viewModelScope
import arrow.core.toOption
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.Transaction
import com.ivy.base.legacy.TransactionHistoryItem
import com.ivy.base.legacy.stringRes
import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.db.dao.read.AccountDao
import com.ivy.data.db.dao.write.WritePlannedPaymentRuleDao
import com.ivy.data.db.dao.write.WriteSavingsGoalDao
import com.ivy.data.db.dao.write.WriteTransactionTemplateDao
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.Transaction as DomainTransaction
import com.ivy.data.model.TransactionId
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.TagRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.data.repository.mapper.TransactionMapper
import com.ivy.design.l0_system.RedLight
import com.ivy.domain.features.Features
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.data.model.FromToTimeRange
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.data.model.filterOverdueLegacy
import com.ivy.legacy.data.model.filterUpcomingLegacy
import com.ivy.legacy.data.model.toCloseTimeRange
import com.ivy.legacy.datamodel.Account as LegacyAccount
import com.ivy.legacy.datamodel.temp.toImmutableLegacyTags
import com.ivy.legacy.datamodel.temp.toLegacy
import com.ivy.legacy.datamodel.temp.toLegacyDomain
import com.ivy.legacy.domain.deprecated.logic.AccountCreator
import com.ivy.legacy.utils.dateNowLocal
import com.ivy.legacy.utils.ioThread
import com.ivy.navigation.Navigation
import com.ivy.navigation.TransactionsScreen
import com.ivy.ui.ComposeViewModel
import com.ivy.ui.R
import com.ivy.wallet.domain.action.account.AccTrnsAct
import com.ivy.wallet.domain.action.account.AccountsAct
import com.ivy.wallet.domain.action.account.CalcAccBalanceAct
import com.ivy.wallet.domain.action.account.CalcAccIncomeExpenseAct
import com.ivy.wallet.domain.action.exchange.ExchangeAct
import com.ivy.wallet.domain.action.settings.BaseCurrencyAct
import com.ivy.wallet.domain.action.transaction.LegacyCalcTrnsIncomeExpenseAct
import com.ivy.wallet.domain.action.transaction.LegacyTrnsWithDateDivsAct
import com.ivy.wallet.domain.deprecated.logic.CategoryCreator
import com.ivy.wallet.domain.deprecated.logic.PlannedPaymentsLogic
import com.ivy.wallet.domain.deprecated.logic.WalletAccountLogic
import com.ivy.wallet.domain.deprecated.logic.WalletCategoryLogic
import com.ivy.wallet.domain.pure.data.ClosedTimeRange
import com.ivy.wallet.domain.pure.exchange.ExchangeData
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Stable
@HiltViewModel
class TransactionsViewModel @Inject constructor(
    @param:ApplicationContext
    private val context: Context,
    private val accountRepository: AccountRepository,
    private val accountDao: AccountDao,
    private val categoryRepository: CategoryRepository,
    private val ivyContext: IvyWalletCtx,
    private val nav: Navigation,
    private val accountLogic: WalletAccountLogic,
    private val categoryLogic: WalletCategoryLogic,
    private val categoryCreator: CategoryCreator,
    private val accountCreator: AccountCreator,
    private val plannedPaymentsLogic: PlannedPaymentsLogic,
    private val sharedPrefs: SharedPrefs,
    private val accountsAct: AccountsAct,
    private val accTrnsAct: AccTrnsAct,
    private val trnsWithDateDivsAct: LegacyTrnsWithDateDivsAct,
    private val baseCurrencyAct: BaseCurrencyAct,
    private val calcAccBalanceAct: CalcAccBalanceAct,
    private val calcAccIncomeExpenseAct: CalcAccIncomeExpenseAct,
    private val calcTrnsIncomeExpenseAct: LegacyCalcTrnsIncomeExpenseAct,
    private val exchangeAct: ExchangeAct,
    private val transactionRepository: TransactionRepository,
    private val plannedPaymentRuleWriter: WritePlannedPaymentRuleDao,
    private val savingsGoalWriter: WriteSavingsGoalDao,
    private val transactionTemplateWriter: WriteTransactionTemplateDao,
    private val transactionMapper: TransactionMapper,
    private val tagRepository: TagRepository,
    private val timeProvider: TimeProvider,
    private val timeConverter: TimeConverter,
    private val features: Features
) : ComposeViewModel<TransactionsState, TransactionsEvent>() {

    private var state by mutableStateOf(
        openingState(TransactionsScreen(), ivyContext.selectedPeriod, previous = null)
    )

    /** Ahead of the period of the [state] while its transactions load. */
    private var requestedPeriod = ivyContext.selectedPeriod
    private var loadJob: Job? = null

    @Composable
    override fun uiState(): TransactionsState = state

    /** What is known about the [screen] before its transactions are loaded. */
    fun openingState(screen: TransactionsScreen): TransactionsState =
        openingState(screen, ivyContext.selectedPeriod, previous = state)

    private fun openingState(
        screen: TransactionsScreen,
        period: TimePeriod,
        previous: TransactionsState?,
    ): TransactionsState {
        val accountData = ivyContext.accountsData.find { it.account.id.value == screen.accountId }
        val account = accountData?.account?.toLegacy()
            ?: previous?.accounts?.find { it.id == screen.accountId }
            ?: screen.accountId?.let(ivyContext.accountMap::get)
        val baseCurrency = previous?.baseCurrency.orEmpty()
        return TransactionsState(
            screen = screen,
            isLoading = true,
            period = period,
            isThisMonth = period.isThisMonth(),
            baseCurrency = baseCurrency,
            currency = account?.currency?.takeIf { it.isNotBlank() } ?: baseCurrency,
            categories = previous?.categories ?: persistentListOf(),
            accounts = previous?.accounts ?: persistentListOf(),
            account = account,
            isNewAccount = false,
            category = when {
                screen.isAccountTransfers -> accountTransfersCategory(screen)
                else -> previous?.categories?.find { it.id.value == screen.categoryId }
                    ?: screen.categoryId?.let(ivyContext.categoryMap::get)
            },
            balance = accountData?.balance,
            balanceBaseCurrency = accountData?.balanceBaseCurrency,
            income = 0.0,
            expenses = 0.0,
            initWithTransactions = screen.accountId == null &&
                (screen.transactions.isNotEmpty() || screen.isAccountTransfers),
            treatTransfersAsIncomeExpense = previous?.treatTransfersAsIncomeExpense ?: false,
            history = persistentListOf(),
            upcoming = persistentListOf(),
            upcomingExpanded = previous?.upcomingExpanded ?: false,
            upcomingIncome = 0.0,
            upcomingExpenses = 0.0,
            overdue = persistentListOf(),
            overdueExpanded = previous?.overdueExpanded ?: true,
            overdueIncome = 0.0,
            overdueExpenses = 0.0,
            enableDeletionButton = false,
            skipAllModalVisible = false,
            deleteModal1Visible = false,
            choosePeriodModal = null,
            showAccountColorsInTransactions = previous?.showAccountColorsInTransactions ?: false,
        )
    }

    private fun TimePeriod.isThisMonth(): Boolean {
        val current = TimePeriod.currentMonth(startDayOfMonth = ivyContext.startDayOfMonth)
        return month != null && month?.monthValue == current.month?.monthValue &&
            (year ?: current.year) == current.year
    }

    private val TransactionsScreen.isAccountTransfers: Boolean
        get() = accountId == null && categoryId != null && unspecifiedCategory == true

    /** The transfers of the reports come as a category that is not in the database. */
    private fun accountTransfersCategory(screen: TransactionsScreen): Category = Category(
        name = NotBlankTrimmedString.unsafe(stringRes(R.string.account_transfers)),
        color = ColorInt(RedLight.toArgb()),
        icon = IconAsset.unsafe("transfer"),
        id = CategoryId(requireNotNull(screen.categoryId)),
        orderNum = 0.0,
    )

    private fun Account.toLegacy(): LegacyAccount = LegacyAccount(
        name = name.value,
        color = color.value,
        currency = asset.code,
        icon = icon?.id,
        orderNum = orderNum,
        includeInBalance = includeInBalance,
        id = id.value,
    )

    override fun onEvent(event: TransactionsEvent) {
        when (event) {
            is TransactionsEvent.Delete -> delete(event.screen)
            is TransactionsEvent.EditAccount -> editAccount(
                event.screen,
                event.account,
                event.newBalance
            )

            is TransactionsEvent.EditCategory -> editCategory(event.updatedCategory)
            is TransactionsEvent.NextMonth -> changeMonth(event.screen, 1L)
            is TransactionsEvent.PayOrGet -> payOrGet(event.screen, event.transaction)
            is TransactionsEvent.PreviousMonth -> changeMonth(event.screen, -1L)
            is TransactionsEvent.SetPeriod -> refresh(event.screen, event.period)
            is TransactionsEvent.SkipTransaction -> skipTransaction(event.screen, event.transaction)
            is TransactionsEvent.SkipTransactions -> skipTransactions(
                event.screen,
                event.transactions
            )

            is TransactionsEvent.UpdateAccountDeletionState -> updateAccountDeletionState(
                event.confirmationText
            )

            is TransactionsEvent.SetOverdueExpanded ->
                state = state.copy(overdueExpanded = event.expanded)
            is TransactionsEvent.SetUpcomingExpanded ->
                state = state.copy(upcomingExpanded = event.expanded)
            is TransactionsEvent.SetSkipAllModalVisible ->
                state = state.copy(skipAllModalVisible = event.visible)
            is TransactionsEvent.OnDeleteModal1Visible ->
                state = state.copy(deleteModal1Visible = event.delete)
            is TransactionsEvent.OnChoosePeriodModalData ->
                state = state.copy(choosePeriodModal = event.data)
        }
    }

    private suspend fun TransactionsState.loadAccount(
        accountId: UUID,
        range: FromToTimeRange,
    ): TransactionsState {
        val legacyAccount = accountDao.findById(accountId)?.toLegacyDomain()
            ?: throw DeletedException()
        val account = accountRepository.findById(AccountId(accountId)) ?: throw DeletedException()
        val currency = legacyAccount.currency?.takeIf { it.isNotBlank() } ?: baseCurrency

        val balance = calcAccBalanceAct(CalcAccBalanceAct.Input(account = account)).balance
        val balanceBaseCurrency = balance.takeIf { baseCurrency != currency }
            ?.let { toBaseCurrency(it, currency) }

        val incomeExpensePair = calcAccIncomeExpenseAct(
            CalcAccIncomeExpenseAct.Input(
                account = account,
                range = range.toCloseTimeRange(),
                includeTransfersInCalc = treatTransfersAsIncomeExpense
            )
        ).incomeExpensePair

        val transactions = accTrnsAct(
            AccTrnsAct.Input(accountId = accountId, range = range.toCloseTimeRange())
        ).toLegacyWithTags()
        val upcoming = accountLogic.upcoming(legacyAccount, range).toLegacy()
        val overdue = accountLogic.overdue(legacyAccount, range).toLegacy()

        return copy(
            account = legacyAccount,
            isNewAccount = transactions.isEmpty() && upcoming.isEmpty() && overdue.isEmpty() &&
                hasNoTransactions(accountId),
            currency = currency,
            balance = balance.toDouble(),
            balanceBaseCurrency = balanceBaseCurrency,
            income = incomeExpensePair.income.toDouble(),
            expenses = incomeExpensePair.expense.toDouble(),
            history = withDateDividers(transactions).let { days ->
                if (treatTransfersAsIncomeExpense) {
                    days.withTransfersInTotals(accountId) { toBaseCurrency(it, currency) ?: 0.0 }
                } else {
                    days
                }
            },
            upcomingIncome = accountLogic.calculateUpcomingIncome(legacyAccount, range),
            upcomingExpenses = accountLogic.calculateUpcomingExpenses(legacyAccount, range),
            upcoming = upcoming,
            overdueIncome = accountLogic.calculateOverdueIncome(legacyAccount, range),
            overdueExpenses = accountLogic.calculateOverdueExpenses(legacyAccount, range),
            overdue = overdue,
        )
    }

    private fun List<DomainTransaction>.toLegacy(): ImmutableList<Transaction> =
        with(transactionMapper) { map { it.toEntity().toLegacyDomain() } }.toImmutableList()

    private suspend fun hasNoTransactions(accountId: UUID): Boolean = accTrnsAct(
        AccTrnsAct.Input(accountId = accountId, range = ClosedTimeRange.allTimeIvy(timeProvider))
    ).isEmpty()

    /** Null when there is no exchange rate. */
    private suspend fun TransactionsState.toBaseCurrency(amount: BigDecimal, currency: String): Double? {
        if (currency == baseCurrency) return amount.toDouble()
        return exchangeAct(
            ExchangeAct.Input(
                data = ExchangeData(
                    baseCurrency = baseCurrency,
                    fromCurrency = currency.toOption()
                ),
                amount = amount
            )
        ).orNull()?.toDouble()
    }

    private suspend fun List<DomainTransaction>.toLegacyWithTags(): List<Transaction> = map {
        val tags = tagRepository.findByIds(it.tags).toImmutableLegacyTags()
        with(transactionMapper) { it.toEntity() }.toLegacyDomain(tags = tags)
    }

    /** The transactions of the [screen] as they are now: they can be edited or deleted from it. */
    private suspend fun TransactionsState.pickedTransactions(): List<Transaction> =
        screen.transactions.map { TransactionId(it.id) }
            .chunked(MaxIdsInQuery)
            .flatMap { transactionRepository.findByIds(it) }
            .sortedByDescending { it.time }
            .toLegacyWithTags()

    private fun TransactionsState.isOnScreen(transaction: Transaction): Boolean =
        (screen.accountIdFilterList.isEmpty() || transaction.accountId in screen.accountIdFilterList) &&
            (screen.transactionType == null || transaction.type == screen.transactionType)

    /** Also when its category was deleted, like in the pie chart. */
    private fun TransactionsState.isUnspecified(transaction: Transaction): Boolean =
        categories.none { it.id.value == transaction.categoryId }

    private suspend fun TransactionsState.withDateDividers(
        transactions: List<Transaction>
    ): ImmutableList<TransactionHistoryItem> = trnsWithDateDivsAct(
        LegacyTrnsWithDateDivsAct.Input(
            baseCurrency = baseCurrency,
            transactions = transactions
        )
    ).toImmutableList()

    private suspend fun findCategory(categoryId: UUID): Category =
        categoryRepository.findById(CategoryId(categoryId)) ?: throw DeletedException()

    private suspend fun TransactionsState.loadCategory(
        categoryId: UUID,
        range: FromToTimeRange,
    ): TransactionsState {
        val category = findCategory(categoryId)
        val accountFilterSet = screen.accountIdFilterList.toSet()
        return copy(
            category = category,
            balance = categoryLogic.calculateCategoryBalance(category, range, accountFilterSet),
            income = categoryLogic.calculateCategoryIncome(category, range, accountFilterSet),
            expenses = categoryLogic.calculateCategoryExpenses(category, range, accountFilterSet),
            history = categoryLogic.historyByCategoryAccountWithDateDividers(
                category,
                range,
                accountFilterSet = accountFilterSet,
            ).toImmutableList(),
        ).loadCategoryDuePayments(category, range)
    }

    private suspend fun TransactionsState.loadCategoryOfOneType(
        categoryId: UUID,
        range: FromToTimeRange,
    ): TransactionsState {
        val category = findCategory(categoryId)
        return copy(category = category)
            .withHistory(categoryLogic.historyByCategory(category, range))
            .loadCategoryDuePayments(category, range)
    }

    private suspend fun TransactionsState.loadCategoryWithTransactions(
        categoryId: UUID,
    ): TransactionsState {
        val category = findCategory(categoryId)
        return copy(category = category)
            .withHistory(
                pickedTransactions().filter {
                    it.type != TransactionType.TRANSFER && it.categoryId == categoryId
                }
            )
    }

    private suspend fun TransactionsState.loadCategoryDuePayments(
        category: Category,
        range: FromToTimeRange,
    ): TransactionsState = withDuePayments(
        upcoming = categoryLogic.upcomingByCategoryLegacy(category, range),
        overdue = categoryLogic.overdueByCategoryLegacy(category, range),
    )

    private suspend fun TransactionsState.loadUnspecifiedCategory(
        range: FromToTimeRange
    ): TransactionsState {
        suspend fun duePayments(from: Instant, to: Instant): List<Transaction> =
            transactionRepository.findAllDueToBetween(from, to)
                .map { it.toLegacy(transactionMapper) }
                .filter { isUnspecified(it) }

        return withHistory(
            transactionRepository.findAllBetween(range.from(), range.to())
                .map { it.toLegacy(transactionMapper) }
                .filter { isUnspecified(it) }
        ).withDuePayments(
            upcoming = duePayments(range.upcomingFrom(timeProvider), range.to())
                .filterUpcomingLegacy(timeProvider),
            overdue = duePayments(range.from(), range.overdueTo(timeProvider))
                .filterOverdueLegacy(timeProvider),
        )
    }

    private suspend fun TransactionsState.withHistory(
        transactions: List<Transaction>
    ): TransactionsState {
        val shown = transactions.filter { isOnScreen(it) }
        val (income, expenses) = incomeAndExpenses(shown)
        return copy(
            income = income,
            expenses = expenses,
            balance = income - expenses,
            history = withDateDividers(shown),
        )
    }

    private suspend fun TransactionsState.withDuePayments(
        upcoming: List<Transaction>,
        overdue: List<Transaction>,
    ): TransactionsState {
        val shownUpcoming = upcoming.filter { isOnScreen(it) }.toImmutableList()
        val shownOverdue = overdue.filter { isOnScreen(it) }.toImmutableList()
        val (upcomingIncome, upcomingExpenses) = incomeAndExpenses(shownUpcoming)
        val (overdueIncome, overdueExpenses) = incomeAndExpenses(shownOverdue)
        return copy(
            upcoming = shownUpcoming,
            upcomingIncome = upcomingIncome,
            upcomingExpenses = upcomingExpenses,
            overdue = shownOverdue,
            overdueIncome = overdueIncome,
            overdueExpenses = overdueExpenses,
        )
    }

    private suspend fun TransactionsState.incomeAndExpenses(
        transactions: List<Transaction>
    ): Pair<Double, Double> {
        val incomeExpense = calcTrnsIncomeExpenseAct(
            LegacyCalcTrnsIncomeExpenseAct.Input(
                transactions = transactions,
                accounts = accounts,
                baseCurrency = baseCurrency
            )
        )
        return incomeExpense.income.toDouble() to incomeExpense.expense.toDouble()
    }

    private suspend fun TransactionsState.loadAccountTransfers(): TransactionsState {
        val accountFilterList = screen.accountIdFilterList
        val accountFilterSet = accountFilterList.toSet()
        val transfers = pickedTransactions().filter {
            it.type == TransactionType.TRANSFER &&
                (it.accountId in accountFilterSet || it.toAccountId in accountFilterSet)
        }
        val incomeExpense = calcTrnsIncomeExpenseAct(
            LegacyCalcTrnsIncomeExpenseAct.Input(
                transactions = transfers,
                accounts = accountFilterList.mapNotNull { id -> accounts.find { it.id == id } },
                baseCurrency = baseCurrency
            )
        )
        // A transfer between two of the accounts is both, but the chart shows one of them
        val income = incomeExpense.transferIncome.toDouble()
            .takeIf { screen.transactionType != TransactionType.EXPENSE } ?: 0.0
        val expenses = incomeExpense.transferExpense.toDouble()
            .takeIf { screen.transactionType != TransactionType.INCOME } ?: 0.0
        return copy(
            income = income,
            expenses = expenses,
            balance = income - expenses,
            history = withDateDividers(transfers),
        )
    }

    /** For work that ends later: by then the user may be on another screen. */
    private fun refresh(screen: TransactionsScreen, period: TimePeriod = requestedPeriod) {
        if (screen == state.screen) start(screen, period)
    }

    private fun changeMonth(screen: TransactionsScreen, increment: Long) {
        val month = requestedPeriod.month ?: return
        val year = requestedPeriod.year ?: dateNowLocal().year
        refresh(screen, month.incrementMonthPeriod(ivyContext, increment, year))
    }

    private fun delete(screen: TransactionsScreen) {
        // A load that looks for what is being deleted would fail
        loadJob?.cancel()
        viewModelScope.launch {
            when {
                screen.accountId != null -> {
                    deleteAccount(screen.accountId!!)
                }

                screen.categoryId != null -> {
                    deleteCategory(screen.categoryId!!)
                }
            }
            goBackFrom(screen)
        }
    }

    /** The user can leave the [screen] while its account or category is being deleted. */
    private fun goBackFrom(screen: TransactionsScreen) {
        if (nav.currentScreen == screen) nav.back()
    }

    private suspend fun deleteAccount(accountId: UUID) {
        ioThread {
            plannedPaymentsLogic.dismissRemindersOfAccount(accountId)
            transactionRepository.deleteAllByAccountId(accountId = AccountId(accountId))
            plannedPaymentRuleWriter.deletedByAccountId(accountId = accountId)
            savingsGoalWriter.deleteByAccountId(accountId)
            transactionTemplateWriter.deleteAllByAccountId(accountId)
            accountRepository.deleteById(AccountId(accountId))
        }
    }

    private suspend fun deleteCategory(categoryId: UUID) {
        ioThread {
            categoryRepository.deleteById(CategoryId(categoryId))
        }
    }

    private fun editCategory(updatedCategory: Category) {
        val screen = state.screen
        viewModelScope.launch {
            categoryCreator.editCategory(updatedCategory) { refresh(screen) }
        }
    }

    private fun editAccount(
        screen: TransactionsScreen,
        account: LegacyAccount,
        newBalance: Double,
    ) {
        viewModelScope.launch {
            accountCreator.editAccount(account, newBalance) { refresh(screen) }
        }
    }

    private fun payOrGet(screen: TransactionsScreen, transaction: Transaction) {
        viewModelScope.launch {
            plannedPaymentsLogic.payOrGetLegacy(transaction = transaction) { refresh(screen) }
        }
    }

    private fun skipTransaction(screen: TransactionsScreen, transaction: Transaction) {
        viewModelScope.launch {
            plannedPaymentsLogic.payOrGetLegacy(
                transaction = transaction,
                skipTransaction = true
            ) { refresh(screen) }
        }
    }

    private fun skipTransactions(screen: TransactionsScreen, transactions: List<Transaction>) {
        viewModelScope.launch {
            plannedPaymentsLogic.payOrGetLegacy(
                transactions = transactions,
                skipTransaction = true
            ) { refresh(screen) }
        }
    }

    private fun updateAccountDeletionState(confirmationText: String) {
        state = state.copy(
            enableDeletionButton = state.account?.name == confirmationText ||
                state.category?.name?.value == confirmationText
        )
    }

    fun start(
        screen: TransactionsScreen,
        period: TimePeriod = ivyContext.selectedPeriod,
    ) {
        requestedPeriod = period
        val opening = openingState(screen, period, previous = state)
        // Coming back to the same screen keeps its content until the fresh one is ready
        if (screen != state.screen) state = opening

        // A slower load of another period or screen must not overwrite this one
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val loaded = try {
                ioThread { opening.load() }
            } catch (_: DeletedException) {
                goBackFrom(screen)
                return@launch
            }
            state = loaded.copy(
                upcomingExpanded = state.upcomingExpanded,
                overdueExpanded = state.overdueExpanded,
                enableDeletionButton = state.enableDeletionButton,
                skipAllModalVisible = state.skipAllModalVisible,
                deleteModal1Visible = state.deleteModal1Visible,
                choosePeriodModal = state.choosePeriodModal,
            )
        }
    }

    private suspend fun TransactionsState.load(): TransactionsState {
        val baseCurrency = baseCurrencyAct(Unit)
        val range = period.toRange(ivyContext.startDayOfMonth, timeConverter, timeProvider)
        val accountId = screen.accountId
        val categoryId = screen.categoryId
        val loading = copy(
            isLoading = false,
            baseCurrency = baseCurrency,
            currency = baseCurrency,
            categories = categoryRepository.findAll().toImmutableList(),
            accounts = accountsAct(Unit),
            treatTransfersAsIncomeExpense =
            sharedPrefs.getBoolean(
                SharedPrefs.TRANSFERS_AS_INCOME_EXPENSE,
                SharedPrefs.TRANSFERS_AS_INCOME_EXPENSE_DEFAULT
            ),
            showAccountColorsInTransactions =
            features.showAccountColorsInTransactions.isEnabled(context),
        )
        return with(loading) {
            when {
                accountId != null -> loadAccount(accountId, range)
                screen.isAccountTransfers -> loadAccountTransfers()
                categoryId != null && screen.transactions.isNotEmpty() ->
                    loadCategoryWithTransactions(categoryId)

                categoryId != null && screen.transactionType != null ->
                    loadCategoryOfOneType(categoryId, range)

                categoryId != null -> loadCategory(categoryId, range)
                screen.unspecifiedCategory != true -> error("no id provided")
                screen.transactions.isNotEmpty() ->
                    withHistory(pickedTransactions().filter { isUnspecified(it) })

                else -> loadUnspecifiedCategory(range)
            }
        }
    }

    /** The account or the category of the screen is not in the database any more. */
    private class DeletedException : Exception()

    private companion object {
        /** SQLite of old Android versions takes at most 999 parameters. */
        const val MaxIdsInQuery = 500
    }
}
