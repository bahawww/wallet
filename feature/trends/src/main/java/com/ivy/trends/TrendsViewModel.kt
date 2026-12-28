package com.ivy.trends

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.lifecycle.viewModelScope
import com.ivy.base.time.TimeProvider
import com.ivy.data.DataObserver
import com.ivy.domain.usecase.insight.InsightFilterStore
import com.ivy.domain.usecase.transaction.MonthlySpendingUseCase
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.ui.kit.toKit
import com.ivy.legacy.ui.kit.toTimePeriod
import com.ivy.ui.ComposeViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

/** Lives as long as the app, and with it the chosen sheet and range. */
@Stable
@HiltViewModel
class TrendsViewModel @Inject constructor(
    private val source: TrendsSource,
    private val monthlySpendingUseCase: MonthlySpendingUseCase,
    private val insightFilter: InsightFilterStore,
    private val dataObserver: DataObserver,
    private val ivyContext: IvyWalletCtx,
    timeProvider: TimeProvider,
) : ComposeViewModel<TrendsState, TrendsEvent>() {

    private var sheet by mutableStateOf(TrendsSheet.PerDay)
    private var range by mutableStateOf(TrendsRange.SixMonths)

    // Home and the other pages of the analysis have the same one
    private var period by mutableStateOf(ivyContext.selectedPeriod)
    private var startDay by mutableStateOf(ivyContext.startDayOfMonth)
    private var content by mutableStateOf<TrendsContent>(TrendsContent.Loading)
    private var isDrawn by mutableStateOf(false)
    private var firstYear by mutableStateOf(timeProvider.localDateNow().year)
    private var monthlySpending by mutableStateOf<ImmutableMap<YearMonth, Double>>(persistentMapOf())
    private var loadJob: Job? = null

    /** Before the first frame of a visit: a pocket of Home asks for its sheet. */
    fun open() {
        ivyContext.trendSheet?.let { sheet = TrendsSheet.entries.getOrNull(it) ?: sheet }
        ivyContext.trendSheet = null
    }

    @Composable
    override fun uiState(): TrendsState {
        LaunchedEffect(Unit) { load() }
        // Also while the page is shown: a change of the filter or of a transaction
        LaunchedEffect(Unit) { insightFilter.filter.drop(1).collect { load() } }
        LaunchedEffect(Unit) { dataObserver.writeEvents.collect { load() } }
        return TrendsState(
            period = period.toKit(startDay),
            startDay = startDay,
            sheet = sheet,
            range = range,
            content = content,
            isDrawn = isDrawn,
            firstYear = firstYear,
            monthlySpending = monthlySpending,
        )
    }

    override fun onEvent(event: TrendsEvent) {
        when (event) {
            is TrendsEvent.SelectPeriod -> {
                ivyContext.updateSelectedPeriodInMemory(event.period.toTimePeriod(startDay))
                load()
            }

            is TrendsEvent.SelectSheet -> sheet = event.sheet
            TrendsEvent.NextRange -> range = TrendsRange.entries[(range.ordinal + 1) % TrendsRange.entries.size]
            is TrendsEvent.LoadSpending -> loadSpending(event.year)
            TrendsEvent.Retry -> {
                content = TrendsContent.Loading
                load()
            }

            TrendsEvent.Drawn -> isDrawn = true
        }
    }

    /** What is shown stays until the new amounts are there. */
    @Suppress("TooGenericExceptionCaught")
    private fun load() {
        val newPeriod = ivyContext.selectedPeriod
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            try {
                val (day, shown) = withContext(Dispatchers.Default) { read(newPeriod) }
                show(newPeriod, day, shown)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Loading the trends failed")
                show(newPeriod, startDay, TrendsContent.Failed(isOutOfMemory = false))
            } catch (e: OutOfMemoryError) {
                Timber.e(e, "Loading the trends failed")
                show(newPeriod, startDay, TrendsContent.Failed(isOutOfMemory = true))
            }
        }
    }

    private suspend fun read(period: TimePeriod): Pair<Int, TrendsContent> {
        val reading = source.read(insightFilter.filter.value)
        val trends = reading.calculator.trends(period.toKit(reading.startDay))
        return reading.startDay to TrendsContent.Shown(trends, reading.currency)
    }

    // Together, so that a month is never above the numbers of another one
    private fun show(newPeriod: TimePeriod, day: Int, loaded: TrendsContent): Unit = Snapshot.withMutableSnapshot {
        period = newPeriod
        startDay = day
        content = loaded
    }

    private fun loadSpending(year: Int) {
        viewModelScope.launch {
            val spending = monthlySpendingUseCase(year)
            firstYear = spending.firstYear
            monthlySpending = (monthlySpending + spending.months).toImmutableMap()
        }
    }
}
