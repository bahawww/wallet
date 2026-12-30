package com.ivy.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.DataObserver
import com.ivy.data.repository.CategoryRepository
import com.ivy.domain.usecase.planned.NextPlannedPayment
import com.ivy.ui.ComposeViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import timber.log.Timber
import java.time.LocalDate
import javax.inject.Inject

/** [name] null = no title and no category. */
data class NextBill(
    val name: String?,
    val amount: Double,
    val currency: String,
    val date: LocalDate,
)

data class MoreState(
    val today: LocalDate,
    val isLoading: Boolean,
    val next: NextBill?,
)

sealed interface MoreEvent

@Stable
@HiltViewModel
class MoreViewModel @Inject constructor(
    private val nextPlannedPayment: NextPlannedPayment,
    private val categoryRepository: CategoryRepository,
    private val dataObserver: DataObserver,
    private val timeProvider: TimeProvider,
    private val timeConverter: TimeConverter,
) : ComposeViewModel<MoreState, MoreEvent>() {

    private var isLoading by mutableStateOf(true)
    private var next by mutableStateOf<NextBill?>(null)
    private var loadJob: Job? = null

    @Composable
    override fun uiState(): MoreState {
        LaunchedEffect(Unit) {
            refresh()
            dataObserver.writeEvents.collect { refresh() }
        }
        return MoreState(today = timeProvider.localDateNow(), isLoading = isLoading, next = next)
    }

    override fun onEvent(event: MoreEvent) {
        // The tab has no events: its buttons only open pages
    }

    private fun refresh() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch { load() }
    }

    /** A failed read looks like no bill at all, without a message. */
    @Suppress("TooGenericExceptionCaught")
    private suspend fun load() {
        next = try {
            read()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Next planned payment not read")
            null
        }
        isLoading = false
    }

    private suspend fun read(): NextBill? {
        val bill = nextPlannedPayment() ?: return null
        val category = bill.category?.let { categoryRepository.findById(it) }
        return NextBill(
            name = bill.title?.value ?: category?.name?.value,
            amount = bill.value.amount.value,
            currency = bill.value.asset.code,
            date = with(timeConverter) { bill.time.toLocalDate() },
        )
    }
}
