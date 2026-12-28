package com.ivy.reports

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.Transaction
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.repository.mapper.TransactionMapper
import com.ivy.domain.money.TransactionFilter
import com.ivy.domain.money.happened
import com.ivy.domain.usecase.transaction.MonthlySpendingUseCase
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.datamodel.temp.toLegacy
import com.ivy.legacy.ui.kit.toKit
import com.ivy.ui.ComposeViewModel
import com.ivy.ui.kit.filter.FilterChipKey
import com.ivy.ui.kit.filter.tidied
import com.ivy.ui.kit.filter.without
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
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
import java.util.UUID
import javax.inject.Inject

/** A quick choice of several chips is one count. */
private const val CountDebounceMillis = 120L

@Stable
@HiltViewModel
class ReportViewModel @Inject constructor(
    private val loader: ReportLoader,
    private val bills: ReportBills,
    private val exports: ReportExports,
    private val monthlySpending: MonthlySpendingUseCase,
    private val dataObserver: DataObserver,
    private val ivyContext: IvyWalletCtx,
    private val transactionMapper: TransactionMapper,
    private val timeProvider: TimeProvider,
    private val timeConverter: TimeConverter,
) : ComposeViewModel<ReportScreenState, ReportScreenEvent>() {

    /** "Without a category" among the categories of a [ReportFilter]. Its name is never shown. */
    private val unSpecifiedCategory = Category(
        name = NotBlankTrimmedString.unsafe("-"),
        color = ColorInt(0),
        icon = null,
        id = CategoryId(UUID.randomUUID()),
        orderNum = 0.0,
    )
    private val unspecified = unSpecifiedCategory.id.value

    private var state by mutableStateOf(
        ReportScreenState(
            loading = true,
            unspecified = unspecified,
            startDay = ivyContext.startDayOfMonth,
            period = ivyContext.selectedPeriod.toKit(ivyContext.startDayOfMonth),
        )
    )

    /** What the user opened or closed. Untouched, a slip is open only when there is no receipt. */
    private var upcomingChoice by mutableStateOf<Boolean?>(null)
    private var overdueChoice by mutableStateOf<Boolean?>(null)

    /** The period follows the one of the app until it is chosen here, and again once that one changes. */
    private var ownPeriod: TimePeriod? = null
    private var seenPeriod = ivyContext.selectedPeriod
    private var seenStartDay = ivyContext.startDayOfMonth

    /** What the report on screen was made of. */
    private var data: ReportData? = null

    /** One report at a time, so an older one never overwrites a newer one. */
    private val filterMutex = Mutex()

    /** For every count while the filter sheet is open, because nothing else can change them then. */
    private var counted: Deferred<ReportData>? = null
    private var countJob: Job? = null

    private val exporter by lazy { exports.exporter(viewModelScope) }

    @Composable
    override fun uiState(): ReportScreenState {
        LaunchedEffect(Unit) {
            start()
        }
        // What the slips record or "Batalin" brings back
        LaunchedEffect(Unit) {
            dataObserver.writeEvents.collect {
                if (it is DataWriteEvent.TransactionsChange) start()
            }
        }

        val export = exporter.job.collectAsState().value
        val current = state
        val isNothingPrinted = current.lines.isEmpty()
        return current.copy(
            upcomingExpanded = upcomingChoice ?: isNothingPrinted,
            overdueExpanded = overdueChoice ?: isNothingPrinted,
            export = export,
        )
    }

    override fun onEvent(event: ReportScreenEvent) {
        when (event) {
            is ReportScreenEvent.OnFilter -> inBackground { locked { show(event.filter) } }
            is ReportScreenEvent.OnRemovePart -> inBackground {
                // The chip can be tapped again until the new report is there
                changeFilter { if (event.part in it.parts()) it.toggled(event.part) else it }
            }

            is ReportScreenEvent.OnRemoveChip -> inBackground { removeChip(event.key) }
            is ReportScreenEvent.OnPeriod -> setPeriod(event.period)
            is ReportScreenEvent.OnRemoveAllParts -> inBackground { changeFilter { it.withoutParts() } }
            ReportScreenEvent.OnRetry -> start()
            ReportScreenEvent.OnShowMore -> update { copy(shownRows = shownRows + RowsPerPage) }
            is ReportScreenEvent.OnOverdueExpanded -> overdueChoice = event.overdueExpanded
            is ReportScreenEvent.OnUpcomingExpanded -> upcomingChoice = event.upcomingExpanded
            is ReportScreenEvent.OnLoadSpending -> inBackground { loadSpending(event.year) }
            // Not in the background, so that the taps in the sheet keep their order
            is ReportScreenEvent.OnFilterSheetVisible -> showFilterSheet(event.visible)
            is ReportScreenEvent.OnDraft -> changeDraft(event.draft)
            is ReportScreenEvent.OnDraftFilter -> draftFilter(event.filter)
            is ReportScreenEvent.OnDraftCounts -> draftCounts(event.countsTransfers)
            is ReportScreenEvent.OnApplyDraft -> applyDraft()
            else -> onBillOrExport(event)
        }
    }

    private fun draftFilter(filter: TransactionFilter) {
        val draft = state.draft ?: return
        changeDraft(draft.with(filter, state.accounts, state.categories, unspecified))
    }

    private fun draftCounts(countsTransfers: Boolean) {
        val draft = state.draft ?: return
        changeDraft(draft.copy(countsTransfers = countsTransfers))
    }

    private fun onBillOrExport(event: ReportScreenEvent) {
        when (event) {
            is ReportScreenEvent.OnOpenBill -> openBill(event.id)
            ReportScreenEvent.OnCloseBill -> update { copy(openBill = null) }
            is ReportScreenEvent.OnBillAmount -> changeBill { it.withAmount(event.amount, money) }
            is ReportScreenEvent.OnBillTime -> changeBill { it.copy(time = event.time) }
            is ReportScreenEvent.OnBillNote -> changeBill {
                it.copy(note = event.note.takeIf(String::isNotBlank))
            }

            is ReportScreenEvent.OnBillAccount -> setBillAccount(event.accountId, event.onNoRate)
            is ReportScreenEvent.OnPayOrGet -> payOpenBill(event.onResult)
            is ReportScreenEvent.SkipTransaction -> {
                update { copy(openBill = null) }
                bills.skip(listOf(event.id), event.onResult)
            }

            is ReportScreenEvent.SkipTransactions -> bills.skip(event.ids, event.onResult)
            is ReportScreenEvent.OnExport -> export(event.request)
            is ReportScreenEvent.OnExportRetry -> exporter.retry(event.root)
            is ReportScreenEvent.OnExportShare -> exporter.share(event.root)
            ReportScreenEvent.OnExportClose -> exporter.close()
            else -> Unit
        }
    }

    private fun inBackground(action: suspend () -> Unit) {
        viewModelScope.launch(Dispatchers.Default) { action() }
    }

    /** From any thread, without losing a change of another one. */
    private fun update(change: ReportScreenState.() -> ReportScreenState) {
        synchronized(this) { state = state.change() }
    }

    /** A report that fails leaves "Coba lagi". */
    private suspend fun locked(action: suspend () -> Unit) {
        filterMutex.withLock {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                Timber.e(e, "Report failed")
                update { copy(failed = true, loading = false) }
            }
        }
    }

    private fun start() {
        viewModelScope.launch(Dispatchers.IO) { locked { refresh() } }
    }

    /** Something could have changed while the report was not on screen. */
    private suspend fun refresh() {
        update { copy(failed = false) }
        val loaded = loader.load()
        val categories = loaded.categories()
        val startDay = ivyContext.startDayOfMonth
        if (ivyContext.selectedPeriod != seenPeriod || startDay != seenStartDay) {
            seenPeriod = ivyContext.selectedPeriod
            seenStartDay = startDay
            ownPeriod = null
        }
        val period = ownPeriod ?: ivyContext.selectedPeriod
        val refreshed = state.filter?.refreshed(
            baseCurrency = loaded.money.base.code,
            oldAccounts = state.accounts,
            newAccounts = loaded.accounts,
            oldCategories = state.categories,
            newCategories = categories
        )?.copy(period = period)
        // Open with a report of the period instead of an empty screen
        val filter = refreshed ?: ReportFilter.everything(
            baseCurrency = loaded.money.base.code,
            period = period,
            accounts = loaded.accounts,
            categories = categories
        )
        // Without an account there is nothing to report
        apply(filter.takeIf { it.validate() }, loaded, isNew = false)
    }

    /** The report of a filter that was chosen here. */
    private suspend fun show(filter: ReportFilter?) {
        if (filter != null && filter.period != state.filter?.period) ownPeriod = filter.period
        apply(filter, loader.load(), isNew = filter != state.filter)
    }

    private suspend fun changeFilter(change: (draft: ReportFilter) -> ReportFilter) = locked {
        val current = state.filter ?: return@locked
        val accounts = state.accounts
        val categories = state.categories
        show(change(current.toDraft(accounts, categories)).toFilter(accounts, categories))
    }

    private suspend fun removeChip(key: Any) {
        if (key !is FilterChipKey) return
        changeFilter { draft ->
            if (key == FilterChipKey.CountedTransfers) {
                draft.copy(countsTransfers = false)
            } else {
                val left = draft.toTransactionFilter(null, unspecified).tidied(state.choices).without(key)
                draft.with(left, state.accounts, state.categories, unspecified)
            }
        }
    }

    private fun setPeriod(period: TimePeriod) {
        ownPeriod = period
        state.draft?.let { changeDraft(it.copy(period = period)) }
        inBackground { changeFilter { it.copy(period = period) } }
    }

    private fun ReportData.categories(): ImmutableList<Category> =
        (categoriesById.values + unSpecifiedCategory).toImmutableList()

    /** What a filter lets through, for the rules of 3.0. */
    private fun ReportFilter.criteria(data: ReportData): TransactionFilter =
        toDraft(data.accounts, data.categories())
            .toTransactionFilter(
                range = period?.dayRange(ivyContext.startDayOfMonth, timeConverter, timeProvider),
                unspecified = unspecified,
            )
            .tidied(data.choices)

    /** All at once, so that the screen never shows the total of one filter with the list of another. */
    private suspend fun apply(filter: ReportFilter?, loaded: ReportData, isNew: Boolean) {
        if (filter != null && !filter.validate()) return
        val report = filter?.let { report(it, loaded) }
        val startDay = ivyContext.startDayOfMonth
        data = loaded
        update {
            copy(
                baseCurrency = loaded.money.base.code,
                categories = loaded.categories(),
                accounts = loaded.accounts,
                choices = loaded.choices,
                filter = filter,
                period = filter?.period?.toKit(startDay) ?: period,
                startDay = startDay,
                hasTransactions = loaded.transactions.isNotEmpty(),
                receipt = if (isNew) receipt + 1 else receipt,
                shownRows = if (isNew) RowsPerPage else shownRows,
                // Not of a payment that is gone
                openBill = openBill?.takeIf { draft ->
                    loaded.transactions.any { it.id.value == draft.bill.id && !it.settled }
                },
                failed = false,
                loading = false,
            ).with(report).copy(
                transactions = report?.happened.toLegacy(),
                upcomingTransactions = report?.upcoming.toLegacy(),
                overdueTransactions = report?.late.toLegacy(),
            )
        }
    }

    private suspend fun report(filter: ReportFilter, loaded: ReportData): Report {
        val criteria = filter.criteria(loaded)
        val severalMonths = hasSeveralMonths(
            period = filter.period?.toKit(ivyContext.startDayOfMonth) ?: state.period,
            range = criteria.range,
        )
        return loaded.report(
            matching = loader.filtered(criteria, loaded.transactions),
            shape = ReportShape(criteria.accounts, filter.countsTransfers, severalMonths, timeProvider.getZoneId()),
        )
    }

    private fun List<Transaction>?.toLegacy(): ImmutableList<com.ivy.base.legacy.Transaction> =
        orEmpty().map { it.toLegacy(transactionMapper) }.toImmutableList()

    private fun showFilterSheet(visible: Boolean) {
        val shown = state.filter
        if (visible && shown != null) {
            update {
                copy(
                    filterSheetVisible = true,
                    draft = shown.toDraft(accounts, categories),
                    matches = transactions.size,
                    matchesPlanned = upcomingTransactions.size + overdueTransactions.size,
                )
            }
            counted = viewModelScope.async(Dispatchers.Default) { loader.load() }
        } else {
            countJob?.cancel()
            counted = null
            update { copy(filterSheetVisible = false, draft = null) }
        }
    }

    private fun changeDraft(changed: ReportFilter) {
        update { copy(draft = changed) }
        val all = counted ?: return
        countJob?.cancel()
        // The old number stays until the new one is there
        countJob = viewModelScope.launch(Dispatchers.Default) {
            delay(CountDebounceMillis)
            val loaded = all.await()
            val criteria = changed.toFilter(loaded.accounts, loaded.categories()).criteria(loaded)
            val matching = loader.filtered(criteria, loaded.transactions)
            ensureActive()
            update {
                copy(
                    matches = matching.count { it.happened(loaded.money.today, loaded.money.dayOf) },
                    matchesPlanned = matching.count { !it.settled },
                )
            }
        }
    }

    private fun applyDraft() {
        val chosen = state.draft ?: return
        val accounts = state.accounts
        val categories = state.categories
        showFilterSheet(false)
        inBackground { locked { show(chosen.toFilter(accounts, categories)) } }
    }

    private suspend fun loadSpending(year: Int) {
        val spending = monthlySpending(year)
        update {
            copy(
                firstYear = spending.firstYear,
                spending = (this.spending + spending.months).toImmutableMap(),
            )
        }
    }

    private fun openBill(id: UUID) {
        val draft = data?.billDraft(id, timeProvider.getZoneId()) ?: return
        update { copy(openBill = draft) }
    }

    private val money get() = requireNotNull(data).money

    private fun changeBill(change: (BillDraft) -> BillDraft) {
        update { copy(openBill = openBill?.let(change)) }
    }

    private fun setBillAccount(accountId: UUID, onNoRate: () -> Unit) {
        val account = data?.domainAccounts?.find { it.id.value == accountId } ?: return
        val draft = state.openBill ?: return
        val moved = draft.withAccount(account, money)
        if (moved == null) onNoRate() else update { copy(openBill = moved) }
    }

    private fun payOpenBill(onResult: (WriteResult) -> Unit) {
        val draft = state.openBill ?: return
        update { copy(openBill = null) }
        bills.pay(draft, onResult)
    }

    private fun export(request: ExportRequest) {
        val filter = state.filter ?: return
        viewModelScope.launch {
            val loaded = data ?: return@launch
            try {
                val criteria = filter.criteria(loaded)
                exports.start(exporter, request, criteria, filter.countsTransfers) {
                    loader.filtered(criteria, loader.load().transactions)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                Timber.e(e, "Report export failed")
                request.onFailed()
            }
        }
    }
}
