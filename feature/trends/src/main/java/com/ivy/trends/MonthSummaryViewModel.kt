package com.ivy.trends

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.referentialEqualityPolicy
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.lifecycle.viewModelScope
import com.ivy.base.time.TimeProvider
import com.ivy.data.DataObserver
import com.ivy.domain.money.InsightFilter
import com.ivy.domain.money.PeriodRules
import com.ivy.domain.usecase.transaction.MonthlySpendingUseCase
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.ui.kit.toKit
import com.ivy.legacy.ui.kit.toTimePeriod
import com.ivy.navigation.MonthSummaryScreen
import com.ivy.ui.ComposeViewModel
import com.ivy.ui.kit.model.KitPeriod
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

@Immutable
data class MonthSummaryState(
    /** The one of the title. */
    val month: YearMonth,
    val startDay: Int,
    /** A panel beside another page has its own month and does not move the period of the app. */
    val isPanel: Boolean,
    val content: MonthSummaryContent,
    val firstYear: Int,
    val monthlySpending: ImmutableMap<YearMonth, Double>,
)

@Immutable
sealed interface MonthSummaryContent {
    data object Loading : MonthSummaryContent
    data object Failed : MonthSummaryContent
    data class Shown(val summary: MonthSummary, val currency: String) : MonthSummaryContent
}

sealed interface MonthSummaryEvent {
    data class SelectPeriod(val period: KitPeriod) : MonthSummaryEvent
    data class LoadSpending(val year: Int) : MonthSummaryEvent
    data object Retry : MonthSummaryEvent
}

/** The numbers of one month, of all accounts: the filter of Insight is not for this page. */
@Stable
@HiltViewModel
class MonthSummaryViewModel @Inject constructor(
    private val source: TrendsSource,
    private val monthlySpendingUseCase: MonthlySpendingUseCase,
    private val dataObserver: DataObserver,
    private val ivyContext: IvyWalletCtx,
    private val timeProvider: TimeProvider,
) : ComposeViewModel<MonthSummaryState, MonthSummaryEvent>() {

    // Each visit has its own instance, which can be equal to the last one
    private var screen by mutableStateOf(MonthSummaryScreen(), referentialEqualityPolicy())
    private var startDay by mutableStateOf(ivyContext.startDayOfMonth)
    private var month by mutableStateOf(sharedMonth())
    private var content by mutableStateOf<MonthSummaryContent>(MonthSummaryContent.Loading)
    private var firstYear by mutableStateOf(timeProvider.localDateNow().year)
    private var monthlySpending by mutableStateOf<ImmutableMap<YearMonth, Double>>(persistentMapOf())
    private var loadJob: Job? = null

    /** Before the first frame of a visit. */
    fun open(screen: MonthSummaryScreen) {
        if (screen === this.screen) return
        loadJob?.cancel()
        this.screen = screen
        month = screen.month ?: sharedMonth()
        content = MonthSummaryContent.Loading
    }

    @Composable
    override fun uiState(): MonthSummaryState {
        LaunchedEffect(screen) { load() }
        LaunchedEffect(Unit) { dataObserver.writeEvents.collect { load() } }
        return MonthSummaryState(
            month = month,
            startDay = startDay,
            isPanel = screen.month != null,
            content = content,
            firstYear = firstYear,
            monthlySpending = monthlySpending,
        )
    }

    override fun onEvent(event: MonthSummaryEvent) {
        when (event) {
            is MonthSummaryEvent.SelectPeriod -> select(event.period)
            is MonthSummaryEvent.LoadSpending -> loadSpending(event.year)
            MonthSummaryEvent.Retry -> {
                content = MonthSummaryContent.Loading
                load()
            }
        }
    }

    /** Another kind of period is not shown here: it goes to the other pages, which the screen returns to. */
    private fun select(period: KitPeriod) {
        val picked = (period as? KitPeriod.Month)?.name
        if (screen.month == null) {
            ivyContext.updateSelectedPeriodInMemory(period.toTimePeriod(startDay))
        }
        if (picked != null) {
            month = picked
            load()
        }
    }

    private fun sharedMonth(): YearMonth =
        (ivyContext.selectedPeriod.toKit(startDay) as? KitPeriod.Month)?.name
            ?: PeriodRules(startDay).monthOf(timeProvider.localDateNow())

    /** What is shown stays until the new numbers are there. */
    @Suppress("TooGenericExceptionCaught")
    private fun load() {
        val asked = month
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            try {
                val (day, shown) = withContext(Dispatchers.Default) {
                    val reading = source.read(InsightFilter())
                    reading.startDay to MonthSummaryContent.Shown(reading.calculator.summary(asked), reading.currency)
                }
                Snapshot.withMutableSnapshot {
                    startDay = day
                    content = shown
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Loading the summary of a month failed")
                content = MonthSummaryContent.Failed
            } catch (e: OutOfMemoryError) {
                Timber.e(e, "Loading the summary of a month failed")
                content = MonthSummaryContent.Failed
            }
        }
    }

    private fun loadSpending(year: Int) {
        viewModelScope.launch {
            val spending = monthlySpendingUseCase(year)
            firstYear = spending.firstYear
            monthlySpending = (monthlySpending + spending.months).toImmutableMap()
        }
    }
}
