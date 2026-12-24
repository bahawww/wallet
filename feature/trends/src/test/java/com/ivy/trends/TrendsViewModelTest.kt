package com.ivy.trends

import android.content.Context
import com.ivy.base.legacy.appContext
import com.ivy.data.db.dao.read.ExchangeRatesDao
import com.ivy.data.model.Transaction
import com.ivy.data.repository.TransactionRepository
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.domain.action.viewmodel.home.ShouldHideIncomeAct
import com.ivy.ui.testing.runAsyncTest
import com.ivy.wallet.domain.action.account.AccountsAct
import com.ivy.wallet.domain.action.global.StartDayOfMonthAct
import com.ivy.wallet.domain.action.settings.BaseCurrencyAct
import com.ivy.wallet.domain.action.viewmodel.home.ShouldHideBalanceAct
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.collections.immutable.persistentListOf
import org.junit.Before
import org.junit.Test
import java.util.UUID
import kotlin.time.Duration.Companion.seconds

class TrendsViewModelTest {
    private val time = FakeTime()
    private val bank = Account(name = "Bank", color = 0, currency = "USD", id = UUID.randomUUID())
    private val savings = Account(
        name = "Savings",
        color = 0,
        currency = "USD",
        includeInBalance = false,
        id = UUID.randomUUID()
    )
    private val transactionRepository = mockk<TransactionRepository>()
    private val accountsAct = mockk<AccountsAct>()
    private val baseCurrencyAct = mockk<BaseCurrencyAct>()
    private val startDayOfMonthAct = mockk<StartDayOfMonthAct>()
    private val shouldHideBalanceAct = mockk<ShouldHideBalanceAct>()
    private val shouldHideIncomeAct = mockk<ShouldHideIncomeAct>()
    private val exchangeRatesDao = mockk<ExchangeRatesDao>()
    private lateinit var viewModel: TrendsViewModel

    @Before
    fun setup() {
        appContext = mockk<Context>(relaxed = true)
        coEvery { accountsAct(Unit) } returns persistentListOf(bank, savings)
        coEvery { baseCurrencyAct(Unit) } returns "USD"
        coEvery { startDayOfMonthAct(Unit) } returns 1
        coEvery { shouldHideBalanceAct(Unit) } returns false
        coEvery { shouldHideIncomeAct(Unit) } returns false
        coEvery { exchangeRatesDao.findByBaseCurrencyAndCurrency(any(), any()) } returns null
        viewModel = TrendsViewModel(
            transactionRepository = transactionRepository,
            exchangeRatesDao = exchangeRatesDao,
            accountsAct = accountsAct,
            baseCurrencyAct = baseCurrencyAct,
            startDayOfMonthAct = startDayOfMonthAct,
            shouldHideBalanceAct = shouldHideBalanceAct,
            shouldHideIncomeAct = shouldHideIncomeAct,
            timeProvider = time,
            timeConverter = time,
        )
    }

    private fun transactions(vararg transactions: Transaction) {
        coEvery { transactionRepository.findAll() } returns transactions.toList()
    }

    private fun TrendsState.chart() = content.shouldBeInstanceOf<TrendsContent.Chart>()

    @Test
    fun `shows six months with the current one selected`() {
        transactions(
            income(bank.id, 500.0, time.at("2026-10-05T10:00")),
            expense(bank.id, 100.0, time.at("2026-10-06T10:00")),
            expense(bank.id, 40.0, time.at("2026-12-06T10:00")),
            expense(savings.id, 999.0, time.at("2026-12-06T10:00")),
        )

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) {
                val chart = state().chart()
                chart.months.size shouldBe 6
                chart.selected shouldBe 5
                chart.months[5].expense shouldBe 40.0
                chart.months[5].balance shouldBe 360.0
                // October and November: the months with history that are over
                chart.averageExpense shouldBe 50.0
            }
        }
    }

    @Test
    fun `there is no average before the first month is over`() {
        transactions(expense(bank.id, 40.0, time.at("2026-12-06T10:00")))

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().chart().averageExpense shouldBe null }
        }
    }

    @Test
    fun `another range and month come from what is loaded`() {
        transactions(expense(bank.id, 10.0, time.at("2025-01-06T10:00")))

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().chart() }

            viewModel.onEvent(TrendsEvent.SelectRange(TrendsRange.All))
            eventually(5.seconds) { state().chart().months.size shouldBe 24 }

            viewModel.onEvent(TrendsEvent.SelectMonth(20))
            eventually(5.seconds) { state().chart().selected shouldBe 20 }

            viewModel.onEvent(TrendsEvent.SelectRange(TrendsRange.TwelveMonths))
            eventually(5.seconds) {
                state().chart().months.size shouldBe 12
                state().chart().selected shouldBe 8
            }

            // The selected month is not one of the six
            viewModel.onEvent(TrendsEvent.SelectMonth(0))
            viewModel.onEvent(TrendsEvent.SelectRange(TrendsRange.SixMonths))
            eventually(5.seconds) { state().chart().selected shouldBe 5 }
            coVerify(exactly = 1) { transactionRepository.findAll() }
        }
    }

    @Test
    fun `a month past the ends is not selected`() {
        transactions(expense(bank.id, 10.0, time.at("2026-12-06T10:00")))

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().chart() }

            viewModel.onEvent(TrendsEvent.SelectMonth(6))
            viewModel.onEvent(TrendsEvent.SelectMonth(-1))

            eventually(5.seconds) { state().chart().selected shouldBe 5 }
        }
    }

    @Test
    fun `without transactions there is nothing to show`() {
        transactions()

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().content shouldBe TrendsContent.Empty }
        }
    }

    @Test
    fun `hidden amounts are marked`() {
        transactions(expense(bank.id, 10.0, time.at("2026-12-06T10:00")))
        coEvery { shouldHideBalanceAct(Unit) } returns true
        coEvery { shouldHideIncomeAct(Unit) } returns true

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) {
                state().chart().hideBalance shouldBe true
                state().chart().hideIncome shouldBe true
            }
        }
    }

    @Test
    fun `a failed load is shown and can be tried again`() {
        coEvery { transactionRepository.findAll() } throws IllegalStateException("Broken database")

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) {
                state().content shouldBe TrendsContent.Failed("Broken database")
            }

            transactions(expense(bank.id, 10.0, time.at("2026-12-06T10:00")))
            viewModel.onEvent(TrendsEvent.Retry)

            eventually(5.seconds) { state().chart() }
        }
    }
}
