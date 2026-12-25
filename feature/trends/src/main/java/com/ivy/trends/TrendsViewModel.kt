package com.ivy.trends

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import arrow.core.toOption
import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.db.dao.read.ExchangeRatesDao
import com.ivy.data.repository.TransactionRepository
import com.ivy.legacy.datamodel.temp.toLegacyDomain
import com.ivy.legacy.domain.action.viewmodel.home.ShouldHideIncomeAct
import com.ivy.ui.ComposeViewModel
import com.ivy.wallet.domain.action.account.AccountsAct
import com.ivy.wallet.domain.action.global.StartDayOfMonthAct
import com.ivy.wallet.domain.action.settings.BaseCurrencyAct
import com.ivy.wallet.domain.action.viewmodel.home.ShouldHideBalanceAct
import com.ivy.wallet.domain.pure.exchange.ExchangeData
import com.ivy.wallet.domain.pure.exchange.exchange
import com.ivy.wallet.domain.pure.util.orZero
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.time.YearMonth
import javax.inject.Inject

@Stable
@HiltViewModel
class TrendsViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val exchangeRatesDao: ExchangeRatesDao,
    private val accountsAct: AccountsAct,
    private val baseCurrencyAct: BaseCurrencyAct,
    private val startDayOfMonthAct: StartDayOfMonthAct,
    private val shouldHideBalanceAct: ShouldHideBalanceAct,
    private val shouldHideIncomeAct: ShouldHideIncomeAct,
    private val timeProvider: TimeProvider,
    private val timeConverter: TimeConverter,
) : ComposeViewModel<TrendsState, TrendsEvent>() {

    /** The charts of every range, and none without transactions. Null until they are loaded. */
    private var charts by mutableStateOf<Map<TrendsRange, TrendsContent.Chart>?>(null)
    private var error by mutableStateOf<String?>(null)
    private var range by mutableStateOf(TrendsRange.SixMonths)

    // Null is the current month
    private var selected by mutableStateOf<YearMonth?>(null)
    private var day by mutableStateOf<Int?>(null)
    private var loadJob: Job? = null

    private val state by derivedStateOf { state() }

    @Composable
    override fun uiState(): TrendsState {
        LaunchedEffect(Unit) {
            load()
        }
        return state
    }

    override fun onEvent(event: TrendsEvent) {
        when (event) {
            is TrendsEvent.SelectRange -> range = event.range
            is TrendsEvent.SelectMonth -> select(event.index)
            is TrendsEvent.ReadDay -> day = event.index
            TrendsEvent.Retry -> {
                error = null
                load()
            }
        }
    }

    private fun select(index: Int?) {
        val months = charts?.get(range)?.months ?: return
        if (index != null && index !in months.indices) return
        selected = index?.takeIf { it != months.lastIndex }?.let { months[it].month }
    }

    @Suppress("TooGenericExceptionCaught")
    private fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            try {
                charts = withContext(Dispatchers.Default) { read() }
                error = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Loading the trends failed")
                error = e.localizedMessage ?: e.javaClass.simpleName
            }
        }
    }

    private suspend fun read(): Map<TrendsRange, TrendsContent.Chart> {
        val baseCurrency = baseCurrencyAct(Unit)
        val currencyOfAccount = accountsAct(Unit)
            .filter { it.includeInBalance }
            .associate { it.id to (it.currency ?: baseCurrency) }
        val rates = currencyOfAccount.values.distinct().associateWith {
            exchangeRatesDao.findByBaseCurrencyAndCurrency(baseCurrency, it)?.toLegacyDomain()
        }
        val history = historyOf(
            transactions = transactionRepository.findAll(),
            currencyOfAccount = currencyOfAccount,
            startDayOfMonth = startDayOfMonthAct(Unit),
            timeProvider = timeProvider,
            timeConverter = timeConverter,
        ) { amount, currency ->
            // Without a rate an amount counts as zero, as on the home screen
            exchange(
                data = ExchangeData(baseCurrency, currency.toOption()),
                amount = amount,
                getExchangeRate = { _, from -> rates[from] }
            ).orZero()
        }
        val firstWithData = history.firstWithData ?: return emptyMap()
        val hideBalance = shouldHideBalanceAct(Unit)
        val hideIncome = shouldHideIncomeAct(Unit)
        return TrendsRange.entries.associateWith { range ->
            val count = range.months ?: (history.months.size - firstWithData).coerceAtLeast(ShortestRange)
            val months = history.months.takeLast(count)
            val hidden = history.months.size - months.size
            TrendsContent.Chart(
                days = history.days,
                months = months.toImmutableList(),
                balanceScale = chartScale(months.map { it.balance }),
                flowScale = chartScale(
                    months.map { it.expense } + if (hideIncome) emptyList() else months.map { it.income }
                ),
                averageExpense = months.drop((firstWithData - hidden).coerceAtLeast(0))
                    // The current month is not over, so it would lower the average
                    .dropLast(1)
                    .takeIf { it.isNotEmpty() }
                    ?.map { it.expense }
                    ?.average(),
                currency = baseCurrency,
                hideBalance = hideBalance,
                hideIncome = hideIncome,
            )
        }
    }

    private fun state(): TrendsState {
        val failure = error
        val loaded = charts
        val chart = loaded?.get(range)
        return TrendsState(
            range = range,
            content = when {
                failure != null -> TrendsContent.Failed(failure)
                loaded == null -> TrendsContent.Loading
                else -> chart ?: TrendsContent.Empty
            },
            month = chart?.months?.indexOfFirst { it.month == selected }?.takeIf { it >= 0 },
            day = day
        )
    }
}
