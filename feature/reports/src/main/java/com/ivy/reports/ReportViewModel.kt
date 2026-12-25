package com.ivy.reports

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.viewModelScope
import com.ivy.base.Toaster
import com.ivy.base.legacy.LegacyTransaction
import com.ivy.base.legacy.TransactionHistoryItem
import com.ivy.base.legacy.stringRes
import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.Expense
import com.ivy.data.model.Income
import com.ivy.data.model.Tag
import com.ivy.data.model.TagId
import com.ivy.data.model.Transaction
import com.ivy.data.model.Transfer
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.TagRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.data.repository.mapper.TransactionMapper
import com.ivy.data.temp.migration.getTransactionType
import com.ivy.data.temp.migration.getValue
import com.ivy.design.l0_system.Gray
import com.ivy.domain.RootScreen
import com.ivy.domain.features.Features
import com.ivy.domain.usecase.csv.ExportCsvUseCase
import com.ivy.frp.filterSuspend
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.datamodel.temp.toLegacy
import com.ivy.legacy.utils.getISOFormattedDateTime
import com.ivy.legacy.utils.scopedIOThread
import com.ivy.legacy.utils.timeNowUTC
import com.ivy.legacy.utils.toLowerCaseLocal
import com.ivy.legacy.utils.uiThread
import com.ivy.ui.ComposeViewModel
import com.ivy.ui.R
import com.ivy.wallet.domain.action.account.AccountsAct
import com.ivy.wallet.domain.action.exchange.ExchangeAct
import com.ivy.wallet.domain.action.settings.BaseCurrencyAct
import com.ivy.wallet.domain.action.transaction.CalcTrnsIncomeExpenseAct
import com.ivy.wallet.domain.action.transaction.TrnsWithDateDivsAct
import com.ivy.wallet.domain.deprecated.logic.PlannedPaymentsLogic
import com.ivy.wallet.domain.pure.data.IncomeExpenseTransferPair
import com.ivy.wallet.domain.pure.exchange.ExchangeData
import com.ivy.wallet.domain.pure.transaction.trnCurrency
import com.ivy.wallet.domain.pure.util.orZero
import dagger.hilt.android.lifecycle.HiltViewModel
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber

/** A quick choice of several chips is one count. */
private const val CountDebounceMillis = 120L

