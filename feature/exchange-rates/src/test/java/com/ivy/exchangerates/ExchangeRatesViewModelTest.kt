package com.ivy.exchangerates

import arrow.core.Either
import com.ivy.base.legacy.SharedPrefs
import com.ivy.data.model.ExchangeRate
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.PositiveDouble
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CurrencyRepository
import com.ivy.data.repository.ExchangeRatesRepository
import com.ivy.domain.usecase.exchange.SyncExchangeRatesUseCase
import com.ivy.ui.testing.runAsyncTest
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import org.junit.Test

class ExchangeRatesViewModelTest {
    private val idr = AssetCode.unsafe("IDR")
    private val prefs = mockk<SharedPrefs>(relaxed = true) {
        every { getString(any(), any()) } returns null
    }
    private val sync = mockk<SyncExchangeRatesUseCase>(relaxed = true) {
        coEvery { sync(any()) } returns Either.Right(Unit)
    }

    private fun rate(code: String, rate: Double, isOwn: Boolean = false): ExchangeRate =
        ExchangeRate(idr, AssetCode.unsafe(code), PositiveDouble.unsafe(rate), isOwn)

    private fun viewModel(rates: Flow<List<ExchangeRate>>): ExchangeRatesViewModel {
        val currencies = mockk<CurrencyRepository>()
        coEvery { currencies.getBaseCurrency() } returns idr
        val repository = mockk<ExchangeRatesRepository>(relaxed = true)
        every { repository.findAll() } returns rates
        val accounts = mockk<AccountRepository>()
        coEvery { accounts.findAll() } returns emptyList()
        return ExchangeRatesViewModel(sync, currencies, repository, accounts, prefs)
    }

    @Test
    fun `no rates are only reported after they were read`() {
        val rates = MutableSharedFlow<List<ExchangeRate>>()
        coEvery { sync.sync(any()) } returns Either.Left("offline")

        viewModel(rates).runAsyncTest { state ->
            eventually(3.seconds) { state().base shouldBe "IDR" }
            state().status shouldBe RatesStatus.Loading

            rates.subscriptionCount.first { it > 0 }
            rates.emit(emptyList())

            eventually(3.seconds) { state().status shouldBe RatesStatus.Offline }
        }
    }

    @Test
    fun `the first list is written, without the currency of the app`() {
        viewModel(flowOf(listOf(rate("USD", 0.0001)))).runAsyncTest { state ->
            eventually(3.seconds) {
                state().rows.map { it.code } shouldBe listOf("USD", "EUR", "SGD", "JPY", "MYR")
            }
            state().selected shouldBe "USD"
            state().rows.first().price shouldBe 10_000.0
        }

        verify { prefs.putString(SharedPrefs.RATES_LIST, "IDR,USD,EUR,SGD,JPY,MYR") }
    }

    @Test
    fun `deleting an own rate takes it off the list and removes the rate`() {
        val own = rate("JPY", 0.01, isOwn = true)
        every { prefs.getString(SharedPrefs.RATES_LIST, any()) } returns "USD,JPY"
        val model = viewModel(flowOf(listOf(own)))

        model.runAsyncTest { state ->
            eventually(3.seconds) { state().rows.size shouldBe 2 }

            model.onEvent(RatesEvent.Delete("JPY"))

            eventually(3.seconds) { coVerify { sync.removeManualRate(own) } }
        }

        verify { prefs.putString(SharedPrefs.RATES_LIST, "USD") }
    }

    @Test
    fun `an added currency is listed at the bottom and selected`() {
        every { prefs.getString(SharedPrefs.RATES_LIST, any()) } returns "USD,EUR"
        val model = viewModel(flowOf(listOf(rate("GBP", 0.00005))))

        model.runAsyncTest { state ->
            eventually(3.seconds) { state().rows.size shouldBe 2 }

            model.onEvent(RatesEvent.Add("GBP"))

            eventually(3.seconds) { state().rows.map { it.code } shouldBe listOf("USD", "EUR", "GBP") }
            state().selected shouldBe "GBP"
        }
    }
}
