package com.ivy.planned.list

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.ivy.base.threading.DispatchersProvider
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.repository.ExchangeRatesRepository
import com.ivy.legacy.domain.undo.BillsUseCase
import com.ivy.navigation.Navigation
import com.ivy.ui.ComposeViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@Stable
@HiltViewModel
class AllSchedulesViewModel @Inject constructor(
    private val loader: BillsLoader,
    private val billsUseCase: BillsUseCase,
    private val writer: BillWriter,
    private val dataObserver: DataObserver,
    private val exchangeRatesRepository: ExchangeRatesRepository,
    private val dispatchers: DispatchersProvider,
    private val navigation: Navigation,
) : ComposeViewModel<AllSchedulesState, AllSchedulesEvent>() {

    private var schedules by mutableStateOf<AllSchedules?>(null)
    private var reloadJob: Job? = null

    @Composable
    override fun uiState(): AllSchedulesState {
        LaunchedEffect(Unit) {
            viewModelScope.launch { reload() }
        }
        LaunchedEffect(Unit) {
            exchangeRatesRepository.findAll().distinctUntilChanged().drop(1).collect {
                viewModelScope.launch { reload() }
            }
        }
        LaunchedEffect(Unit) {
            dataObserver.writeEvents.collect { event ->
                if (event is DataWriteEvent.TransactionsChange) viewModelScope.launch { reload() }
            }
        }
        return AllSchedulesState(schedules)
    }

    override fun onEvent(event: AllSchedulesEvent) {
        when (event) {
            AllSchedulesEvent.Back -> navigation.back()
            is AllSchedulesEvent.Open -> navigation.navigateTo(event.screen)
            // Delete and its undo both write transactions or tags of the rule: the list loads again after them
            is AllSchedulesEvent.Delete -> writer.write({ result ->
                viewModelScope.launch { reload() }
                event.onResult(result)
            }) { billsUseCase.delete(event.ruleId) }
        }
    }

    private suspend fun reload() {
        reloadJob?.cancel()
        reloadJob = currentCoroutineContext()[Job]
        val data = loader.load()
        schedules = withContext(dispatchers.io) { data.schedules() }
    }
}
