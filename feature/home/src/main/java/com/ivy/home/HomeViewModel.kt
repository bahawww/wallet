package com.ivy.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.lifecycle.viewModelScope
import arrow.core.toOption
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.Transaction
import com.ivy.base.legacy.TransactionHistoryItem
import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.model.Account
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.ExchangeRatesRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.data.repository.mapper.TransactionMapper
import com.ivy.domain.features.Features
import com.ivy.home.customerjourney.CustomerJourneyCardModel
import com.ivy.home.customerjourney.CustomerJourneyCardsProvider
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.data.AppBaseData
import com.ivy.legacy.data.LegacyDueSection
import com.ivy.legacy.data.model.FromToTimeRange
import com.ivy.legacy.data.model.Month
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.data.model.toUTCCloseTimeRange
import com.ivy.legacy.datamodel.temp.toLegacyDomain
import com.ivy.legacy.domain.deprecated.logic.AccountCreator
import com.ivy.legacy.ui.component.PartOfTotal
import com.ivy.legacy.ui.component.partsOfTotal
import com.ivy.legacy.utils.dateNowLocal
import com.ivy.legacy.utils.ioThread
import com.ivy.ui.ComposeViewModel
import com.ivy.wallet.domain.action.account.AccountsAct
import com.ivy.wallet.domain.action.exchange.ExchangeAct
import com.ivy.wallet.domain.action.global.StartDayOfMonthAct
import com.ivy.wallet.domain.action.settings.SettingsAct
import com.ivy.wallet.domain.action.transaction.HistoryWithDateDivsAct
import com.ivy.wallet.domain.action.viewmodel.account.AccountDataAct
import com.ivy.wallet.domain.action.viewmodel.home.OverdueAct
import com.ivy.wallet.domain.action.viewmodel.home.ShouldHideBalanceAct
import com.ivy.wallet.domain.action.viewmodel.home.UpcomingAct
import com.ivy.wallet.domain.action.viewmodel.home.UpdateAccCacheAct
import com.ivy.wallet.domain.action.viewmodel.home.UpdateCategoriesCacheAct
import com.ivy.wallet.domain.deprecated.logic.PlannedPaymentsLogic
import com.ivy.wallet.domain.deprecated.logic.model.CreateAccountData
import com.ivy.wallet.domain.pure.data.IncomeExpensePair
import com.ivy.wallet.domain.pure.exchange.ExchangeData
import dagger.hilt.android.lifecycle.HiltViewModel
import java.math.BigDecimal
import java.time.Instant
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Stable
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val ivyContext: IvyWalletCtx,
    private val plannedPaymentsLogic: PlannedPaymentsLogic,
    private val customerJourneyLogic: CustomerJourneyCardsProvider,
    private val historyWithDateDivsAct: HistoryWithDateDivsAct,
    private val accountDataAct: AccountDataAct,
    private val exchangeAct: ExchangeAct,
    private val settingsAct: SettingsAct,
    private val accountsAct: AccountsAct,
    private val accountRepository: AccountRepository,
    private val transactionRepository: TransactionRepository,
    private val categoryRepository: CategoryRepository,
    private val upcomingAct: UpcomingAct,
    private val overdueAct: OverdueAct,
    private val startDayOfMonthAct: StartDayOfMonthAct,
    private val shouldHideBalanceAct: ShouldHideBalanceAct,
    private val updateAccCacheAct: UpdateAccCacheAct,
    private val updateCategoriesCacheAct: UpdateCategoriesCacheAct,
    private val accountCreator: AccountCreator,
    private val exchangeRatesRepository: ExchangeRatesRepository,
    private val dataObserver: DataObserver,
    private val transactionMapper: TransactionMapper,
    private val timeProvider: TimeProvider,
    private val timeConverter: TimeConverter,
    private val features: Features,
    private val sharedPrefs: SharedPrefs,
) : ComposeViewModel<HomeState, HomeEvent>() {
    private var period by mutableStateOf(ivyContext.selectedPeriod)
    private var baseData by mutableStateOf(
        AppBaseData(
            baseCurrency = "",
            accounts = persistentListOf(),
            categories = persistentListOf()
        )
    )
    private var history by mutableStateOf<ImmutableList<TransactionHistoryItem>>(persistentListOf())
    private var parts by mutableStateOf<ImmutableList<PartOfTotal>>(persistentListOf())
    private var spending by mutableStateOf<Spending?>(null)
    private var hasTransactions by mutableStateOf(true)
    private var overdue by mutableStateOf(
        LegacyDueSection(
            trns = persistentListOf(),
            stats = IncomeExpensePair.zero(),
            expanded = false,
        )
    )
    private var customerJourneyCard by mutableStateOf<CustomerJourneyCardModel?>(null)
    private var hideBalance by mutableStateOf(false)
    private var isLoading by mutableStateOf(true)

    private var reloadJob: Job? = null

    @Composable
    override fun uiState(): HomeState {
        LaunchedEffect(Unit) {
            // The viewModel outlives the tab, and a tab that leaves must not take the load along
            viewModelScope.launch { start() }
        }

        LaunchedEffect(Unit) {
            // The rates of a new installation arrive after the first totals are calculated
            exchangeRatesRepository.findAll().distinctUntilChanged().drop(1).collect {
                viewModelScope.launch { reload() }
            }
        }

        LaunchedEffect(Unit) {
            dataObserver.writeEvents.collect { event ->
                if (event is DataWriteEvent.TransactionsChange) viewModelScope.launch { reload() }
            }
        }

        return HomeState(
            isLoading = isLoading,
            hasTransactions = hasTransactions,
            period = period,
            baseData = baseData,
            // The number is always the sum of the accounts below it
            balance = parts.sumOf { it.amount },
            parts = parts,
            hideBalance = hideBalance,
            spending = spending,
            history = history,
            overdue = overdue,
            customerJourneyCard = customerJourneyCard,
            shouldShowAccountSpecificColorInTransactions = getShouldShowAccountSpecificColorInTransactions()
        )
    }

    @Composable
    fun getShouldShowAccountSpecificColorInTransactions(): Boolean {
        return features.showAccountColorsInTransactions.asEnabledState()
    }

    override fun onEvent(event: HomeEvent) {
        viewModelScope.launch {
            when (event) {
                HomeEvent.HiddenBalanceClick -> onHiddenBalanceClick()
                is HomeEvent.SetHideBalance -> storeHideBalance(event.hide)
                is HomeEvent.CreateAccount -> createAccount(event.data)
                is HomeEvent.PayOrGetPlanned -> payOrGetPlanned(event.transaction)
                is HomeEvent.SkipPlanned -> skipPlanned(event.transaction)
                is HomeEvent.SkipAllPlanned -> skipAllPlanned(event.transactions)
                is HomeEvent.SetPeriod -> reload(event.period)
                HomeEvent.SelectNextMonth -> selectMonthAfter(1L)
                HomeEvent.SelectPreviousMonth -> selectMonthAfter(-1L)
                is HomeEvent.SetOverdueExpanded -> setOverdueExpanded(event.expanded)
                is HomeEvent.DismissCustomerJourneyCard -> dismissCustomerJourneyCard(event.card)
            }
        }
    }

    private suspend fun start() {
        ivyContext.initSelectedPeriodInMemory(startDayOfMonth = startDayOfMonthAct(Unit))
        reload()
    }

    private suspend fun reload(timePeriod: TimePeriod = ivyContext.selectedPeriod) {
        reloadJob?.cancel()
        reloadJob = currentCoroutineContext()[Job]

        // Later, its name is shown together with its numbers
        if (isLoading) period = timePeriod

        val settings = settingsAct(Unit)

        // This method is used to restore the theme when user imports locally backed up data
        ivyContext.switchTheme(theme = settings.theme)
        ivyContext.switchAmoledDark(sharedPrefs.getBoolean(SharedPrefs.AMOLED_DARK_MODE, false))

        val range = rangeOf(timePeriod)
        val timeRange = range.toUTCCloseTimeRange()

        val accounts = updateAccCacheAct(accountsAct(Unit))
        val categories = updateCategoriesCacheAct(categoryRepository.findAll())
        val accountsInBalance = accountRepository.findAll().filter { it.includeInBalance }

        // Goes through all transactions of all accounts
        val accountData = withContext(Dispatchers.Default) {
            accountDataAct(
                AccountDataAct.Input(
                    accounts = accountsInBalance.toImmutableList(),
                    baseCurrency = settings.baseCurrency,
                    range = timeRange
                )
            )
        }
        val hasRecorded = transactionRepository.countHappenedTransactions().value > 0
        val trnHistory = historyWithDateDivsAct(
            HistoryWithDateDivsAct.Input(
                range = timeRange,
                baseCurrency = settings.baseCurrency
            )
        )
        val planned = upcomingAct(
            UpcomingAct.Input(baseCurrency = settings.baseCurrency, range = timeRange)
        ).upcoming.expense
        val overdueResult = overdueAct(
            OverdueAct.Input(baseCurrency = settings.baseCurrency, toRange = timeRange.to)
        )
        val overdueTrns = with(transactionMapper) {
            overdueResult.overdueTrns.map { it.toEntity().toLegacyDomain() }.toImmutableList()
        }
        val newSpending = loadSpending(
            period = timePeriod,
            accounts = accountsInBalance,
            planned = planned.toDouble(),
            currency = settings.baseCurrency
        )
        val card = ioThread { customerJourneyLogic.loadCard() }
        ivyContext.updateBalances(accountData)
        // As late as possible: the eye can be tapped while this loads
        val newHideBalance = shouldHideBalanceAct(Unit)

        // All at once: the screen never mixes the numbers of two loads
        Snapshot.withMutableSnapshot {
            period = timePeriod
            hideBalance = newHideBalance
            baseData = AppBaseData(
                baseCurrency = settings.baseCurrency,
                categories = categories.toImmutableList(),
                accounts = accounts.toImmutableList()
            )
            hasTransactions = hasRecorded
            parts = partsOfTotal(accountData, settings.baseCurrency)
            spending = newSpending
            history = trnHistory
            overdue = LegacyDueSection(
                trns = overdueTrns,
                stats = overdueResult.overdue,
                expanded = overdue.expanded
            )
            customerJourneyCard = card
            isLoading = false
        }
    }

    private suspend fun loadSpending(
        period: TimePeriod,
        accounts: List<Account>,
        planned: Double,
        currency: String,
    ): Spending = withContext(Dispatchers.Default) {
        val range = rangeOf(period)
        val earlierMonths = period.monthsBefore(MonthsOfAverage).map(::rangeOf)
        val transactions = transactionRepository.findAllBetween(
            startDate = earlierMonths.firstOrNull()?.from() ?: range.from(),
            endDate = range.to()
        )
        val currencyOfAccount = accounts.associate { it.id.value to it.asset.code }
        val spentPerDay = transactions.spentPerDay(
            currencyOfAccount = currencyOfAccount,
            rates = currencyOfAccount.values.toSet().associateWith { rateOf(it, currency) },
            dateOf = { it.toDate() }
        )

        val today = timeProvider.localDateNow()
        // A period without a start begins with what is known
        val from = range.from?.toDate() ?: spentPerDay.keys.minOrNull() ?: today
        spendingOf(
            from = from,
            to = maxOf(from, range.to?.toDate() ?: today),
            today = today,
            spentPerDay = spentPerDay,
            average = averageOfMonths(
                earlierMonths.map { month ->
                    val days = month.from().toDate()..month.to().toDate()
                    spentPerDay.filterKeys { it in days }.values.sum()
                }
            ),
            planned = planned,
            currency = currency
        )
    }

    private fun Instant.toDate() = with(timeConverter) { toLocalDate() }

    private fun rangeOf(period: TimePeriod): FromToTimeRange = period.toRange(
        startDateOfMonth = ivyContext.startDayOfMonth,
        timeConverter = timeConverter,
        timeProvider = timeProvider
    )

    /** From the earliest to the latest. Empty when the period is not a month. */
    private fun TimePeriod.monthsBefore(count: Int): List<TimePeriod> {
        val month = month ?: return emptyList()
        val shown = YearMonth.of(year ?: timeProvider.localDateNow().year, month.monthValue)
        return (count downTo 1).map { back ->
            val earlier = shown.minusMonths(back.toLong())
            TimePeriod(month = Month.fromMonthValue(earlier.monthValue), year = earlier.year)
        }
    }

    /** How much one unit of the [currency] is worth. Zero without a rate. */
    private suspend fun rateOf(currency: String, baseCurrency: String): Double = exchangeAct(
        ExchangeAct.Input(
            data = ExchangeData(baseCurrency = baseCurrency, fromCurrency = currency.toOption()),
            amount = BigDecimal.ONE
        )
    ).orNull()?.toDouble() ?: 0.0

    private fun setOverdueExpanded(expanded: Boolean) {
        overdue = overdue.copy(expanded = expanded)
    }

    private suspend fun onHiddenBalanceClick() {
        hideBalance = false

        // Showing Balance fow 5s
        delay(5000)

        hideBalance = shouldHideBalanceAct(Unit)
    }

    private fun storeHideBalance(hide: Boolean) {
        sharedPrefs.putBoolean(SharedPrefs.HIDE_CURRENT_BALANCE, hide)
        hideBalance = hide
    }

    private suspend fun createAccount(data: CreateAccountData) {
        accountCreator.createAccount(data) { reload() }
    }

    private suspend fun payOrGetPlanned(transaction: Transaction) {
        plannedPaymentsLogic.payOrGetLegacy(
            transaction = transaction,
            skipTransaction = false
        ) {
            reload()
        }
    }

    private suspend fun skipPlanned(transaction: Transaction) {
        plannedPaymentsLogic.payOrGetLegacy(
            transaction = transaction,
            skipTransaction = true
        ) {
            reload()
        }
    }

    private suspend fun skipAllPlanned(transactions: List<Transaction>) {
        plannedPaymentsLogic.payOrGetLegacy(
            transactions = transactions,
            skipTransaction = true
        ) {
            reload()
        }
    }

    private suspend fun dismissCustomerJourneyCard(card: CustomerJourneyCardModel) {
        customerJourneyLogic.dismissCard(card)
        reload()
    }

    /** Nothing happens when the period is not a month. */
    private suspend fun selectMonthAfter(months: Long) {
        // A second tap can come before the numbers of the first one
        val selected = ivyContext.selectedPeriod
        val month = selected.month ?: return
        val year = selected.year ?: dateNowLocal().year
        reload(month.incrementMonthPeriod(ivyContext, months, year = year))
    }

    private companion object {
        const val MonthsOfAverage = 3
    }
}
