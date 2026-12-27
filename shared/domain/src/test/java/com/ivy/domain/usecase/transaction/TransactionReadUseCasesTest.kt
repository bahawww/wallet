package com.ivy.domain.usecase.transaction

import com.ivy.base.TestDispatchersProvider
import com.ivy.base.model.TransactionType
import com.ivy.data.model.ExchangeRate
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.model.primitive.PositiveDouble
import com.ivy.data.repository.CurrencyRepository
import com.ivy.data.repository.ExchangeRatesRepository
import com.ivy.domain.money.MoneyContextUseCase
import com.ivy.domain.money.TransactionFilter
import com.ivy.domain.usecase.UtcTime
import com.ivy.domain.usecase.WalletWorld
import com.ivy.domain.usecase.account
import com.ivy.domain.usecase.now
import com.ivy.domain.usecase.planned.NextPlannedPayment
import com.ivy.domain.usecase.prefs
import com.ivy.domain.usecase.template.categoryRepository
import com.ivy.domain.usecase.timeProvider
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.math.BigDecimal
import java.time.Instant
import java.time.YearMonth

class TransactionReadUseCasesTest {
    private val world = WalletWorld()
    private val bca = account("BCA", "IDR")
    private val wise = account("Wise", "USD")
    private val yen = account("Japan", "JPY")

    private val moneyContext = MoneyContextUseCase(
        currencyRepository = mockk<CurrencyRepository> {
            coEvery { getBaseCurrency() } returns AssetCode.unsafe("IDR")
        },
        exchangeRatesRepository = mockk<ExchangeRatesRepository> {
            every { findAll() } returns flowOf(
                listOf(
                    ExchangeRate(
                        baseCurrency = AssetCode.unsafe("IDR"),
                        currency = AssetCode.unsafe("USD"),
                        rate = PositiveDouble.unsafe(0.0001),
                        manualOverride = false,
                    )
                )
            )
        },
        categoryRepository = categoryRepository(),
        timeProvider = timeProvider(),
        timeConverter = UtcTime,
    )

    @Test
    fun `the months of a year add up the expenses of all accounts`() = runTest {
        world.add(bca, wise, yen)
        world.openingBalance.setBalance(bca, BigDecimal(-500), NotBlankTrimmedString.unsafe("Awal"))
        world.entry(bca, 100.0, time = Instant.parse("2025-03-02T00:00:00Z"))
        world.entry(bca, 1_000.0)
        world.entry(wise, 2.0)
        // Without a rate it counts as zero
        world.entry(yen, 9.0)
        world.entry(bca, 7.0, TransactionType.INCOME)
        world.entry(bca, 5.0, time = now.plusSeconds(86_400))
        val useCase = MonthlySpendingUseCase(
            transactionRepository = world.transactions,
            moneyContext = moneyContext,
            sharedPrefs = prefs(),
            dispatchers = TestDispatchersProvider,
        )

        val spending = useCase(2026)

        spending.firstYear shouldBe 2025
        spending.months shouldBe mapOf(YearMonth.of(2026, 12) to 21_000.0)
    }

    @Test
    fun `filtered amounts are compared in the base currency`() = runTest {
        world.add(bca, wise)
        world.entry(bca, 100.0)
        val big = world.entry(wise, 2.0)

        val found = FilterTransactions(world.transactions, moneyContext)(
            TransactionFilter(minAmount = BigDecimal(1_000))
        )

        found.map { it.id.value } shouldBe listOf(big.id)
    }

    @Test
    fun `the next bill is the nearest one from today on`() = runTest {
        world.add(bca)
        bill(now.minusSeconds(86_400))
        val next = bill(now.plusSeconds(86_400))
        bill(now.plusSeconds(172_800))
        world.entry(bca, 1.0)
        val useCase = NextPlannedPayment(world.transactions, timeProvider(), UtcTime)

        useCase()?.id?.value shouldBe next
    }

    private suspend fun bill(due: Instant) = world.entry(bca, 1.0)
        .copy(dateTime = null, dueDate = due)
        .also { world.transactionDao.save(it) }
        .id
}
