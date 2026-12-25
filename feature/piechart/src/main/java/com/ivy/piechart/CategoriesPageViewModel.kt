package com.ivy.piechart

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.referentialEqualityPolicy
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.lifecycle.viewModelScope
import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.model.TransactionId
import com.ivy.data.repository.TransactionRepository
import com.ivy.data.repository.mapper.TransactionMapper
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.datamodel.temp.toLegacy
import com.ivy.legacy.domain.action.viewmodel.home.ShouldHideIncomeAct
import com.ivy.navigation.PieChartStatisticScreen
import com.ivy.piechart.action.PieChartAct
import com.ivy.ui.ComposeViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    private val shouldHideIncomeAct: ShouldHideIncomeAct,
) : ComposeViewModel<CategoriesPageState, CategoriesPageEvent>() {

    // Each visit has its own instance, which can be equal to the last one
    private var screen by mutableStateOf(
        PieChartStatisticScreen(type = TransactionType.EXPENSE),
        referentialEqualityPolicy()
    )
    private var period by mutableStateOf(ivyContext.selectedPeriod)
    private var baseCurrency by mutableStateOf("")
    private var chart by mutableStateOf<CategoryChart?>(null)
    private var income by mutableStateOf<ImmutableList<CategoryAmount>>(persistentListOf())
    private var selectedKey by mutableStateOf<String?>(null)
    private var chartAccountIds by mutableStateOf<ImmutableList<UUID>>(persistentListOf())
    private var hideIncome by mutableStateOf(false)
    private var hasTransactions by mutableStateOf(true)

    private var loadJob: Job? = null

    /**
     * Before the first frame of a visit. What was shown of the same [screen] stays until the new amounts
     * are there, but another screen must not start with it.
     */
    fun open(screen: PieChartStatisticScreen) {
        if (screen === this.screen) return
        loadJob?.cancel()
        this.screen = screen
        period = ivyContext.selectedPeriod
        chart = null
        income = persistentListOf()
        selectedKey = null
    }

    @Composable
    override fun uiState(): CategoriesPageState = CategoriesPageState(
        transactionType = screen.type,
        period = period,
        baseCurrency = baseCurrency,
        chart = chart,
        income = income,
        selectedKey = selectedKey,
        accountIdFilterList = chartAccountIds,
        hasPeriod = screen.transactions.isEmpty(),
        hideIncome = hideIncome,
        hasTransactions = hasTransactions,
    )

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
        }
    }

    private fun load() {
        val screen = screen
        val newPeriod = ivyContext.selectedPeriod
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) { read(screen, newPeriod) }
            // Together, so that the amounts of two months are never next to each other
            Snapshot.withMutableSnapshot {
                period = newPeriod
                baseCurrency = loaded.baseCurrency
                hideIncome = loaded.hideIncome
                chart = loaded.chart
                income = loaded.income
                chartAccountIds = loaded.accountIds
                hasTransactions = loaded.hasTransactions
                selectedKey = selectedKey?.takeIf { loaded.chart.find(it) != null }
            }
        }
    }

    private class Loaded(
        val baseCurrency: String,
        val hideIncome: Boolean,
        val chart: CategoryChart,
        val income: ImmutableList<CategoryAmount>,
        val accountIds: ImmutableList<UUID>,
        val hasTransactions: Boolean,
    )

    private suspend fun read(screen: PieChartStatisticScreen, period: TimePeriod): Loaded {
        val currency = settingsDao.findFirst().currency
        val output = amountsOf(
            PieChartAct.Input(
                baseCurrency = currency,
                range = period.toRange(ivyContext.startDayOfMonth, timeConverter, timeProvider),
                accountIdFilterList = screen.accountList,
                treatTransferAsIncExp = screen.accountList.isNotEmpty() && screen.treatTransfersAsIncomeExpense,
                existingTransactions = screen.transactions
            )
        )
        val totals = if (screen.type == TransactionType.INCOME) output.income else output.expenses
        return Loaded(
            baseCurrency = currency,
            hideIncome = shouldHideIncomeAct(Unit),
            chart = totals.toChart(),
            income = output.income.categories,
            accountIds = output.accountIds,
            hasTransactions = output.expenses.categories.isNotEmpty() ||
                output.income.categories.isNotEmpty() ||
                transactionRepository.countHappenedTransactions().value > 0
        )
    }

    /** The transactions of a report can be edited or deleted from the lists of its chart. */
    private suspend fun amountsOf(input: PieChartAct.Input): PieChartAct.Output {
        if (input.existingTransactions.isEmpty()) return pieChartAct(input)

        val existing = input.existingTransactions.map { TransactionId(it.id) }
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

    private companion object {
        /** SQLite of old Android versions takes at most 999 parameters. */
        const val MaxIdsInQuery = 500
    }
}
