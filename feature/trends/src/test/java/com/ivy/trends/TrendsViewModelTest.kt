package com.ivy.trends

import android.content.Context
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.appContext
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.model.Transaction
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.domain.money.InsightFilter
import com.ivy.domain.money.MoneyContextUseCase
import com.ivy.domain.usecase.insight.InsightFilterStore
import com.ivy.domain.usecase.transaction.MonthlySpending
import com.ivy.domain.usecase.transaction.MonthlySpendingUseCase
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.data.model.Month
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.ui.kit.model.KitPeriod
import com.ivy.ui.testing.kit.KitClock
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFixtureDomain
import com.ivy.ui.testing.runAsyncTest
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import java.time.YearMonth
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Before
import org.junit.Test

class TrendsViewModelTest {
    private val transactionRepository = mockk<TransactionRepository>()
    private val accountRepository = mockk<AccountRepository>()
    private val moneyContext = mockk<MoneyContextUseCase>()
    private val sharedPrefs = mockk<SharedPrefs>()
    private val monthlySpending = mockk<MonthlySpendingUseCase>()
    private val filter = MutableStateFlow(InsightFilter())
    private val insightFilter = mockk<InsightFilterStore> { every { filter } returns this@TrendsViewModelTest.filter }
    private val writes = MutableSharedFlow<DataWriteEvent>()
    private val dataObserver = mockk<DataObserver> { every { writeEvents } returns writes }
    private lateinit var ivyContext: IvyWalletCtx
    private lateinit var viewModel: TrendsViewModel

    @Before
    fun setup() {
        appContext = mockk<Context>(relaxed = true)
        coEvery { moneyContext() } returns kitMoneyContext()
        coEvery { accountRepository.findAll() } returns KitFixtureDomain.accounts()
        every { sharedPrefs.getString(SharedPrefs.ACCOUNTS_WITHOUT_BALANCE, any()) } returns ""
        every { sharedPrefs.getInt(SharedPrefs.START_DATE_OF_MONTH, any()) } returns 1
        transactions(KitFixtureDomain.transactions(KitFixture.All))
        // Reads the names of the months from the app context
        ivyContext = IvyWalletCtx()
        ivyContext.updateSelectedPeriodInMemory(month(12))
        viewModel = TrendsViewModel(
            source = TrendsSource(transactionRepository, accountRepository, moneyContext, sharedPrefs),
            monthlySpendingUseCase = monthlySpending,
            insightFilter = insightFilter,
            dataObserver = dataObserver,
            ivyContext = ivyContext,
            timeProvider = KitClock,
        )
    }

    private fun transactions(transactions: List<Transaction>) {
        coEvery { transactionRepository.findAllWithOpening() } returns transactions
    }

    private fun month(value: Int) = TimePeriod(month = Month(value, ""), year = 2026)

    private fun TrendsState.trends() = content.shouldBeInstanceOf<TrendsContent.Shown>().trends

    @Test
    fun `shows the chosen month, per day, over six months`() {
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) {
                state().trends().days.total shouldBe 4_260_000.0
                state().sheet shouldBe TrendsSheet.PerDay
                state().range shouldBe TrendsRange.SixMonths
                state().period shouldBe KitPeriod.Month(YearMonth.of(2026, 12))
            }
        }
    }

    @Test
    fun `another range and another sheet come from what is loaded`() {
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().trends() }

            viewModel.onEvent(TrendsEvent.NextRange)
            viewModel.onEvent(TrendsEvent.SelectSheet(TrendsSheet.Balance))
            eventually(5.seconds) {
                state().range shouldBe TrendsRange.TwelveMonths
                state().sheet shouldBe TrendsSheet.Balance
            }

            viewModel.onEvent(TrendsEvent.NextRange)
            viewModel.onEvent(TrendsEvent.NextRange)
            eventually(5.seconds) { state().range shouldBe TrendsRange.SixMonths }
            coVerify(exactly = 1) { transactionRepository.findAllWithOpening() }
        }
    }

    @Test
    fun `another period is read and the other pages follow it`() {
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().trends() }

            viewModel.onEvent(TrendsEvent.SelectPeriod(KitPeriod.Month(YearMonth.of(2026, 11))))

            eventually(5.seconds) {
                state().period shouldBe KitPeriod.Month(YearMonth.of(2026, 11))
                state().trends().days.total shouldBe 4_750_000.0
            }
            ivyContext.selectedPeriod.month?.monthValue shouldBe 11
        }
    }

    @Test
    fun `opens with the period of the other screens`() {
        ivyContext.updateSelectedPeriodInMemory(month(11))

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().trends().days.total shouldBe 4_750_000.0 }
        }
    }

    @Test
    fun `a pocket of home asks for its sheet once`() {
        ivyContext.trendSheet = 1

        viewModel.open()

        ivyContext.trendSheet shouldBe null
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().sheet shouldBe TrendsSheet.Spending }
            viewModel.open()
            eventually(5.seconds) { state().sheet shouldBe TrendsSheet.Spending }
        }
    }

    @Test
    fun `without a transaction nothing is recorded`() {
        transactions(emptyList())

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().trends().isRecorded shouldBe false }
        }
    }

    @Test
    fun `a new filter and a written transaction are read in place`() {
        val bank = KitFixtureDomain.accountId("bca")

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().trends().days.total shouldBe 4_260_000.0 }

            filter.value = InsightFilter(accounts = setOf(bank))
            eventually(5.seconds) {
                state().trends().months.last().balance shouldBe 8_465_500.0
            }

            transactions(emptyList())
            writes.emit(DataWriteEvent.AllDataChange)
            eventually(5.seconds) { state().trends().isRecorded shouldBe false }
        }
    }

    @Test
    fun `the years of the period sheet`() {
        coEvery { monthlySpending(2025) } returns
            MonthlySpending(firstYear = 2025, months = mapOf(YearMonth.of(2025, 10) to 5_400_000.0))

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().trends() }

            viewModel.onEvent(TrendsEvent.LoadSpending(2025))

            eventually(5.seconds) {
                state().firstYear shouldBe 2025
                state().monthlySpending[YearMonth.of(2025, 10)] shouldBe 5_400_000.0
            }
        }
    }

    @Test
    fun `a failed load is shown and can be tried again`() {
        coEvery { transactionRepository.findAllWithOpening() } throws IllegalStateException("Broken database")

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) {
                state().content shouldBe TrendsContent.Failed(isOutOfMemory = false)
            }

            transactions(KitFixtureDomain.transactions(KitFixture.All))
            viewModel.onEvent(TrendsEvent.Retry)

            eventually(5.seconds) { state().trends() }
        }
    }

    @Test
    fun `a full memory is told apart`() {
        coEvery { transactionRepository.findAllWithOpening() } throws OutOfMemoryError()

        viewModel.runAsyncTest { state ->
            eventually(5.seconds) {
                state().content shouldBe TrendsContent.Failed(isOutOfMemory = true)
            }
        }
    }

    @Test
    fun `the lines are drawn once`() {
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().isDrawn shouldBe false }

            viewModel.onEvent(TrendsEvent.Drawn)

            eventually(5.seconds) { state().isDrawn shouldBe true }
        }
    }
}
