package com.ivy.piechart

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.lifecycle.viewModelScope
import com.ivy.base.legacy.Transaction
import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.model.Category
import com.ivy.data.model.TransactionId
import com.ivy.data.repository.TransactionRepository
import com.ivy.data.repository.mapper.TransactionMapper
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.data.model.Month
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.datamodel.temp.toLegacy
import com.ivy.legacy.domain.action.viewmodel.home.ShouldHideIncomeAct
import com.ivy.legacy.utils.ioThread
import com.ivy.navigation.PieChartStatisticScreen
import com.ivy.piechart.action.PieChartAct
import com.ivy.ui.ComposeViewModel
import com.ivy.wallet.ui.theme.modal.ChoosePeriodModalData
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch

@Stable
@HiltViewModel
class PieChartStatisticViewModel @Inject constructor(
    private val settingsDao: SettingsDao,
    private val ivyContext: IvyWalletCtx,
    private val pieChartAct: PieChartAct,
    private val timeProvider: TimeProvider,
    private val timeConverter: TimeConverter,
    private val transactionRepository: TransactionRepository,
    private val transactionMapper: TransactionMapper,
    private val shouldHideIncomeAct: ShouldHideIncomeAct,
) : ComposeViewModel<PieChartStatisticState, PieChartStatisticEvent>() {

    private var treatTransfersAsIncomeExpense by mutableStateOf(false)
    private var transactionType by mutableStateOf(TransactionType.INCOME)
    private var period by mutableStateOf(TimePeriod())
    private var baseCurrency by mutableStateOf("")
    private var totalAmount by mutableDoubleStateOf(0.0)
    private var categoryAmounts by mutableStateOf<ImmutableList<CategoryAmount>>(persistentListOf())
    private var selectedCategory by mutableStateOf<SelectedCategory?>(null)
    private var accountIdFilterList by mutableStateOf<ImmutableList<UUID>>(persistentListOf())
    private var chartAccountIds by mutableStateOf<ImmutableList<UUID>>(persistentListOf())
    private var showCloseButtonOnly by mutableStateOf(false)
    private var filterExcluded by mutableStateOf(false)
    private var transactions by mutableStateOf<ImmutableList<Transaction>>(persistentListOf())
    private var choosePeriodModal by mutableStateOf<ChoosePeriodModalData?>(null)
    private var loading by mutableStateOf(true)
    private var comparison by mutableStateOf<ComparisonState?>(null)
    private var hideIncome = false

    private var loadJob: Job? = null
    private var openScreen: PieChartStatisticScreen? = null

    /** The first sweep of the ring, once for each time that the screen is opened. */
    var entrance = Animatable(0f)
        private set

    /** Drops what an earlier visit left, before the first frame of this one. */
    fun open(screen: PieChartStatisticScreen) {
        if (screen === openScreen) return
        openScreen = screen
        entrance = Animatable(0f)
        loadJob?.cancel()
        transactionType = screen.type
        period = ivyContext.selectedPeriod
        showCloseButtonOnly = screen.transactions.isNotEmpty()
        totalAmount = 0.0
        categoryAmounts = persistentListOf()
        selectedCategory = null
        choosePeriodModal = null
        comparison = null
        loading = true
    }

    @Composable
    override fun uiState(): PieChartStatisticState {
        return PieChartStatisticState(
            transactionType = getTransactionType(),
            period = getPeriod(),
            baseCurrency = getBaseCurrency(),
            totalAmount = getTotalAmount(),
            categoryAmounts = getCategoryAmounts(),
            selectedCategory = getSelectedCategory(),
            accountIdFilterList = getAccountIdFilterList(),
            showCloseButtonOnly = getShowCloseButtonOnly(),
            filterExcluded = getFilterExcluded(),
            transactions = getTransactions(),
            choosePeriodModal = getChoosePeriodModal(),
            comparison = comparison,
            loading = loading
        )
    }

    @Composable
    private fun getTransactionType(): TransactionType {
        return transactionType
    }

    @Composable
    private fun getPeriod(): TimePeriod {
        return period
    }

    @Composable
    private fun getBaseCurrency(): String {
        return baseCurrency
    }

    @Composable
    private fun getTotalAmount(): Double {
        return totalAmount
    }

    @Composable
    private fun getCategoryAmounts(): ImmutableList<CategoryAmount> {
        return categoryAmounts
    }

    @Composable
    private fun getSelectedCategory(): SelectedCategory? {
        return selectedCategory
    }

    @Composable
    private fun getAccountIdFilterList(): ImmutableList<UUID> {
        return chartAccountIds
    }

    @Composable
    private fun getShowCloseButtonOnly(): Boolean {
        return showCloseButtonOnly
    }

    @Composable
    private fun getFilterExcluded(): Boolean {
        return filterExcluded
    }

    @Composable
    private fun getTransactions(): ImmutableList<Transaction> {
        return transactions
    }

    @Composable
    private fun getChoosePeriodModal(): ChoosePeriodModalData? {
        return choosePeriodModal
    }

    override fun onEvent(event: PieChartStatisticEvent) {
        viewModelScope.launch(Dispatchers.Default) {
            when (event) {
                is PieChartStatisticEvent.OnSelectNextMonth -> nextMonth()
                is PieChartStatisticEvent.OnSelectPreviousMonth -> previousMonth()
                is PieChartStatisticEvent.OnSetPeriod -> onSetPeriod(event.timePeriod)
                is PieChartStatisticEvent.OnShowMonthModal -> configureMonthModal(event.timePeriod)
                is PieChartStatisticEvent.OnCategoryClicked -> onCategoryClicked(event.category)
                is PieChartStatisticEvent.OnStart -> start(event.screen)
            }
        }
    }

    private fun start(
        screen: PieChartStatisticScreen
    ) {
        viewModelScope.launch(Dispatchers.Default) {
            startInternally(
                period = ivyContext.selectedPeriod,
                type = screen.type,
                accountIdFilterList = screen.accountList,
                filterExclude = screen.filterExcluded,
                transactions = screen.transactions,
                transfersAsIncomeExpenseValue = screen.treatTransfersAsIncomeExpense
            )
        }
    }

    private suspend fun startInternally(
        period: TimePeriod,
        type: TransactionType,
        accountIdFilterList: ImmutableList<UUID>,
        filterExclude: Boolean,
        transactions: ImmutableList<Transaction>,
        transfersAsIncomeExpenseValue: Boolean
    ) {
        initialise(period, type, accountIdFilterList, filterExclude, transactions)
        treatTransfersAsIncomeExpense = transfersAsIncomeExpenseValue
        load(periodValue = period)
    }

    private suspend fun initialise(
        periodValue: TimePeriod,
        type: TransactionType,
        accountIdFilterListValue: ImmutableList<UUID>,
        filterExcludedValue: Boolean,
        transactionsValue: ImmutableList<Transaction>
    ) {
        val settings = ioThread { settingsDao.findFirst() }
        val baseCurrencyValue = settings.currency
        hideIncome = shouldHideIncomeAct(Unit)

        period = periodValue
        transactionType = type
        accountIdFilterList = accountIdFilterListValue
        filterExcluded = filterExcludedValue
        transactions = transactionsValue
        showCloseButtonOnly = transactionsValue.isNotEmpty()
        baseCurrency = baseCurrencyValue
    }

    private suspend fun load(
        periodValue: TimePeriod
    ) {
        loadJob?.cancel()
        loadJob = currentCoroutineContext()[Job]

        val type = transactionType
        val accountIdFilterList = accountIdFilterList
        val transactions = transactions
        val baseCurrency = baseCurrency
        val range = periodValue.toRange(ivyContext.startDayOfMonth, timeConverter, timeProvider)

        val treatTransferAsIncExp =
            accountIdFilterList.isNotEmpty() && treatTransfersAsIncomeExpense

        // Picked transactions have no month before, and hidden income must not be told
        val comparisonRange = if (
            transactions.isEmpty() && !(hideIncome && type == TransactionType.INCOME)
        ) {
            comparisonRange(
                period = periodValue,
                startDayOfMonth = ivyContext.startDayOfMonth,
                today = timeProvider.localDateNow(),
                timeConverter = timeConverter,
                timeProvider = timeProvider
            )
        } else {
            null
        }
        // Together, so that the comparison of another month is never under this one
        Snapshot.withMutableSnapshot {
            period = periodValue
            comparison = comparisonRange?.let { new ->
                comparison?.takeIf { it.range == new }
                    ?: ComparisonState(
                        range = new,
                        monthName = Month.fromMonthValue(new.monthValue).name,
                        result = null
                    )
            }
        }

        val input = PieChartAct.Input(
            baseCurrency = baseCurrency,
            range = range,
            type = type,
            accountIdFilterList = accountIdFilterList,
            treatTransferAsIncExp = treatTransferAsIncExp,
            existingTransactions = transactions
        )
        val pieChartActOutput = ioThread { chartOf(input) }

        val totalAmountValue = pieChartActOutput.totalAmount
        val categoryAmountsValue = pieChartActOutput.categoryAmounts

        chartAccountIds = pieChartActOutput.accountIds
        totalAmount = totalAmountValue
        categoryAmounts = categoryAmountsValue
        selectedCategory = selectedCategory?.takeIf { selected ->
            categoryAmountsValue.any { it.category == selected.category }
        }
        loading = false

        if (comparisonRange != null) {
            val previous = ioThread { pieChartAct(input.copy(range = comparisonRange.range)) }
            comparison = comparison?.copy(result = compare(pieChartActOutput, previous))
        }
    }

    /** The transactions of a report can be edited or deleted from the lists of its chart. */
    private suspend fun chartOf(input: PieChartAct.Input): PieChartAct.Output {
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
                totalAmount = 0.0,
                categoryAmounts = persistentListOf(),
                accountIds = input.accountIdFilterList.toImmutableList(),
            )
        }
    }

    private suspend fun onSetPeriod(periodValue: TimePeriod) {
        ivyContext.updateSelectedPeriodInMemory(periodValue)
        load(
            periodValue = periodValue
        )
    }

    private suspend fun nextMonth() {
        val month = period.month
        val year = period.year ?: com.ivy.legacy.utils.dateNowLocal().year
        if (month != null) {
            load(
                periodValue = month.incrementMonthPeriod(ivyContext, 1L, year)
            )
        }
    }

    private suspend fun previousMonth() {
        val month = period.month
        val year = period.year ?: com.ivy.legacy.utils.dateNowLocal().year
        if (month != null) {
            load(
                periodValue = month.incrementMonthPeriod(ivyContext, -1L, year)
            )
        }
    }

    private suspend fun configureMonthModal(timePeriod: TimePeriod?) {
        val choosePeriodModalData = if (timePeriod != null) {
            ChoosePeriodModalData(period = timePeriod)
        } else {
            null
        }

        choosePeriodModal = choosePeriodModalData
    }

    private fun onCategoryClicked(clickedCategory: Category?) {
        val clicked = SelectedCategory(category = clickedCategory)
        selectedCategory = clicked.takeIf { it != selectedCategory }
    }

    private companion object {
        /** SQLite of old Android versions takes at most 999 parameters. */
        const val MaxIdsInQuery = 500
    }
}
