package com.ivy.trends

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.lifecycle.viewModelScope
import arrow.core.toOption
import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.db.dao.read.ExchangeRatesDao
import com.ivy.data.repository.TransactionRepository
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.data.model.TimePeriod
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
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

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
    private val ivyContext: IvyWalletCtx,
    private val timeProvider: TimeProvider,
    private val timeConverter: TimeConverter,
) : ComposeViewModel<TrendsState, TrendsEvent>() {

    /** The content for every range, so that another range is there at once. */
    private var content by mutableStateOf<Map<TrendsRange, TrendsContent>>(emptyMap())
    private var range by mutableStateOf(TrendsRange.SixMonths)

    // Home and the other pages of the analysis have the same one
    private var period by mutableStateOf(ivyContext.selectedPeriod)
    private var loadJob: Job? = null

    @Composable
    override fun uiState(): TrendsState {
        LaunchedEffect(Unit) { load() }
        return TrendsState(
            period = period,
            range = range,
            content = content[range] ?: TrendsContent.Loading
        )
    }

    override fun onEvent(event: TrendsEvent) {
        when (event) {
            is TrendsEvent.SelectRange -> range = event.range
            is TrendsEvent.SelectPeriod -> {
                ivyContext.updateSelectedPeriodInMemory(event.period)
                load()
            }

            TrendsEvent.Retry -> {
                content = emptyMap()
                load()
            }
        }
    }

    @Suppress("TooGenericExceptionCaught")
    private fun load() {
        loadJob?.cancel()
        val newPeriod = ivyContext.selectedPeriod
        loadJob = viewModelScope.launch {
            val loaded = try {
                withContext(Dispatchers.Default) { read(newPeriod) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.e(e, "Loading the trends failed")
                everyRange(TrendsContent.Failed(e.localizedMessage ?: e.javaClass.simpleName))
            }
            // Together, so that a month is never above the numbers of another one
            Snapshot.withMutableSnapshot {
                period = newPeriod
                content = loaded
            }
        }
    }

    private suspend fun read(period: TimePeriod): Map<TrendsRange, TrendsContent> {
        val baseCurrency = baseCurrencyAct(Unit)
        val transactions = transactionRepository.findAll()
        if (transactions.none { it.settled }) return everyRange(TrendsContent.Empty(baseCurrency))

        val currencyOfAccount = accountsAct(Unit)
            .filter { it.includeInBalance }
            .associate { it.id to (it.currency ?: baseCurrency) }
        val rates = currencyOfAccount.values.distinct().associateWith {
            exchangeRatesDao.findByBaseCurrencyAndCurrency(baseCurrency, it)?.toLegacyDomain()
        }
        val calculator = TrendsCalculator(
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
        val spending = calculator.spending(transactions, period).toChart()
        val history = calculator.history(transactions)
        val hideBalance = shouldHideBalanceAct(Unit)
        val hideIncome = shouldHideIncomeAct(Unit)
        return TrendsRange.entries.associateWith { range ->
            TrendsContent.Charts(
                spending = spending,
                months = history.toChart(range, hideIncome),
                currency = baseCurrency,
                hideBalance = hideBalance,
            )
        }
    }

    private fun everyRange(content: TrendsContent) = TrendsRange.entries.associateWith { content }
}
