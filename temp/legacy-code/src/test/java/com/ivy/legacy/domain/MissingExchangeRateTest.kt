package com.ivy.legacy.domain

import com.ivy.base.legacy.Theme
import com.ivy.base.legacy.Transaction
import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeProvider
import com.ivy.base.time.impl.StandardTimeConverter
import com.ivy.data.db.dao.fake.FakeAccountDao
import com.ivy.data.db.dao.fake.FakeSettingsDao
import com.ivy.data.db.dao.read.ExchangeRatesDao
import com.ivy.data.db.entity.AccountEntity
import com.ivy.data.db.entity.ExchangeRateEntity
import com.ivy.data.db.entity.SettingsEntity
import com.ivy.legacy.domain.pure.transaction.LegacyTrnDateDividers
import com.ivy.wallet.domain.data.TransactionHistoryDateDivider
import com.ivy.wallet.domain.deprecated.logic.currency.ExchangeRatesLogic
import com.ivy.wallet.domain.deprecated.logic.currency.sumInBaseCurrency
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

class MissingExchangeRateTest {
    private val usd = AccountEntity(name = "USD", currency = "USD", color = 0)
    private val eur = AccountEntity(name = "EUR", currency = "EUR", color = 0)
    private val idr = AccountEntity(name = "IDR", currency = "IDR", color = 0)
    private val expenses = listOf(expense(usd, 10.0), expense(eur, 8.0), expense(idr, 160_000.0))

    private val accountDao = FakeAccountDao()
    private val settingsDao = FakeSettingsDao()
    private val ratesDao = mockk<ExchangeRatesDao> {
        coEvery { findByBaseCurrencyAndCurrency(any(), any()) } returns null
        coEvery { findByBaseCurrencyAndCurrency("USD", "EUR") } returns ExchangeRateEntity("USD", "EUR", 0.8)
    }
    private val logic = ExchangeRatesLogic(ratesDao)

    @Before
    fun setup() = runBlocking {
        accountDao.saveMany(listOf(usd, eur, idr))
        settingsDao.save(
            SettingsEntity(
                theme = Theme.AUTO,
                currency = "USD",
                bufferAmount = 0.0,
                name = "",
                id = UUID.randomUUID()
            )
        )
    }

    @Test
    fun `an amount without a rate isn't added to a base currency total`() = runTest {
        expenses.sumInBaseCurrency(logic, settingsDao, accountDao) shouldBe (20.0 plusOrMinus 1e-9)
    }

    @Test
    fun `an invalid rate is a missing rate`() = runTest {
        coEvery { ratesDao.findByBaseCurrencyAndCurrency("USD", "IDR") } returns
            ExchangeRateEntity("USD", "IDR", 0.0)

        logic.amountBaseCurrency(160_000.0, amountCurrency = "IDR", baseCurrency = "USD") shouldBe 0.0
    }

    @Test
    fun `the total of a day leaves out an amount without a rate`() = runTest {
        val timeProvider = mockk<TimeProvider> { every { getZoneId() } returns ZoneOffset.UTC }

        val history = with(LegacyTrnDateDividers) {
            expenses.withDateDividers(logic, settingsDao, accountDao, StandardTimeConverter(timeProvider))
        }

        val day = history.filterIsInstance<TransactionHistoryDateDivider>().single()
        day.expenses shouldBe (20.0 plusOrMinus 1e-9)
    }

    @Test
    fun `the suggested amount of a transfer without a rate stays 1 to 1`() = runTest {
        logic.convertAmount(
            baseCurrency = "USD",
            amount = 50.0,
            fromCurrency = "USD",
            toCurrency = "IDR"
        ) shouldBe 50.0
    }

    private fun expense(account: AccountEntity, amount: Double) = Transaction(
        accountId = account.id,
        type = TransactionType.EXPENSE,
        amount = amount.toBigDecimal(),
        dateTime = Instant.EPOCH,
    )
}
