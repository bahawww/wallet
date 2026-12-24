package com.ivy.home

import android.content.Context
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.Theme
import com.ivy.base.legacy.appContext
import com.ivy.base.time.impl.DeviceTimeProvider
import com.ivy.base.time.impl.TestTimeConverter
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.model.ExchangeRate
import com.ivy.data.repository.CategoryRepository
import com.ivy.home.customerjourney.CustomerJourneyCardsProvider
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.datamodel.Settings
import com.ivy.legacy.domain.action.viewmodel.home.ShouldHideIncomeAct
import com.ivy.ui.testing.runAsyncTest
import com.ivy.wallet.domain.action.account.AccountsAct
import com.ivy.wallet.domain.action.global.StartDayOfMonthAct
import com.ivy.wallet.domain.action.settings.CalcBufferDiffAct
import com.ivy.wallet.domain.action.settings.SettingsAct
import com.ivy.wallet.domain.action.transaction.HistoryWithDateDivsAct
import com.ivy.wallet.domain.action.viewmodel.home.OverdueAct
import com.ivy.wallet.domain.action.viewmodel.home.ShouldHideBalanceAct
import com.ivy.wallet.domain.action.viewmodel.home.UpcomingAct
import com.ivy.wallet.domain.action.viewmodel.home.UpdateAccCacheAct
import com.ivy.wallet.domain.action.viewmodel.home.UpdateCategoriesCacheAct
import com.ivy.wallet.domain.action.wallet.CalcIncomeExpenseAct
import com.ivy.wallet.domain.action.wallet.CalcWalletBalanceAct
import com.ivy.wallet.domain.pure.data.IncomeExpensePair
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.math.BigDecimal
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.seconds
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Before
import org.junit.Test

class HomeViewModelTest {
    private val hideBalanceAct = mockk<ShouldHideBalanceAct>()
    private val hideIncomeAct = mockk<ShouldHideIncomeAct>()
    private val incomeExpenseAct = mockk<CalcIncomeExpenseAct>()

    private val balanceAct = mockk<CalcWalletBalanceAct>()
    private val rates = MutableStateFlow<List<ExchangeRate>>(emptyList())
    private val historyAct = mockk<HistoryWithDateDivsAct>()
    private val sharedPrefs = mockk<SharedPrefs>(relaxed = true)
    private lateinit var ivyContext: IvyWalletCtx
    private val dataObserver = DataObserver()

    private lateinit var viewModel: HomeViewModel

    @Before
    fun setup() {
        appContext = mockk<Context>(relaxed = true)
        ivyContext = IvyWalletCtx()
        val zero = IncomeExpensePair.zero()
        coEvery { hideBalanceAct(Unit) } returns true
        coEvery { hideIncomeAct(Unit) } returns true
        coEvery { incomeExpenseAct(any()) } returns zero
        val settingsAct = mockk<SettingsAct>()
        coEvery { settingsAct(Unit) } returns Settings(Theme.AUTO, "USD", BigDecimal.ZERO, "Me")
        val startDayAct = mockk<StartDayOfMonthAct>()
        coEvery { startDayAct(Unit) } returns 1
        val accountsAct = mockk<AccountsAct>()
        coEvery { accountsAct(Unit) } returns persistentListOf()
        val accountCacheAct = mockk<UpdateAccCacheAct>()
        coEvery { accountCacheAct(any()) } returns emptyList()
        val categoryCacheAct = mockk<UpdateCategoriesCacheAct>()
        coEvery { categoryCacheAct(any()) } returns emptyList()
        val categoryRepository = mockk<CategoryRepository>()
        coEvery { categoryRepository.findAll() } returns emptyList()
        coEvery { balanceAct(any()) } returns BigDecimal.ZERO
        val bufferAct = mockk<CalcBufferDiffAct>()
        coEvery { bufferAct(any()) } returns BigDecimal.ZERO
        coEvery { historyAct(any()) } returns persistentListOf()
        val upcomingAct = mockk<UpcomingAct>()
        coEvery { upcomingAct(any()) } returns UpcomingAct.Output(zero, emptyList())
        val overdueAct = mockk<OverdueAct>()
        coEvery { overdueAct(any()) } returns OverdueAct.Output(zero, emptyList())
        val journey = mockk<CustomerJourneyCardsProvider>()
        coEvery { journey.loadCards() } returns emptyList()

        viewModel = HomeViewModel(
            ivyContext = ivyContext,
            nav = mockk(),
            plannedPaymentsLogic = mockk(),
            customerJourneyLogic = journey,
            historyWithDateDivsAct = historyAct,
            calcIncomeExpenseAct = incomeExpenseAct,
            calcWalletBalanceAct = balanceAct,
            settingsAct = settingsAct,
            accountsAct = accountsAct,
            categoryRepository = categoryRepository,
            calcBufferDiffAct = bufferAct,
            upcomingAct = upcomingAct,
            overdueAct = overdueAct,
            hasTrnsAct = mockk(),
            startDayOfMonthAct = startDayAct,
            shouldHideBalanceAct = hideBalanceAct,
            shouldHideIncomeAct = hideIncomeAct,
            updateSettingsAct = mockk(),
            updateAccCacheAct = accountCacheAct,
            updateCategoriesCacheAct = categoryCacheAct,
            syncExchangeRatesUseCase = mockk(),
            exchangeRatesRepository = mockk { every { findAll() } returns rates },
            dataObserver = dataObserver,
            transactionMapper = mockk(),
            timeProvider = DeviceTimeProvider(),
            timeConverter = TestTimeConverter(),
            features = mockk(relaxed = true),
            sharedPrefs = sharedPrefs,
        )
    }

