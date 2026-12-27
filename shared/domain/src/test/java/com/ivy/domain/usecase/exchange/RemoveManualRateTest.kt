package com.ivy.domain.usecase.exchange

import arrow.core.Either
import arrow.core.left
import arrow.core.right
import com.ivy.base.TestDispatchersProvider
import com.ivy.data.db.dao.read.ExchangeRatesDao
import com.ivy.data.db.dao.write.WriteExchangeRatesDao
import com.ivy.data.db.entity.ExchangeRateEntity
import com.ivy.data.model.ExchangeRate
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.PositiveDouble
import com.ivy.data.remote.RemoteExchangeRatesDataSource
import com.ivy.data.remote.responses.ExchangeRatesResponse
import com.ivy.data.repository.ExchangeRatesRepository
import com.ivy.data.repository.mapper.ExchangeRateMapper
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test

class RemoveManualRateTest {
    private val dao = InMemoryRatesDao()
    private val synced = ExchangeRatesResponse(date = "", rates = mapOf("eur" to 1.0, "usd" to 1.25))

    @Test
    fun `offline, a removed manual rate stays usable as an automatic one`() = runTest {
        removeManualRate("USD", "EUR", fetched = "offline".left())

        dao.rates shouldBe listOf(ExchangeRateEntity("USD", "EUR", 0.5, manualOverride = false))
    }

    @Test
    fun `online, the synced rate replaces a removed manual rate`() = runTest {
        removeManualRate("USD", "EUR", fetched = synced.right())

        dao.findByBaseCurrencyAndCurrency("USD", "EUR") shouldBe
            ExchangeRateEntity("USD", "EUR", 0.8, manualOverride = false)
    }

    @Test
    fun `a rate that the sync does not provide is deleted`() = runTest {
        removeManualRate("USD", "GOLD", fetched = synced.right())

        dao.findByBaseCurrencyAndCurrency("USD", "GOLD") shouldBe null
    }

    @Test
    fun `a rate of a base currency that the sync does not know is deleted`() = runTest {
        removeManualRate("GOLD", "USD", fetched = synced.right())

        dao.rates shouldBe emptyList()
    }

    private suspend fun removeManualRate(
        base: String,
        currency: String,
        fetched: Either<String, ExchangeRatesResponse>,
    ) {
        dao.save(ExchangeRateEntity(base, currency, 0.5, manualOverride = true))
        val remote = mockk<RemoteExchangeRatesDataSource>()
        coEvery { remote.fetchEurExchangeRates() } returns fetched
        val repository = ExchangeRatesRepository(
            mapper = ExchangeRateMapper(),
            exchangeRatesDao = dao,
            writeExchangeRatesDao = dao,
            remoteExchangeRatesDataSource = remote,
            dispatchers = TestDispatchersProvider,
            sharedPrefs = mockk(relaxed = true),
        )
        SyncExchangeRatesUseCase(repository).removeManualRate(
            ExchangeRate(
                baseCurrency = AssetCode.unsafe(base),
                currency = AssetCode.unsafe(currency),
                rate = PositiveDouble.unsafe(0.5),
                manualOverride = true,
            )
        )
    }

    private class InMemoryRatesDao : ExchangeRatesDao, WriteExchangeRatesDao {
        var rates = emptyList<ExchangeRateEntity>()
            private set

        override fun findAll(): Flow<List<ExchangeRateEntity>> = flowOf(rates)

        override suspend fun findAllManuallyOverridden(): List<ExchangeRateEntity> =
            rates.filter { it.manualOverride }

        override suspend fun findByBaseCurrencyAndCurrency(
            baseCurrency: String,
            currency: String
        ): ExchangeRateEntity? = rates.find { it.baseCurrency == baseCurrency && it.currency == currency }

        override suspend fun save(value: ExchangeRateEntity) {
            rates = rates.filterNot {
                it.baseCurrency == value.baseCurrency && it.currency == value.currency
            } + value
        }

        override suspend fun saveMany(value: List<ExchangeRateEntity>) {
            value.forEach { save(it) }
        }

        override suspend fun deleteAutomaticRate(baseCurrency: String, currency: String) {
            rates = rates.filterNot {
                it.baseCurrency == baseCurrency && it.currency == currency && !it.manualOverride
            }
        }

        override suspend fun deleteAll() {
            rates = emptyList()
        }
    }
}
