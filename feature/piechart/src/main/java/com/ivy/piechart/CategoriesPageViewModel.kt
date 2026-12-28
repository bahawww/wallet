package com.ivy.piechart

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.referentialEqualityPolicy
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.lifecycle.viewModelScope
import com.ivy.base.legacy.Transaction
import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.DataObserver
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.model.AccountId
import com.ivy.data.model.TransactionId
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.ExchangeRatesRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.data.repository.mapper.TransactionMapper
import com.ivy.domain.money.InsightFilter
import com.ivy.domain.money.PeriodRules
import com.ivy.domain.usecase.insight.InsightFilterStore
import com.ivy.domain.usecase.transaction.MonthlySpendingUseCase
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.data.model.FromToTimeRange
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.datamodel.temp.toLegacy
import com.ivy.legacy.domain.action.category.SortedCategoriesAct
import com.ivy.legacy.ui.kit.toKit
import com.ivy.navigation.PieChartStatisticScreen
import com.ivy.piechart.action.PieChartAct
import com.ivy.ui.ComposeViewModel
import com.ivy.ui.kit.model.KitPeriod
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import javax.inject.Inject

@Stable
@HiltViewModel
class CategoriesPageViewModel @Inject constructor(
    private val settingsDao: SettingsDao,
    private val ivyContext: IvyWalletCtx,
    private val pieChartAct: PieChartAct,
    private val timeProvider: TimeProvider,
    private val timeConverter: TimeConverter,
    private val transactionRepository: TransactionRepository,
    private val transactionMapper: TransactionMapper,
    private val accountRepository: AccountRepository,
    private val sortedCategoriesAct: SortedCategoriesAct,
    private val insightFilter: InsightFilterStore,
    private val monthlySpendingUseCase: MonthlySpendingUseCase,
    private val exchangeRatesRepository: ExchangeRatesRepository,
    private val dataObserver: DataObserver,
) : ComposeViewModel<CategoriesPageState, CategoriesPageEvent>() {

    // Each visit has its own instance, which can be equal to the last one
    private var screen by mutableStateOf(
        PieChartStatisticScreen(type = TransactionType.EXPENSE),
        referentialEqualityPolicy()
    )
    private var period by mutableStateOf(ivyContext.selectedPeriod)
    private var startDay by mutableStateOf(ivyContext.startDayOfMonth)
    private var accountName by mutableStateOf<String?>(null)
    private var data by mutableStateOf<CategoriesData?>(null)
    private var isFailed by mutableStateOf(false)
    private var selectedKey by mutableStateOf<String?>(null)
    private var dentIcons by mutableStateOf<ImmutableList<String?>>(persistentListOf())
    private var coinsDropped by mutableStateOf(false)
    private var firstYear by mutableStateOf(timeProvider.localDateNow().year)
    private var monthlySpending by mutableStateOf<ImmutableMap<YearMonth, Double>>(persistentMapOf())

    private var loadJob: Job? = null

    /** What the selection was made in. */
    private var shownFor: Pair<TimePeriod, InsightFilter>? = null

    /**
     * Before the first frame of a visit. What was shown of the same [screen] stays until the new amounts
     * are there, but another screen must not start with it.
     */
    fun open(screen: PieChartStatisticScreen) {
        if (screen === this.screen) return
        loadJob?.cancel()
        this.screen = screen
        period = ivyContext.selectedPeriod
        startDay = ivyContext.startDayOfMonth
        accountName = null
        data = null
        isFailed = false
        selectedKey = null
        shownFor = null
    }

    @Composable
    override fun uiState(): CategoriesPageState {
        // Also while the page is shown: a change of the filter, of a transaction or of a rate
        LaunchedEffect(Unit) {
            insightFilter.filter.drop(1).collect { if (screen.isInsight()) load() }
        }
        LaunchedEffect(Unit) {
            dataObserver.writeEvents.collect { load() }
        }
        LaunchedEffect(Unit) {
            exchangeRatesRepository.findAll().distinctUntilChanged().drop(1).collect { load() }
        }
        return CategoriesPageState(
            type = screen.type,
            period = period,
            startDay = startDay,
            accountName = accountName,
            data = data,
            isFailed = isFailed,
            selectedKey = selectedKey,
            hasPeriod = screen.transactions.isEmpty(),
            dentIcons = dentIcons,
            coinsDropped = coinsDropped,
            firstYear = firstYear,
            monthlySpending = monthlySpending,
        )
    }

    override fun onEvent(event: CategoriesPageEvent) {
        when (event) {
            is CategoriesPageEvent.OnStart -> {
                open(event.screen)
                load()
            }

            is CategoriesPageEvent.OnSetPeriod -> {
                ivyContext.updateSelectedPeriodInMemory(event.timePeriod)
                load()
            }

            is CategoriesPageEvent.OnSelect -> selectedKey = event.key.takeIf { it != selectedKey }
            CategoriesPageEvent.OnRetry -> {
                isFailed = false
                load()
            }

            CategoriesPageEvent.OnCoinsDropped -> coinsDropped = true
            is CategoriesPageEvent.OnLoadSpending -> loadSpending(event.year)
        }
    }

    private fun load() {
        val screen = screen
        val newPeriod = ivyContext.selectedPeriod
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            try {
                // Both are shown while the amounts load, and when they can't be read
                dentIcons = withContext(Dispatchers.IO) { firstIcons() }
                accountName = withContext(Dispatchers.IO) { accountNameOf(screen) }
                show(newPeriod, withContext(Dispatchers.IO) { read(screen, newPeriod) })
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                Timber.e(e)
                fail(newPeriod)
            }
        }
    }

    // Together, so that the amounts of two months are never next to each other
    private fun show(newPeriod: TimePeriod, loaded: Loaded): Unit = Snapshot.withMutableSnapshot {
        val shown = newPeriod to loaded.data.filter
        period = newPeriod
        startDay = loaded.startDay
        data = loaded.data
        isFailed = false
        selectedKey = selectedKey?.takeIf { shownFor == shown && loaded.data.chart.find(it) != null }
        shownFor = shown
    }

    private fun fail(newPeriod: TimePeriod): Unit = Snapshot.withMutableSnapshot {
        period = newPeriod
        data = null
        isFailed = true
        selectedKey = null
    }

    private fun loadSpending(year: Int) {
        viewModelScope.launch {
            val spending = monthlySpendingUseCase(year)
            firstYear = spending.firstYear
            monthlySpending = (monthlySpending + spending.months).toImmutableMap()
        }
    }

    private class Loaded(
        val startDay: Int,
        val data: CategoriesData,
    )

    private suspend fun accountNameOf(screen: PieChartStatisticScreen): String? =
        screen.accountList.singleOrNull()
            ?.let { accountRepository.findById(AccountId(it))?.name?.value }

    private suspend fun firstIcons(): ImmutableList<String?> =
        sortedCategoriesAct(TransactionType.EXPENSE)
            .take(Dents)
            .map { it.icon?.id }
            .toImmutableList()

    private suspend fun read(screen: PieChartStatisticScreen, period: TimePeriod): Loaded = coroutineScope {
        val filter = if (screen.isInsight()) insightFilter.filter.value else InsightFilter()
        val startDay = ivyContext.startDayOfMonth
        val today = timeProvider.localDateNow()
        val input = PieChartAct.Input(
            baseCurrency = settingsDao.findFirst().currency,
            range = period.toRange(startDay, timeConverter, timeProvider).until(today),
            accountIdFilterList = screen.accountList.ifEmpty { filter.accounts.toList() },
            treatTransferAsIncExp = screen.accountList.isNotEmpty() && screen.treatTransfersAsIncomeExpense,
            existingTransactions = screen.transactions
        )
        val earlier = async { comparisonOf(input, period, startDay, today)?.let { pieChartAct(it) } }
        val now = amountsOf(input)
        val before = earlier.await()
        val order = sortedCategoriesAct(null).withIndex().associate { it.value.id.value to it.index }

        fun PieChartAct.Output.chart() =
            (if (screen.type == TransactionType.INCOME) income else expenses)
                .shownWith(filter.categories, order)
        fun PieChartAct.Output.incomeSection() =
            if (screen.isInsight()) income.shownWith(filter.categories, order) else CategoryTotals.Nothing

        val chart = now.chart()
        Loaded(
            startDay = startDay,
            data = CategoriesData(
                chart = chart.toChart(),
                lines = chart.lines(before?.chart()),
                income = now.incomeSection().lines(before?.incomeSection()),
                filter = filter,
                accountIds = input.accountIdFilterList.toImmutableList(),
                hasTransactions = now.expenses.categories.isNotEmpty() ||
                    now.income.categories.isNotEmpty() ||
                    transactionRepository.countHappenedTransactions().value > 0
            )
        )
    }

    /** What has not happened yet is not part of the amounts, also not when the period goes on. */
    private fun FromToTimeRange.until(today: LocalDate): FromToTimeRange =
        FromToTimeRange(from = from, to = minOf(to(), endOf(today)))

    private fun endOf(day: LocalDate): Instant = with(timeConverter) { day.atTime(LocalTime.MAX).toUTC() }

    /**
     * The amounts to compare with: only for a month that has started, and only when something was recorded
     * in that time.
     */
    private suspend fun comparisonOf(
        input: PieChartAct.Input,
        period: TimePeriod,
        startDay: Int,
        today: LocalDate,
    ): PieChartAct.Input? {
        val month = period.toKit(startDay) as? KitPeriod.Month
        val days = month
            ?.takeIf { input.existingTransactions.isEmpty() }
            ?.let { PeriodRules(startDay).comparison(it.name, today) }
        val range = days?.let {
            FromToTimeRange(
                from = with(timeConverter) { it.from.atStartOfDay().toUTC() },
                to = endOf(it.to)
            )
        }
        val recorded = range != null &&
            transactionRepository.findAllBetween(range.from(), range.to()).isNotEmpty()
        return range?.takeIf { recorded }?.let { input.copy(range = it) }
    }

    /** The transactions of a report can be edited or deleted from the lists of its chart. */
    private suspend fun amountsOf(input: PieChartAct.Input): PieChartAct.Output {
        if (input.existingTransactions.isEmpty()) return pieChartAct(input)

        val existing: List<Transaction> = input.existingTransactions.map { TransactionId(it.id) }
            .chunked(MaxIdsInQuery)
            .flatMap { transactionRepository.findByIds(it) }
            .map { it.toLegacy(transactionMapper) }
        return if (existing.isNotEmpty()) {
            pieChartAct(input.copy(existingTransactions = existing))
        } else {
            // Without transactions the chart would be of the whole period
            PieChartAct.Output(
                expenses = CategoryTotals.Nothing,
                income = CategoryTotals.Nothing,
                accountIds = input.accountIdFilterList.toImmutableList(),
            )
        }
    }

    /** The page of the tab, and not the one of an account or of a report. */
    private fun PieChartStatisticScreen.isInsight(): Boolean =
        accountList.isEmpty() && transactions.isEmpty()

    private companion object {
        /** SQLite of old Android versions takes at most 999 parameters. */
        const val MaxIdsInQuery = 500
        const val Dents = 5
    }
}
