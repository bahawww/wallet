package com.ivy.analysis

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.DataObserver
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import com.ivy.domain.money.DayRange
import com.ivy.domain.money.InsightFilter
import com.ivy.domain.money.PeriodRules
import com.ivy.domain.money.TransactionFilter
import com.ivy.domain.money.within
import com.ivy.domain.usecase.category.CategoryTypesUseCase
import com.ivy.domain.usecase.insight.InsightFilterStore
import com.ivy.domain.usecase.transaction.FilterTransactions
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.ui.kit.toKit
import com.ivy.legacy.ui.kit.toUi
import com.ivy.reports.ExportRequest
import com.ivy.reports.ReportExports
import com.ivy.ui.ComposeViewModel
import com.ivy.ui.kit.filter.FilterChoices
import com.ivy.ui.kit.filter.tidied
import com.ivy.ui.kit.filter.without
import com.ivy.ui.kit.model.KitPeriod
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import timber.log.Timber
import java.time.LocalDate
import javax.inject.Inject

@Stable
@HiltViewModel
internal class AnalysisViewModel @Inject constructor(
    private val ivyContext: IvyWalletCtx,
    private val insightFilter: InsightFilterStore,
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val categoryTypes: CategoryTypesUseCase,
    private val filterTransactions: FilterTransactions,
    private val exports: ReportExports,
    private val dataObserver: DataObserver,
    private val timeProvider: TimeProvider,
    private val timeConverter: TimeConverter,
) : ComposeViewModel<AnalysisState, AnalysisEvent>() {

    private var choices by mutableStateOf(FilterChoices(emptyList(), emptyList()))
    private var draft by mutableStateOf<TransactionFilter?>(null)
    private val exporter by lazy { exports.exporter(viewModelScope) }

    @Composable
    override fun uiState(): AnalysisState {
        LaunchedEffect(Unit) {
            loadChoices()
            // A new name of a category or an account shows in its chip
            dataObserver.writeEvents.collect { loadChoices() }
        }
        return AnalysisState(
            filter = insightFilter.filter.collectAsState().value,
            choices = choices,
            draft = draft,
            export = exporter.job.collectAsState().value,
        )
    }

    override fun onEvent(event: AnalysisEvent) {
        when (event) {
            AnalysisEvent.OnOpenFilter -> draft = insightFilter.filter.value.within(range = null)
            is AnalysisEvent.OnDraft -> draft = event.filter
            AnalysisEvent.OnApplyDraft -> applyDraft()
            AnalysisEvent.OnCloseFilter -> draft = null
            is AnalysisEvent.OnRemoveChip -> use(insightFilter.filter.value.within(range = null).without(event.key))
            is AnalysisEvent.OnExport -> export(event.request)
            is AnalysisEvent.OnExportRetry -> exporter.retry(event.root)
            is AnalysisEvent.OnExportShare -> exporter.share(event.root)
            AnalysisEvent.OnExportClose -> exporter.close()
        }
    }

    private fun applyDraft() {
        draft?.let { use(it.tidied(choices)) }
        draft = null
    }

    private fun use(filter: TransactionFilter) {
        insightFilter.set(InsightFilter(categories = filter.categories, accounts = filter.accounts))
    }

    /** Expense categories and all accounts, also those out of the total. */
    private suspend fun loadChoices() {
        val types = categoryTypes()
        choices = FilterChoices(
            categories = categoryRepository.findAll()
                .filter { types[it.id] != TransactionType.INCOME }
                .map { it.toUi(TransactionType.EXPENSE) },
            accounts = accountRepository.findAll().map { it.toUi() },
        )
    }

    private fun export(request: ExportRequest) {
        viewModelScope.launch {
            try {
                val filter = insightFilter.filter.value.within(shownDays())
                exports.start(exporter, request, filter, countsTransfers = false) { filterTransactions(filter) }
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                Timber.e(e, "Insight export failed")
                request.onFailed()
            }
        }
    }

    /** The days of the period that Kategori and Tren show, as Laporan takes them. */
    private fun shownDays(): DayRange {
        val period = ivyContext.selectedPeriod
        val startDay = ivyContext.startDayOfMonth
        val kit = period.toKit(startDay)
        if (kit is KitPeriod.Month) return PeriodRules(startDay).range(kit.name)
        val range = period.fromToRange ?: period.toRange(startDay, timeConverter, timeProvider)
        return with(timeConverter) {
            DayRange(range.from?.toLocalDate() ?: LocalDate.MIN, range.to?.toLocalDate() ?: LocalDate.MAX)
        }
    }
}
