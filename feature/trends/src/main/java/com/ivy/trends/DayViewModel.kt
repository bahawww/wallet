package com.ivy.trends

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.referentialEqualityPolicy
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.lifecycle.viewModelScope
import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeProvider
import com.ivy.data.DataObserver
import com.ivy.data.model.Expense
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import com.ivy.domain.money.DayRange
import com.ivy.domain.money.MoneyContextUseCase
import com.ivy.domain.money.happened
import com.ivy.domain.money.within
import com.ivy.domain.usecase.insight.InsightFilterStore
import com.ivy.domain.usecase.transaction.FilterTransactions
import com.ivy.legacy.ui.kit.toDays
import com.ivy.legacy.ui.kit.toUi
import com.ivy.navigation.DayScreen
import com.ivy.ui.ComposeViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import java.math.BigDecimal
import javax.inject.Inject
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

/** The transactions of one day, or of the days of one point of Tren, with the filter of Insight. */
@Stable
@HiltViewModel
class DayViewModel @Inject constructor(
    private val filterTransactions: FilterTransactions,
    private val insightFilter: InsightFilterStore,
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val moneyContext: MoneyContextUseCase,
    private val dataObserver: DataObserver,
    private val timeProvider: TimeProvider,
) : ComposeViewModel<DayState, DayEvent>() {

    private var screen by mutableStateOf(DayScreen(timeProvider.localDateNow()), referentialEqualityPolicy())
    private var content by mutableStateOf<DayContent>(DayContent.Loading)
    private var loadJob: Job? = null
    private var isOpen = false

    fun open(screen: DayScreen) {
        if (isOpen && screen == this.screen) return
        isOpen = true
        loadJob?.cancel()
        this.screen = screen
        content = DayContent.Loading
    }

    @Composable
    override fun uiState(): DayState {
        LaunchedEffect(screen) { load() }
        LaunchedEffect(Unit) { insightFilter.filter.drop(1).collect { load() } }
        LaunchedEffect(Unit) { dataObserver.writeEvents.collect { load() } }
        return DayState(from = screen.from, to = screen.to, content = content)
    }

    override fun onEvent(event: DayEvent) {
        when (event) {
            DayEvent.Retry -> {
                content = DayContent.Loading
                load()
            }
        }
    }

    @Suppress("TooGenericExceptionCaught")
    private fun load() {
        val asked = screen
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            try {
                val shown = withContext(Dispatchers.Default) { read(asked) }
                Snapshot.withMutableSnapshot { content = shown }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Loading a day failed")
                content = DayContent.Failed
            } catch (e: OutOfMemoryError) {
                Timber.e(e, "Loading a day failed")
                content = DayContent.Failed
            }
        }
    }

    private suspend fun read(screen: DayScreen): DayContent.Shown {
        val money = moneyContext()
        val today = timeProvider.localDateNow()
        val found = filterTransactions(insightFilter.filter.value.within(DayRange(screen.from, screen.to)))
            .filter { it.happened(today, money.dayOf) }
            .sortedByDescending { it.time }
        val accounts = accountRepository.findAll().associateBy { it.id }
        val categories = categoryRepository.findAll().associateBy { it.id }
        val zone = timeProvider.getZoneId()
        val rows = found.map { it.toUi(accounts, categories, zone) }
        val expense = found.filterIsInstance<Expense>().fold(BigDecimal.ZERO) { sum, tx ->
            sum + (money.toBase(tx.value) ?: BigDecimal.ZERO)
        }
        return DayContent.Shown(
            expense = expense.toDouble(),
            days = rows.toDays { tx ->
                when (tx.type) {
                    TransactionType.EXPENSE -> -tx.amount
                    TransactionType.INCOME -> tx.amount
                    TransactionType.TRANSFER -> null
                }
            }.toImmutableList(),
            currency = money.base.code,
        )
    }
}
