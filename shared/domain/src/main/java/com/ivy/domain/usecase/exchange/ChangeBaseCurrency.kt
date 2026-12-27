package com.ivy.domain.usecase.exchange

import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.model.ExchangeRate
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.PositiveDouble
import com.ivy.data.repository.CurrencyRepository
import com.ivy.data.repository.ExchangeRatesRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** Changes the main currency. No amount of the user is converted. */
class ChangeBaseCurrency @Inject constructor(
    private val currencyRepository: CurrencyRepository,
    private val exchangeRatesRepository: ExchangeRatesRepository,
    private val syncExchangeRatesUseCase: SyncExchangeRatesUseCase,
    private val dataObserver: DataObserver,
) {
    suspend operator fun invoke(new: AssetCode) {
        val old = currencyRepository.getBaseCurrency()
        if (old == new) return
        val rates = exchangeRatesRepository.findAll().first()
        currencyRepository.setBaseBaseCurrency(new)
        rates.find { it.baseCurrency == old && it.currency == new }?.let { oldToNew ->
            moveRates(rates, old, new, oldToNew.rate.value)
        }
        // Offline the rates of above stay
        syncExchangeRatesUseCase.sync(new)
        dataObserver.post(DataWriteEvent.AllDataChange)
    }

    /**
     * The rates that the user typed stay theirs. The way back to the old currency is an automatic
     * one, so that offline its amounts still count.
     */
    private suspend fun moveRates(
        rates: List<ExchangeRate>,
        old: AssetCode,
        new: AssetCode,
        oldToNew: Double,
    ) {
        val typed = rates
            .filter { it.baseCurrency == old && it.manualOverride && it.currency != new }
            .mapNotNull { rate(new, it.currency, it.rate.value / oldToNew, manual = true) }
        val back = rate(new, old, 1 / oldToNew, manual = false)
        exchangeRatesRepository.saveManyRates(typed + listOfNotNull(back))
    }

    private fun rate(
        base: AssetCode,
        currency: AssetCode,
        value: Double,
        manual: Boolean,
    ): ExchangeRate? = PositiveDouble.from(value).getOrNull()?.let {
        ExchangeRate(baseCurrency = base, currency = currency, rate = it, manualOverride = manual)
    }
}