    @Test
    fun `the balance is calculated again when the exchange rates arrive`() {
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().baseData.baseCurrency shouldBe "USD" }
            delay(300)
            coEvery { balanceAct(any()) } returns BigDecimal.TEN

            rates.value = listOf(mockk())

            eventually(5.seconds) { state().balance shouldBe BigDecimal.TEN }
        }
    }

    @Test
    fun `an entry that a widget records is in the balance at once`() {
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().baseData.baseCurrency shouldBe "USD" }
            coEvery { balanceAct(any()) } returns BigDecimal.TEN

            dataObserver.post(DataWriteEvent.TransactionsChange)

            eventually(5.seconds) { state().balance shouldBe BigDecimal.TEN }
        }
    }

    @Test
    fun `the balance stays visible when hiding was turned off during the peek`() {
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) {
                state().hideBalance shouldBe true
                state().hideIncome shouldBe true
            }
            viewModel.onEvent(HomeEvent.HiddenBalanceClick)
            viewModel.onEvent(HomeEvent.HiddenIncomeClick)
            coEvery { hideBalanceAct(Unit) } returns false
            coEvery { hideIncomeAct(Unit) } returns false
            delay(5_500)

            state().hideBalance shouldBe false
            state().hideIncome shouldBe false
        }
    }

    @Test
    fun `the AMOLED switch is loaded with the theme, then stored and applied on change`() {
        every { sharedPrefs.getBoolean(SharedPrefs.AMOLED_DARK_MODE, false) } returns true
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().amoledDark shouldBe true }

            viewModel.onEvent(HomeEvent.SetAmoledDark(false))

            eventually(5.seconds) { state().amoledDark shouldBe false }
            ivyContext.amoledDark shouldBe false
            verify { sharedPrefs.putBoolean(SharedPrefs.AMOLED_DARK_MODE, false) }
        }
    }

    @Test
    fun `a new balance is not shown before the rest of the reload`() {
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().baseData.baseCurrency shouldBe "USD" }
            coEvery { balanceAct(any()) } returns BigDecimal.TEN
            coEvery { historyAct(any()) } coAnswers {
                delay(500)
                persistentListOf()
            }

            viewModel.onEvent(HomeEvent.SelectNextMonth)
            delay(200)

            state().balance shouldBe BigDecimal.ZERO
            eventually(5.seconds) { state().balance shouldBe BigDecimal.TEN }
        }
    }

    @Test
    fun `slow stats of an earlier month do not replace the current ones`() {
        fun stats(income: Int) = IncomeExpensePair(income.toBigDecimal(), BigDecimal.ZERO)
        val calls = AtomicInteger()
        coEvery { incomeExpenseAct(any()) } coAnswers {
            when (val call = calls.incrementAndGet()) {
                2 -> {
                    delay(500)
                    stats(call)
                }

                else -> stats(call)
            }
        }
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().stats shouldBe stats(1) }
            viewModel.onEvent(HomeEvent.SelectNextMonth)
            eventually(5.seconds) { calls.get() shouldBe 2 }
            viewModel.onEvent(HomeEvent.SelectNextMonth)
            delay(1000)

            state().stats shouldBe stats(3)
        }
    }
}
