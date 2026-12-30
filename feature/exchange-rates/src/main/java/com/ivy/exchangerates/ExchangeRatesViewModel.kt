package com.ivy.exchangerates

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.ivy.base.legacy.SharedPrefs
import com.ivy.data.model.ExchangeRate
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.PositiveDouble
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CurrencyRepository
import com.ivy.data.repository.ExchangeRatesRepository
import com.ivy.domain.usecase.exchange.SyncExchangeRatesUseCase
import com.ivy.ui.ComposeViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Stable
@HiltViewModel
class ExchangeRatesViewModel @Inject constructor(
    private val syncExchangeRatesUseCase: SyncExchangeRatesUseCase,
    private val currencyRepo: CurrencyRepository,
    private val exchangeRatesRepo: ExchangeRatesRepository,
    private val accountRepo: AccountRepository,
    private val sharedPrefs: SharedPrefs,
) : ComposeViewModel<RatesState, RatesEvent>() {
    private var base by mutableStateOf<AssetCode?>(null)
    private var rates by mutableStateOf<List<ExchangeRate>?>(null)
    private var accountCodes by mutableStateOf(emptyList<String>())
    private var listed by mutableStateOf(emptyList<String>())
    private var selected by mutableStateOf<String?>(null)
    private var date by mutableStateOf<LocalDate?>(null)
    private var hasFailed by mutableStateOf(false)
    private var isSyncing by mutableStateOf(true)
    private var loadJob: Job? = null
    private var syncJob: Job? = null

    @Composable
    override fun uiState(): RatesState {
        LaunchedEffect(Unit) { refresh() }
        LaunchedEffect(Unit) { exchangeRatesRepo.findAll().collect { rates = it } }
        return state()
    }

    private fun refresh() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch { load() }
    }

    private suspend fun load() {
        val currency = currencyRepo.getBaseCurrency()
        accountCodes = accountRepo.findAll().map { it.asset.code }
        listed = storedList()
        selected = sharedPrefs.getString(SharedPrefs.RATES_SELECTED, null)
        date = storedDate()
        base = currency
        sync()
    }

    private fun storedList(): List<String> {
        val stored = sharedPrefs.getString(SharedPrefs.RATES_LIST, "").orEmpty().split(",").filter { it.isNotBlank() }
        if (stored.isNotEmpty()) return stored
        sharedPrefs.putString(SharedPrefs.RATES_LIST, FirstList.joinToString(","))
        return FirstList
    }

    private fun storedDate(): LocalDate? = sharedPrefs.getString(SharedPrefs.RATES_DATE, null)
        ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    private fun sync() {
        val currency = base ?: return
        syncJob?.cancel()
        isSyncing = true
        syncJob = viewModelScope.launch {
            hasFailed = syncExchangeRatesUseCase.sync(currency).isLeft()
            date = storedDate()
            isSyncing = false
        }
    }

    private fun state(): RatesState {
        val currency = base
        val own = rates?.filter { it.baseCurrency == currency }.orEmpty()
        val byCode = own.associateBy { it.currency.code }
        val shown = shownCodes(own)
        return RatesState(
            base = currency?.code.orEmpty(),
            status = when {
                currency == null || rates == null || own.isEmpty() && isSyncing -> RatesStatus.Loading
                own.isEmpty() && hasFailed -> RatesStatus.Offline
                else -> RatesStatus.Ready
            },
            rows = shown.map { code ->
                val rate = byCode[code]
                RateUi(
                    code = code,
                    price = rate?.let { 1 / it.rate.value },
                    isOwn = rate?.manualOverride == true,
                    canDelete = code !in accountCodes && shown.size > 1,
                )
            }.toImmutableList(),
            selected = selected.takeIf { it in shown }
                ?: shown.firstOrNull { it != Rupiah }
                ?: shown.firstOrNull(),
            date = date,
            known = byCode.keys.toImmutableSet(),
        )
    }

    /** The list, then the currencies of accounts and of own rates that aren't in it. */
    private fun shownCodes(own: List<ExchangeRate>): List<String> =
        (listed + accountCodes + own.filter { it.manualOverride }.map { it.currency.code })
            .distinct()
            .filter { it != base?.code }

    override fun onEvent(event: RatesEvent) {
        when (event) {
            is RatesEvent.Select -> select(event.code)
            is RatesEvent.Add -> add(event.code)
            is RatesEvent.SetRate -> setRate(event.code, event.price)
            is RatesEvent.UseAutomatic -> viewModelScope.launch { removeOwnRate(event.code) }
            is RatesEvent.Delete -> delete(event.code)
            RatesEvent.Retry -> sync()
        }
    }

    private fun select(code: String) {
        selected = code
        sharedPrefs.putString(SharedPrefs.RATES_SELECTED, code)
    }

    private fun add(code: String) {
        val shown = shownCodes(rates?.filter { it.baseCurrency == base }.orEmpty())
        // At the bottom: what only stands there because of an account is listed before it
        if (code !in shown) saveList((listed + shown).distinct().filter { it != code } + code)
        select(code)
    }

    private fun delete(code: String) {
        val shown = shownCodes(rates?.filter { it.baseCurrency == base }.orEmpty())
        // An empty list would be filled with the first one again
        saveList((listed - code).ifEmpty { shown - code })
        viewModelScope.launch { removeOwnRate(code) }
    }

    private fun saveList(codes: List<String>) {
        listed = codes
        sharedPrefs.putString(SharedPrefs.RATES_LIST, codes.joinToString(","))
    }

    private fun setRate(code: String, price: Double) {
        val currency = base
        val asset = AssetCode.from(code).getOrNull()
        val rate = PositiveDouble.from(1 / price).getOrNull()
        if (currency != null && asset != null && rate != null) {
            viewModelScope.launch {
                exchangeRatesRepo.save(ExchangeRate(currency, asset, rate, manualOverride = true))
            }
        }
    }

    private suspend fun removeOwnRate(code: String) {
        val rate = rates?.firstOrNull { it.baseCurrency == base && it.currency.code == code && it.manualOverride }
        if (rate != null) syncExchangeRatesUseCase.removeManualRate(rate)
    }

    private companion object {
        const val Rupiah = "IDR"
        val FirstList = listOf(Rupiah, "USD", "EUR", "SGD", "JPY", "MYR")
    }
}
