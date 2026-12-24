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

    private var loaded by mutableStateOf<Loaded?>(null)
    private var error by mutableStateOf<String?>(null)
    private var range by mutableStateOf(TrendsRange.SixMonths)

    // Null is the current month
    private var selected by mutableStateOf<YearMonth?>(null)
    private var loadJob: Job? = null

    private val content by derivedStateOf { content() }

    @Composable
    override fun uiState(): TrendsState {
        LaunchedEffect(Unit) {
            load()
        }
        return TrendsState(range = range, content = content)
    }

    override fun onEvent(event: TrendsEvent) {
        when (event) {
            // All ranges are a part of what is loaded
            is TrendsEvent.SelectRange -> range = event.range
            is TrendsEvent.SelectMonth -> select(event.index)
            TrendsEvent.Retry -> {
                error = null
                load()
            }
        }
    }

    private fun select(index: Int) {
        val chart = content as? TrendsContent.Chart ?: return
        chart.months.getOrNull(index)?.let { selected = it.month }
    }

    @Suppress("TooGenericExceptionCaught")
    private fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            try {
                loaded = withContext(Dispatchers.Default) { read() }
                error = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Loading the trends failed")
                error = e.localizedMessage ?: e.javaClass.simpleName
            }
        }
    }

    private suspend fun read(): Loaded {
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
        return Loaded(
            history = history,
            currency = baseCurrency,
            hideBalance = shouldHideBalanceAct(Unit),
            hideIncome = shouldHideIncomeAct(Unit),
        )
    }

    private fun content(): TrendsContent {
        error?.let { return TrendsContent.Failed(it) }
        val data = loaded ?: return TrendsContent.Loading
        val all = data.history.months
        val first = data.history.firstWithData ?: return TrendsContent.Empty
        val count = when (range) {
            TrendsRange.SixMonths -> ShortRange
            TrendsRange.TwelveMonths -> LongRange
            TrendsRange.All -> (all.size - first).coerceAtLeast(ShortRange)
        }
        val months = all.takeLast(count)
        val withHistory = months.drop((first - (all.size - months.size)).coerceAtLeast(0))
        // The current month is not over, so it would lower the average
        val averaged = withHistory.dropLast(1).ifEmpty { withHistory }
        return TrendsContent.Chart(
            months = months.toImmutableList(),
            selected = months.indexOfFirst { it.month == selected }
                .takeIf { it >= 0 } ?: months.lastIndex,
            averageExpense = averaged.map { it.expense }.average(),
            currency = data.currency,
            hideBalance = data.hideBalance,
            hideIncome = data.hideIncome,
        )
    }

    private class Loaded(
        val history: History,
        val currency: String,
        val hideBalance: Boolean,
        val hideIncome: Boolean,
    )

    private companion object {
        const val ShortRange = 6
        const val LongRange = 12
    }
}
