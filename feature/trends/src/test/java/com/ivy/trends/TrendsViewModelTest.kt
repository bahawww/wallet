package com.ivy.trends

import android.content.Context
import com.ivy.base.legacy.appContext
import com.ivy.data.db.dao.read.ExchangeRatesDao
import com.ivy.data.db.entity.ExchangeRateEntity
import com.ivy.data.model.Transaction
import com.ivy.data.repository.TransactionRepository
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.data.model.Month
import com.ivy.legacy.data.model.TimePeriod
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
import java.util.UUID
import kotlin.time.Duration.Companion.seconds
import kotlinx.collections.immutable.persistentListOf
import org.junit.Before
import org.junit.Test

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
    private lateinit var ivyContext: IvyWalletCtx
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
        // Reads the names of the months from the app context
        ivyContext = IvyWalletCtx()
        ivyContext.updateSelectedPeriodInMemory(month(12))
        viewModel = TrendsViewModel(
            transactionRepository = transactionRepository,
            exchangeRatesDao = exchangeRatesDao,
            accountsAct = accountsAct,
            baseCurrencyAct = baseCurrencyAct,
            startDayOfMonthAct = startDayOfMonthAct,
            shouldHideBalanceAct = shouldHideBalanceAct,
            shouldHideIncomeAct = shouldHideIncomeAct,
            ivyContext = ivyContext,
            timeProvider = time,
            timeConverter = time,
        )
    }

    private fun transactions(vararg transactions: Transaction) {
        coEvery { transactionRepository.findAll() } returns transactions.toList()
    }

    private fun month(value: Int) = TimePeriod(month = Month(value, ""), year = 2026)

    private fun TrendsState.charts() = content.shouldBeInstanceOf<TrendsContent.Charts>()

    @Test
    fun `shows the chosen month and the last six months`() {
        transactions(
            income(bank.id, 500.0, time.at("2026-10-05T10:00")),
            expense(bank.id, 100.0, time.at("2026-10-06T10:00")),
            expense(bank.id, 40.0, time.at("2026-12-06T10:00")),
            expense(savings.id, 999.0, time.at("2026-12-06T10:00")),
        )

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) {
                val charts = state().charts()
                charts.spending.spending.total shouldBe 40.0
                charts.spending.line.size shouldBe 24
                charts.months.months.size shouldBe 6
                charts.months.months[5].expense shouldBe 40.0
                charts.months.months[5].balance shouldBe 360.0
                // October and November: the months with history that are over
                charts.months.averageExpense shouldBe 50.0
                charts.currency shouldBe "USD"
            }
        }
    }

    @Test
    fun `another range comes from what is loaded`() {
        transactions(expense(bank.id, 10.0, time.at("2025-01-06T10:00")))

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().charts() }

            viewModel.onEvent(TrendsEvent.SelectRange(TrendsRange.All))
            eventually(5.seconds) { state().charts().months.months.size shouldBe 24 }

            viewModel.onEvent(TrendsEvent.SelectRange(TrendsRange.TwelveMonths))
            eventually(5.seconds) { state().charts().months.months.size shouldBe 12 }
            coVerify(exactly = 1) { transactionRepository.findAll() }
        }
    }

    @Test
    fun `another period changes the days, and the months go on until now`() {
        transactions(
            expense(bank.id, 10.0, time.at("2026-11-06T10:00")),
            expense(bank.id, 40.0, time.at("2026-12-06T10:00")),
        )

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().charts().spending.spending.total shouldBe 40.0 }
            val months = state().charts().months

            viewModel.onEvent(TrendsEvent.SelectPeriod(month(11)))

            eventually(5.seconds) {
                state().period shouldBe month(11)
                state().charts().spending.spending.total shouldBe 10.0
                state().charts().months shouldBe months
            }
            // The other screens follow it
            ivyContext.selectedPeriod shouldBe month(11)
        }
    }

    @Test
    fun `opens with the period of the other screens`() {
        transactions(expense(bank.id, 10.0, time.at("2026-11-06T10:00")))
        ivyContext.updateSelectedPeriodInMemory(month(11))

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) {
                state().period shouldBe month(11)
                state().charts().spending.spending.total shouldBe 10.0
            }
        }
    }

    @Test
    fun `without transactions there is nothing to show`() {
        // A planned payment that is not paid is no transaction yet
        transactions(expense(bank.id, 10.0, time.at("2026-12-28T10:00"), settled = false))

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().content shouldBe TrendsContent.Empty("USD") }
        }
    }

    @Test
    fun `transactions of accounts that do not count are not an empty app`() {
        transactions(expense(savings.id, 10.0, time.at("2026-12-06T10:00")))

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) {
                state().charts().spending.spending.total shouldBe 0.0
                state().charts().months.averageExpense shouldBe null
            }
        }
    }

    @Test
    fun `amounts of another currency are exchanged`() {
        val euro = bank.copy(currency = "EUR", id = UUID.randomUUID())
        coEvery { accountsAct(Unit) } returns persistentListOf(bank, euro)
        coEvery { exchangeRatesDao.findByBaseCurrencyAndCurrency("USD", "EUR") } returns
            ExchangeRateEntity(baseCurrency = "USD", currency = "EUR", rate = 0.5)
        transactions(
            expense(bank.id, 1.0, time.at("2026-12-06T10:00")),
            expense(euro.id, 10.0, time.at("2026-12-06T10:00")),
        )

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) {
                state().charts().spending.spending.total shouldBe 21.0
                state().charts().months.months.last().expense shouldBe 21.0
            }
        }
    }

    @Test
    fun `hidden amounts are marked`() {
        transactions(expense(bank.id, 10.0, time.at("2026-12-06T10:00")))
        coEvery { shouldHideBalanceAct(Unit) } returns true
        coEvery { shouldHideIncomeAct(Unit) } returns true

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) {
                state().charts().hideBalance shouldBe true
                state().charts().months.income shouldBe null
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

            eventually(5.seconds) { state().charts() }
        }
    }
}
