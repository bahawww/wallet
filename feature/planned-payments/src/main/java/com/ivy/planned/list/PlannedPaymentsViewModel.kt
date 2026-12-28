package com.ivy.planned.list

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.viewModelScope
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.threading.DispatchersProvider
import com.ivy.base.time.TimeProvider
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.repository.ExchangeRatesRepository
import com.ivy.legacy.domain.undo.BillsUseCase
import com.ivy.navigation.Navigation
import com.ivy.ui.ComposeViewModel
import com.ivy.wallet.domain.deprecated.logic.notification.TransactionReminderLogic
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.YearMonth
import javax.inject.Inject

/** The calendar has this month and the next 24. */
internal const val MonthsAhead = 24L

@Suppress("LongParameterList")
@Stable
@HiltViewModel
class PlannedPaymentsViewModel @Inject constructor(
    private val loader: BillsLoader,
    private val memory: BillsMemory,
    private val billsUseCase: BillsUseCase,
    private val writer: BillWriter,
    private val dataObserver: DataObserver,
    private val exchangeRatesRepository: ExchangeRatesRepository,
    private val sharedPrefs: SharedPrefs,
    private val reminderLogic: TransactionReminderLogic,
    private val timeProvider: TimeProvider,
    private val dispatchers: DispatchersProvider,
    private val navigation: Navigation,
) : ComposeViewModel<PlannedPaymentsScreenState, PlannedPaymentsScreenEvent>() {

    private var data by mutableStateOf<BillsData?>(null)
    private var months by mutableStateOf<ImmutableList<BillMonth>>(persistentListOf())
    private var reloadJob: Job? = null

    @Composable
    override fun uiState(): PlannedPaymentsScreenState {
        LaunchedEffect(Unit) {
            // Again after coming back, the numbers may have changed. A screen that leaves must not take the load along
            viewModelScope.launch { reload() }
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
        LaunchedEffect(Unit) {
            snapshotFlow { data to shownMonth() }.collectLatest { (loaded, month) ->
                if (loaded != null) months = withContext(dispatchers.io) { loaded.around(month) }
            }
        }

        return PlannedPaymentsScreenState(
            isLoading = data == null,
            today = timeProvider.localDateNow(),
            month = shownMonth(),
            months = months,
            day = memory.day,
            isByAmount = memory.isByAmount,
            isDoneOpen = memory.isDoneOpen,
            goesToTop = memory.goesToTop,
            asksNotification = memory.asksNotification,
        )
    }

    override fun onEvent(event: PlannedPaymentsScreenEvent) {
        when (event) {
            PlannedPaymentsScreenEvent.Back -> navigation.back()
            is PlannedPaymentsScreenEvent.Open -> navigation.navigateTo(event.screen)
            is PlannedPaymentsScreenEvent.ShowMonth -> {
                memory.month = event.month
                memory.clearDay()
            }

            is PlannedPaymentsScreenEvent.SelectDay -> memory.day = event.day
            PlannedPaymentsScreenEvent.ToggleSort -> memory.isByAmount = !memory.isByAmount
            PlannedPaymentsScreenEvent.ToggleDone -> memory.isDoneOpen = !memory.isDoneOpen
            PlannedPaymentsScreenEvent.ScrolledToTop -> memory.goesToTop = false
            PlannedPaymentsScreenEvent.AskedNotification -> memory.asksNotification = false
            PlannedPaymentsScreenEvent.AllowNotifications -> allowNotifications()
            is PlannedPaymentsScreenEvent.SkipAll -> writer.write(event.onResult) { billsUseCase.skip(event.ids) }
        }
    }

    private fun shownMonth(): YearMonth {
        val now = YearMonth.from(timeProvider.localDateNow())
        return memory.month.coerceIn(now, now.plusMonths(MonthsAhead))
    }

    private fun BillsData.around(month: YearMonth): ImmutableList<BillMonth> {
        val now = YearMonth.from(money.today)
        return listOf(month.minusMonths(1), month, month.plusMonths(1))
            .filter { it >= now && it <= now.plusMonths(MonthsAhead) }
            .map { month(it) }
            .toImmutableList()
    }

    private suspend fun reload() {
        reloadJob?.cancel()
        reloadJob = currentCoroutineContext()[Job]
        data = loader.load()
    }

    private fun allowNotifications() {
        sharedPrefs.putBoolean(SharedPrefs.NOTIF_BILLS, true)
        sharedPrefs.putBoolean(SharedPrefs.SHOW_NOTIFICATIONS, true)
        reminderLogic.scheduleReminder()
    }
}
