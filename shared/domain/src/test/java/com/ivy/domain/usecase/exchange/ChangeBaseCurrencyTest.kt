package com.ivy.domain.usecase.exchange

import arrow.core.left
import com.ivy.data.DataObserver
import com.ivy.data.model.ExchangeRate
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.PositiveDouble
import com.ivy.data.repository.CurrencyRepository
import com.ivy.data.repository.ExchangeRatesRepository
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.mockk.coEvery
import io.mockk.coJustRun
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test

class ChangeBaseCurrencyTest {
    private val idr = AssetCode.unsafe("IDR")
    private val usd = AssetCode.unsafe("USD")
    private val eur = AssetCode.unsafe("EUR")
    private val btc = AssetCode.unsafe("BTC")

    private val currencies = mockk<CurrencyRepository> {
        coEvery { getBaseCurrency() } returns idr
        coJustRun { setBaseBaseCurrency(any()) }
    }
    private val rates = mockk<ExchangeRatesRepository>()
    private val sync = mockk<SyncExchangeRatesUseCase> {
        coEvery { sync(any()) } returns "offline".left()
    }
    private val useCase = ChangeBaseCurrency(currencies, rates, sync, DataObserver())

    @Test
    fun `typed rates are recalculated and the way back is kept`() = runTest {
        every { rates.findAll() } returns flowOf(
            listOf(
                rate(idr, usd, 0.5, manual = false),
                rate(idr, eur, 0.25, manual = false),
                rate(idr, btc, 0.125, manual = true),
            )
        )
        val saved = slot<List<ExchangeRate>>()
        coJustRun { rates.saveManyRates(capture(saved)) }

        useCase(usd)

        saved.captured shouldContainExactlyInAnyOrder listOf(
            rate(usd, btc, 0.25, manual = true),
            rate(usd, idr, 2.0, manual = false),
        )
        coVerifyOrder {
            currencies.setBaseBaseCurrency(usd)
            rates.saveManyRates(any())
            sync.sync(usd)
        }
    }

    @Test
    fun `without a rate to the new currency only the code changes`() = runTest {
        every { rates.findAll() } returns flowOf(listOf(rate(idr, btc, 0.125, manual = true)))

        useCase(usd)

        coVerify(exactly = 0) { rates.saveManyRates(any()) }
        coVerify { currencies.setBaseBaseCurrency(usd) }
    }

    private fun rate(base: AssetCode, currency: AssetCode, value: Double, manual: Boolean) =
        ExchangeRate(base, currency, PositiveDouble.unsafe(value), manual)
}
