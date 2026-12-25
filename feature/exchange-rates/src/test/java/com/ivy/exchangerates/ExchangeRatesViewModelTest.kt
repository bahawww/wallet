package com.ivy.exchangerates

import com.ivy.data.model.ExchangeRate
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.PositiveDouble
import com.ivy.data.repository.CurrencyRepository
import com.ivy.data.repository.ExchangeRatesRepository
import com.ivy.ui.testing.runAsyncTest
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import org.junit.Test

class ExchangeRatesViewModelTest {
    @Test
    fun `an old search does not filter the rates when the screen opens again`() {
        val usd = AssetCode.unsafe("USD")
        val currencyRepository = mockk<CurrencyRepository>()
        coEvery { currencyRepository.getBaseCurrency() } returns usd
        val ratesRepository = mockk<ExchangeRatesRepository>()
        every { ratesRepository.findAll() } returns flowOf(
            listOf(ExchangeRate(usd, AssetCode.unsafe("EUR"), PositiveDouble.unsafe(0.9), false))
        )
        val viewModel = ExchangeRatesViewModel(
            syncExchangeRatesUseCase = mockk(relaxed = true),
            currencyRepo = currencyRepository,
            exchangeRatesRepo = ratesRepository,
            dispatchers = mockk(),
            toaster = mockk(),
        )
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().automatic.size shouldBe 1 }
            viewModel.onEvent(RatesEvent.Search("zzz"))
            eventually(5.seconds) { state().automatic.size shouldBe 0 }
        }

        viewModel.runAsyncTest { state ->
            eventually(3.seconds) { state().automatic.size shouldBe 1 }
        }
    }

    @Test
    fun `no rates are only reported after they were read`() {
        val currencyRepository = mockk<CurrencyRepository>()
        coEvery { currencyRepository.getBaseCurrency() } returns AssetCode.unsafe("USD")
        val rates = MutableSharedFlow<List<ExchangeRate>>()
        val ratesRepository = mockk<ExchangeRatesRepository>()
        every { ratesRepository.findAll() } returns rates
        val viewModel = ExchangeRatesViewModel(
            syncExchangeRatesUseCase = mockk(relaxed = true),
            currencyRepo = currencyRepository,
            exchangeRatesRepo = ratesRepository,
            dispatchers = mockk(),
            toaster = mockk(),
        )

        viewModel.runAsyncTest { state ->
            eventually(3.seconds) { state().baseCurrency shouldBe "USD" }
            state().isLoading shouldBe true

            rates.subscriptionCount.first { it > 0 }
            rates.emit(emptyList())

            eventually(3.seconds) { state().isLoading shouldBe false }
        }
    }
}