@Stable
@HiltViewModel
class ReportViewModel @Inject constructor(
    private val plannedPaymentsLogic: PlannedPaymentsLogic,
    private val transactionRepository: TransactionRepository,
    private val ivyContext: IvyWalletCtx,
    private val exchangeAct: ExchangeAct,
    private val accountsAct: AccountsAct,
    private val categoryRepository: CategoryRepository,
    private val trnsWithDateDivsAct: TrnsWithDateDivsAct,
    private val calcTrnsIncomeExpenseAct: CalcTrnsIncomeExpenseAct,
    private val baseCurrencyAct: BaseCurrencyAct,
    private val transactionMapper: TransactionMapper,
    private val tagRepository: TagRepository,
    private val exportCsvUseCase: ExportCsvUseCase,
    private val timeProvider: TimeProvider,
    private val timeConverter: TimeConverter,
    private val features: Features,
    private val toaster: Toaster
) : ComposeViewModel<ReportScreenState, ReportScreenEvent>() {
    private val unSpecifiedCategory =
        Category(
            name = NotBlankTrimmedString.unsafe(stringRes(R.string.unspecified)),
            color = ColorInt(Gray.toArgb()),
            icon = null,
            id = CategoryId(UUID.randomUUID()),
            orderNum = 0.0,
        )
    private var baseCurrency by mutableStateOf("")
    private var categories by mutableStateOf<ImmutableList<Category>>(persistentListOf())
    private var filter by mutableStateOf<ReportFilter?>(null)
    private var total by mutableStateOf(ReportTotal.Nothing)
    private var income by mutableDoubleStateOf(0.0)
    private var expenses by mutableDoubleStateOf(0.0)
    private var upcomingIncome by mutableDoubleStateOf(0.0)
    private var upcomingExpenses by mutableDoubleStateOf(0.0)
    private var overdueIncome by mutableDoubleStateOf(0.0)
    private var overdueExpenses by mutableDoubleStateOf(0.0)
    private var history by mutableStateOf<ImmutableList<TransactionHistoryItem>>(persistentListOf())
    private var upcomingTransactions by
    mutableStateOf<ImmutableList<LegacyTransaction>>(persistentListOf())
    private var overdueTransactions by
    mutableStateOf<ImmutableList<LegacyTransaction>>(persistentListOf())
    private var accounts by mutableStateOf<ImmutableList<Account>>(persistentListOf())
    private var upcomingExpanded by mutableStateOf(false)
    private var overdueExpanded by mutableStateOf(false)
    private var hasTransactions by mutableStateOf(true)
    private var loading by mutableStateOf(true)
    private var transactions by mutableStateOf<ImmutableList<LegacyTransaction>>(persistentListOf())
    private var filterSheetVisible by mutableStateOf(false)
    private var draft by mutableStateOf<ReportFilter?>(null)
    private var matches by mutableIntStateOf(0)
    private var tags by mutableStateOf<ImmutableList<Tag>>(persistentListOf())
    private var foundTags by mutableStateOf<ImmutableList<Tag>>(persistentListOf())

    /** One report at a time, so an older one never overwrites a newer one. */
    private val filterMutex = Mutex()

    /** For every count while the filter sheet is open, because nothing else can change them then. */
    private var countedTransactions: Deferred<List<Transaction>>? = null
    private var countJob: Job? = null

    private var tagSearchJob: Job? = null
    private val tagSearchDebounceTimeInMills: Long = 500

    @Composable
    fun getShouldShowAccountSpecificColorInTransactions(): Boolean {
        return features.showAccountColorsInTransactions.asEnabledState()
    }

    @Composable
    override fun uiState(): ReportScreenState {
        LaunchedEffect(Unit) {
            start()
        }

        return ReportScreenState(
            categories = categories,
            accounts = accounts,
            baseCurrency = baseCurrency,
            draft = draft,
            expenses = expenses,
            filter = filter,
            filterSheetVisible = filterSheetVisible,
            foundTags = foundTags,
            hasTransactions = hasTransactions,
            history = history,
            income = income,
            loading = loading,
            matches = matches,
            overdueExpanded = overdueExpanded,
            overdueExpenses = overdueExpenses,
            overdueIncome = overdueIncome,
            overdueTransactions = overdueTransactions,
            tags = tags,
            total = total,
            transactions = transactions,
            upcomingExpanded = upcomingExpanded,
            upcomingExpenses = upcomingExpenses,
            upcomingIncome = upcomingIncome,
            upcomingTransactions = upcomingTransactions,
            showAccountColorsInTransactions = getShouldShowAccountSpecificColorInTransactions()
        )
    }

    override fun onEvent(event: ReportScreenEvent) {
        when (event) {
            is ReportScreenEvent.OnFilter -> inBackground { setFilter(event.filter) }
            is ReportScreenEvent.OnRemovePart -> inBackground {
                // The chip can be tapped again until the new report is there
                changeFilter { if (event.part in it.parts()) it.toggled(event.part) else it }
            }
            is ReportScreenEvent.OnPeriod -> inBackground { changeFilter { it.copy(period = event.period) } }
            is ReportScreenEvent.OnRemoveAllParts -> inBackground { changeFilter { it.withoutParts() } }
            is ReportScreenEvent.OnExport -> inBackground { export(event.context) }
            is ReportScreenEvent.OnPayOrGet -> inBackground { payOrGet(event.transaction) }
            is ReportScreenEvent.SkipTransaction -> inBackground { skipTransaction(event.transaction) }
            is ReportScreenEvent.SkipTransactions -> inBackground { skipTransactions(event.transactions) }
            is ReportScreenEvent.OnPayOrGetLegacy -> inBackground { payOrGetLegacy(event.transaction) }
            is ReportScreenEvent.SkipTransactionLegacy -> inBackground { skipTransactionLegacy(event.transaction) }
            is ReportScreenEvent.SkipTransactionsLegacy -> inBackground { skipTransactionsLegacy(event.transactions) }
            is ReportScreenEvent.OnOverdueExpanded -> overdueExpanded = event.overdueExpanded
            is ReportScreenEvent.OnUpcomingExpanded -> upcomingExpanded = event.upcomingExpanded
            is ReportScreenEvent.OnTagSearch -> onTagSearch(event.data)
            // Not in the background, so that the taps in the sheet keep their order
            is ReportScreenEvent.OnFilterSheetVisible -> showFilterSheet(event.visible)
            is ReportScreenEvent.OnDraft -> changeDraft(event.draft)
            is ReportScreenEvent.OnApplyDraft -> applyDraft()
        }
    }

    private fun inBackground(action: suspend () -> Unit) {
        viewModelScope.launch(Dispatchers.Default) { action() }
    }

    private fun showFilterSheet(visible: Boolean) {
        val shown = filter
        filterSheetVisible = visible && shown != null
        if (filterSheetVisible) {
            draft = shown?.toDraft(accounts, categories)
            matches = transactions.size + upcomingTransactions.size + overdueTransactions.size
            countedTransactions = viewModelScope.async(Dispatchers.Default) { transactionRepository.findAll() }
        } else {
            countJob?.cancel()
            countedTransactions = null
        }
    }

    private fun changeDraft(changed: ReportFilter) {
        draft = changed
        val all = countedTransactions ?: return
        countJob?.cancel()
        // The old number stays until the new one is there
        countJob = viewModelScope.launch(Dispatchers.Default) {
            delay(CountDebounceMillis)
            val count = filterTransactions(
                transactions = all.await(),
                baseCurrency = baseCurrency,
                accounts = accounts,
                categories = categories,
                filter = changed.toFilter(accounts, categories)
            ).size
            ensureActive()
            matches = count
        }
    }

    private fun applyDraft() {
        val chosen = draft ?: return
        showFilterSheet(false)
        inBackground { setFilter(chosen.toFilter(accounts, categories)) }
    }

    private fun onTagSearch(query: String) {
        tagSearchJob?.cancel()
        tagSearchJob = viewModelScope.launch(Dispatchers.IO) {
            delay(tagSearchDebounceTimeInMills) // Debounce effect
            NotBlankTrimmedString.from(query.toLowerCaseLocal())
                .fold(
                    ifRight = {
                        foundTags = tagRepository.findByText(text = it.value).toImmutableList()
                    },
                    ifLeft = {
                        foundTags = tagRepository.findAll().toImmutableList()
                    }
                )
        }
    }

    private fun start() {
        viewModelScope.launch(Dispatchers.IO) {
            baseCurrency = baseCurrencyAct(Unit)
            tags = tagRepository.findAll().toImmutableList()
            foundTags = tags
            val newAccounts = accountsAct(Unit)
            val newCategories = (categoryRepository.findAll() + unSpecifiedCategory).toImmutableList()
            filterMutex.withLock {
                // Something could have changed while the report was in the back stack
                val refreshed = filter?.refreshed(
                    baseCurrency = baseCurrency,
                    oldAccounts = accounts,
                    newAccounts = newAccounts,
                    oldCategories = categories,
                    newCategories = newCategories
                )
                // Open with a report of the current month instead of an empty screen
                val newFilter = refreshed ?: ReportFilter.everything(
                    baseCurrency = baseCurrency,
                    period = TimePeriod.currentMonth(ivyContext.startDayOfMonth),
                    accounts = newAccounts,
                    categories = newCategories
                )
                // Without an account there is nothing to report
                applyFilter(newFilter.takeIf { it.validate() }, newCategories)
            }
            loading = false
        }
    }

    private suspend fun setFilter(reportFilter: ReportFilter?) = filterMutex.withLock {
        applyFilter(reportFilter)
    }

    private suspend fun changeFilter(change: (draft: ReportFilter) -> ReportFilter) = filterMutex.withLock {
        val current = filter ?: return@withLock
        applyFilter(change(current.toDraft(accounts, categories)).toFilter(accounts, categories))
    }

    private suspend fun applyFilter(
        reportFilter: ReportFilter?,
        categories: ImmutableList<Category> = this.categories
    ) {
        scopedIOThread { scope ->
            if (reportFilter == null) {
                setReportValues(
                    total = ReportTotal.Nothing,
                    income = 0.00,
                    expense = 0.00,
                    upcomingIncomeExpenseTransferPair = IncomeExpenseTransferPair.zero(),
                    overDueIncomeExpenseTransferPair = IncomeExpenseTransferPair.zero(),
                    history = persistentListOf(),
                    upcomingTransactions = persistentListOf(),
                    overdueTransactions = persistentListOf(),
                    accounts = accountsAct(Unit),
                    categories = categories,
                    reportFilter = null,
                    hasTransactions = false,
                    transactions = persistentListOf()
                )
                return@scopedIOThread
            }

            if (!reportFilter.validate()) return@scopedIOThread
            val tempAccounts = reportFilter.accounts
            val allAccounts = accountsAct(Unit)
            val baseCurrency = baseCurrencyAct(Unit)
            // A refresh of the report on screen is silent
            if (reportFilter != filter) loading = true

            val allTransactions = transactionRepository.findAll()
            val transactionsList = filterTransactions(
                transactions = allTransactions,
                baseCurrency = baseCurrency,
                accounts = allAccounts,
                categories = categories,
                filter = reportFilter
            )

            // Planned payments that are not paid yet have their own sections
            val tempHistory = transactionsList
                .filter { it.settled }
                .sortedByDescending { it.time }

            val historyWithDateDividers = scope.async {
                trnsWithDateDivsAct(
                    TrnsWithDateDivsAct.Input(
                        baseCurrency = baseCurrency,
                        transactions = tempHistory
                    )
                )
            }

            val historyIncomeExpense = calcTrnsIncomeExpenseAct(
                CalcTrnsIncomeExpenseAct.Input(
                    transactions = tempHistory,
                    accounts = tempAccounts,
                    baseCurrency = baseCurrency
                )
            )

            val tempIncome = historyIncomeExpense.income +
                    if (reportFilter.countsTransfers) historyIncomeExpense.transferIncome else BigDecimal.ZERO

            val tempExpenses = historyIncomeExpense.expense +
                    if (reportFilter.countsTransfers) historyIncomeExpense.transferExpense else BigDecimal.ZERO

            // Each transfer once, although it can leave one account of the filter for another
            val transferred = if (tempIncome.signum() == 0 && tempExpenses.signum() == 0) {
                tempHistory.filterIsInstance<Transfer>().sumOf {
                    amountInBaseCurrency(it, allAccounts, baseCurrency)
                }
            } else {
                BigDecimal.ZERO
            }

            val now = Instant.now()

            // Upcoming
            val upcomingTransactionsList = transactionsList
                .filter {
                    !it.settled && it.time.isAfter(now)
                }
                .sortedBy { it.time }
                .toImmutableList()

            val upcomingIncomeExpense = calcTrnsIncomeExpenseAct(
                CalcTrnsIncomeExpenseAct.Input(
                    transactions = upcomingTransactionsList,
                    accounts = tempAccounts,
                    baseCurrency = baseCurrency
                )
            )
            // Overdue
            val overdue = transactionsList.filter {
                !it.settled && it.time.isBefore(now)
            }.sortedByDescending {
                it.time
            }.toImmutableList()
            val overdueIncomeExpense = calcTrnsIncomeExpenseAct(
                CalcTrnsIncomeExpenseAct.Input(
                    transactions = overdue,
                    accounts = tempAccounts,
                    baseCurrency = baseCurrency
                )
            )

            setReportValues(
                total = reportTotal(tempIncome, tempExpenses, transferred),
                income = tempIncome.toDouble(),
                expense = tempExpenses.toDouble(),
                upcomingIncomeExpenseTransferPair = upcomingIncomeExpense,
                overDueIncomeExpenseTransferPair = overdueIncomeExpense,
                history = historyWithDateDividers.await().toImmutableList(),
                upcomingTransactions = upcomingTransactionsList.map {
                    it.toLegacy(transactionMapper)
                }.toImmutableList(),
                overdueTransactions = overdue.map {
                    it.toLegacy(transactionMapper)
                }.toImmutableList(),
                accounts = allAccounts,
                categories = categories,
                reportFilter = reportFilter,
                hasTransactions = allTransactions.isNotEmpty(),
                transactions = tempHistory.map {
                    it.toLegacy(transactionMapper)
                }.toImmutableList()
            )

            loading = false
        }
    }

    /** All at once, so that the screen never shows the total of one filter with the list of another. */
    private fun setReportValues(
        total: ReportTotal,
        income: Double,
        expense: Double,
        upcomingIncomeExpenseTransferPair: IncomeExpenseTransferPair,
        overDueIncomeExpenseTransferPair: IncomeExpenseTransferPair,
        history: ImmutableList<TransactionHistoryItem>,
        upcomingTransactions: ImmutableList<LegacyTransaction>,
        overdueTransactions: ImmutableList<LegacyTransaction>,
        accounts: ImmutableList<Account>,
        categories: ImmutableList<Category>,
        reportFilter: ReportFilter?,
        hasTransactions: Boolean,
        transactions: ImmutableList<LegacyTransaction>
    ) = Snapshot.withMutableSnapshot {
        this.total = total
        this.income = income
        this.expenses = expense
        this.upcomingExpenses = upcomingIncomeExpenseTransferPair.expense.toDouble()
        this.upcomingIncome = upcomingIncomeExpenseTransferPair.income.toDouble()
        this.overdueIncome = overDueIncomeExpenseTransferPair.income.toDouble()
        this.overdueExpenses = overDueIncomeExpenseTransferPair.expense.toDouble()
        this.history = history
        this.upcomingTransactions = upcomingTransactions
        this.overdueTransactions = overdueTransactions
        this.accounts = accounts
        this.categories = categories
        this.filter = reportFilter
        this.hasTransactions = hasTransactions
        this.transactions = transactions
    }

    private suspend fun filterTransactions(
        transactions: List<Transaction>,
        baseCurrency: String,
        accounts: List<Account>,
        categories: List<Category>,
        filter: ReportFilter,
    ): ImmutableList<Transaction> {
        val filterAccountIds = filter.accounts.map { it.id }.toSet()
        val filterCategoryIds = filter.categories
            .map { if (it.id.value == unSpecifiedCategory.id.value) null else it.id }
            .toSet()
        val filterRange =
            filter.period?.toRange(ivyContext.startDayOfMonth, timeConverter, timeProvider)

        val knownCategoryIds = categories.map { it.id }.toSet()
        val isEveryCategory = categories.size == filterCategoryIds.size
        val includedIds = filter.includedTags.takeIf { it.isNotEmpty() }?.let { taggedIds(it) }
        val excludedIds = filter.excludedTags.takeIf { it.isNotEmpty() }?.let { taggedIds(it) }.orEmpty()

        return transactions
            .filter { includedIds == null || it.id.value in includedIds }
            .filter { it.id.value !in excludedIds }
            .filter {
                with(transactionMapper) {
                    filter.trnTypes.contains(it.getTransactionType())
                }
            }
            .filter {
                // Filter by Time Period

                filterRange ?: return@filter false

                filterRange.includes(it.time)
            }
            .filter { trn ->
                // Filter by Accounts
                when (trn) {
                    is Transfer -> {
                        filterAccountIds.contains(trn.fromAccount.value) || // Transfers Out
                                (filterAccountIds.contains(trn.toAccount.value)) // Transfers In
                    }

                    is Expense -> {
                        filterAccountIds.contains(trn.account.value)
                    }

                    is Income -> {
                        filterAccountIds.contains(trn.account.value)
                    }
                }
            }
            .filter { trn ->
                // Filter by Categories

                // A deleted category stays on its transactions, they count as unspecified
                val category = trn.category?.takeIf { it in knownCategoryIds }
                // A transfer mostly has no category, so it does not belong to a report of some of them
                if (trn is Transfer && category == null) isEveryCategory else category in filterCategoryIds
            }
            .filterSuspend {
                // Filter by Amount
                // !NOTE: Amount must be converted to baseCurrency amount

                if (filter.minAmount == null && filter.maxAmount == null) return@filterSuspend true
                val trnAmountBaseCurrency = amountInBaseCurrency(it, accounts, baseCurrency).toDouble()

                (filter.minAmount == null || trnAmountBaseCurrency >= filter.minAmount) &&
                        (filter.maxAmount == null || trnAmountBaseCurrency <= filter.maxAmount)
            }
            .filter {
                // Filter by Included Keywords

                val includeKeywords = filter.includeKeywords
                if (includeKeywords.isEmpty()) return@filter true

                it.title?.let { title ->
                    includeKeywords.forEach { keyword ->
                        if (title.value.containsLowercase(keyword)) {
                            return@filter true
                        }
                    }
                }

                it.description?.let { description ->
                    includeKeywords.forEach { keyword ->
                        if (description.value.containsLowercase(keyword)) {
                            return@filter true
                        }
                    }
                }

                false
            }
            .filter {
                // Filter by Excluded Keywords

                val excludedKeywords = filter.excludeKeywords
                if (excludedKeywords.isEmpty()) return@filter true

                it.title?.let { title ->
                    excludedKeywords.forEach { keyword ->
                        if (title.value.containsLowercase(keyword)) {
                            return@filter false
                        }
                    }
                }
                it.description?.let { description ->
                    excludedKeywords.forEach { keyword ->
                        if (description.value.containsLowercase(keyword)) {
                            return@filter false
                        }
                    }
                }
                true
            }.toImmutableList()
    }

    private suspend fun amountInBaseCurrency(
        transaction: Transaction,
        accounts: List<Account>,
        baseCurrency: String
    ): BigDecimal = exchangeAct(
        ExchangeAct.Input(
            data = ExchangeData(
                baseCurrency = baseCurrency,
                fromCurrency = trnCurrency(transaction, accounts, baseCurrency),
            ),
            amount = transaction.getValue()
        )
    ).orZero()

    private suspend fun taggedIds(tags: List<TagId>): Set<UUID> =
        tagRepository.findByAllAssociatedIdForTagId(tags).values
            .flatMap { associations -> associations.map { it.associatedId.value } }
            .toSet()

    private fun String.containsLowercase(anotherString: String): Boolean {
        return this.toLowerCaseLocal().contains(anotherString.toLowerCaseLocal())
    }

    private suspend fun export(context: Context) {
        val filter = filter ?: return
        if (loading || !filter.validate()) return

        ivyContext.createNewFile(
            "WalletReport-${
                timeNowUTC().getISOFormattedDateTime()
            }.csv"
        ) { fileUri ->
            viewModelScope.launch {
                loading = true

                val written = try {
                    exportCsvUseCase.exportToFile(
                        outputFile = fileUri,
                        exportScope = {
                            filterTransactions(
                                transactions = findAll(),
                                baseCurrency = baseCurrency,
                                accounts = accounts,
                                categories = categories,
                                filter = filter
                            )
                        }
                    ).isRight()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.e(e, "Report export failed")
                    false
                } finally {
                    loading = false
                }

                if (written) {
                    (context as RootScreen).shareCSVFile(fileUri = fileUri)
                } else {
                    toaster.show(R.string.export_failed)
                }
            }
        }
    }

    private suspend fun payOrGet(transaction: Transaction) {
        uiThread {
            plannedPaymentsLogic.payOrGet(
                transaction = transaction
            ) {
                start()
                setFilter(filter)
            }
        }
    }

    @Deprecated("Uses legacy Transaction")
    private suspend fun payOrGetLegacy(transaction: com.ivy.base.legacy.Transaction) {
        uiThread {
            plannedPaymentsLogic.payOrGetLegacy(transaction = transaction) {
                start()
                setFilter(filter)
            }
        }
    }

    private suspend fun skipTransaction(transaction: Transaction) {
        uiThread {
            plannedPaymentsLogic.payOrGet(
                transaction = transaction,
                skipTransaction = true
            ) {
                start()
                setFilter(filter)
            }
        }
    }

    @Deprecated("Uses legacy Transaction")
    private suspend fun skipTransactionLegacy(transaction: com.ivy.base.legacy.Transaction) {
        uiThread {
            plannedPaymentsLogic.payOrGetLegacy(
                transaction = transaction,
                skipTransaction = true
            ) {
                start()
                setFilter(filter)
            }
        }
    }

    private suspend fun skipTransactions(transactions: List<Transaction>) {
        uiThread {
            plannedPaymentsLogic.payOrGet(
                transactions = transactions,
                skipTransaction = true
            ) {
                start()
                setFilter(filter)
            }
        }
    }

    @Deprecated("Uses legacy Transaction")
    private suspend fun skipTransactionsLegacy(transactions: List<com.ivy.base.legacy.Transaction>) {
        uiThread {
            plannedPaymentsLogic.payOrGetLegacy(
                transactions = transactions,
                skipTransaction = true
            ) {
                start()
                setFilter(filter)
            }
        }
    }
}
