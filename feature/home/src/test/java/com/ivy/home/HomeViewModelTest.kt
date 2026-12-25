package com.ivy.home

import android.content.Context
import androidx.compose.ui.graphics.Color
import arrow.core.Some
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.Theme
import com.ivy.base.legacy.appContext
import com.ivy.base.time.impl.DeviceTimeProvider
import com.ivy.base.time.impl.TestTimeConverter
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.ExchangeRate
import com.ivy.data.model.Expense
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.TransactionId
import com.ivy.data.model.TransactionMetadata
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NonNegativeLong
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.model.primitive.PositiveDouble
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.home.customerjourney.CustomerJourneyCardsProvider
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.data.model.AccountData
import com.ivy.legacy.datamodel.Settings
import com.ivy.legacy.domain.deprecated.logic.AccountCreator
import com.ivy.ui.testing.runAsyncTest
import com.ivy.wallet.domain.action.account.AccountsAct
import com.ivy.wallet.domain.action.exchange.ExchangeAct
import com.ivy.wallet.domain.action.global.StartDayOfMonthAct
import com.ivy.wallet.domain.action.settings.SettingsAct
import com.ivy.wallet.domain.action.transaction.HistoryWithDateDivsAct
import com.ivy.wallet.domain.action.viewmodel.account.AccountDataAct
import com.ivy.wallet.domain.action.viewmodel.home.OverdueAct
import com.ivy.wallet.domain.action.viewmodel.home.ShouldHideBalanceAct
import com.ivy.wallet.domain.action.viewmodel.home.UpcomingAct
import com.ivy.wallet.domain.action.viewmodel.home.UpdateAccCacheAct
import com.ivy.wallet.domain.action.viewmodel.home.UpdateCategoriesCacheAct
import com.ivy.wallet.domain.deprecated.logic.model.CreateAccountData
import com.ivy.wallet.domain.pure.data.IncomeExpensePair
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.floats.plusOrMinus
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneOffset
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.seconds
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Before
import org.junit.Test

class HomeViewModelTest {
    private val hideBalanceAct = mockk<ShouldHideBalanceAct>()
    private val accountDataAct = mockk<AccountDataAct>()
    private val accountRepository = mockk<AccountRepository>()
    private val transactionRepository = mockk<TransactionRepository>()
    private val rates = MutableStateFlow<List<ExchangeRate>>(emptyList())
    private val historyAct = mockk<HistoryWithDateDivsAct>()
    private val sharedPrefs = mockk<SharedPrefs>(relaxed = true)
    private val accountCreator = mockk<AccountCreator>()
    private lateinit var ivyContext: IvyWalletCtx
    private val dataObserver = DataObserver()

    private val wallet = account(name = "Wallet")
    private val outside = account(name = "Outside of the balance", includeInBalance = false)

    private lateinit var viewModel: HomeViewModel

    @Before
    fun setup() {
        appContext = mockk<Context>(relaxed = true)
        ivyContext = IvyWalletCtx()
        val zero = IncomeExpensePair.zero()
        coEvery { hideBalanceAct(Unit) } returns true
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
        coEvery { accountRepository.findAll() } returns listOf(wallet, outside)
        coEvery { transactionRepository.countHappenedTransactions() } returns NonNegativeLong.unsafe(1)
        coEvery { transactionRepository.findAllBetween(any(), any()) } returns emptyList()
        setBalance(0.0)
        val exchangeAct = mockk<ExchangeAct>()
        coEvery { exchangeAct(any()) } returns Some(BigDecimal.ONE)
        coEvery { historyAct(any()) } returns persistentListOf()
        val upcomingAct = mockk<UpcomingAct>()
        coEvery { upcomingAct(any()) } returns UpcomingAct.Output(zero, emptyList())
        val overdueAct = mockk<OverdueAct>()
        coEvery { overdueAct(any()) } returns OverdueAct.Output(zero, emptyList())
        val journey = mockk<CustomerJourneyCardsProvider>()
        coEvery { journey.loadCard() } returns null

        viewModel = HomeViewModel(
            ivyContext = ivyContext,
            plannedPaymentsLogic = mockk(),
            customerJourneyLogic = journey,
            historyWithDateDivsAct = historyAct,
            accountDataAct = accountDataAct,
            exchangeAct = exchangeAct,
            settingsAct = settingsAct,
            accountsAct = accountsAct,
            accountRepository = accountRepository,
            transactionRepository = transactionRepository,
            categoryRepository = categoryRepository,
            upcomingAct = upcomingAct,
            overdueAct = overdueAct,
            startDayOfMonthAct = startDayAct,
            shouldHideBalanceAct = hideBalanceAct,
            updateAccCacheAct = accountCacheAct,
            updateCategoriesCacheAct = categoryCacheAct,
            accountCreator = accountCreator,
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
            eventually(5.seconds) { state().isLoading shouldBe false }
            delay(300)
            setBalance(10.0)

            rates.value = listOf(mockk())

            eventually(5.seconds) { state().balance shouldBe 10.0 }
        }
    }

    @Test
    fun `an entry that a widget records is in the balance at once`() {
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().isLoading shouldBe false }
            setBalance(10.0)

            dataObserver.post(DataWriteEvent.TransactionsChange)

            eventually(5.seconds) { state().balance shouldBe 10.0 }
        }
    }

    @Test
    fun `the balance stays visible when hiding was turned off during the peek`() {
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().hideBalance shouldBe true }
            viewModel.onEvent(HomeEvent.HiddenBalanceClick)
            coEvery { hideBalanceAct(Unit) } returns false
            delay(5_500)

            state().hideBalance shouldBe false
        }
    }

    @Test
    fun `the eye hides the balance until it is tapped again`() {
        coEvery { hideBalanceAct(Unit) } returns false
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().isLoading shouldBe false }
            state().hideBalance shouldBe false

            viewModel.onEvent(HomeEvent.SetHideBalance(true))

            eventually(5.seconds) { state().hideBalance shouldBe true }
            verify { sharedPrefs.putBoolean(SharedPrefs.HIDE_CURRENT_BALANCE, true) }
        }
    }

    @Test
    fun `the AMOLED switch is loaded with the theme`() {
        every { sharedPrefs.getBoolean(SharedPrefs.AMOLED_DARK_MODE, false) } returns true
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().isLoading shouldBe false }

            ivyContext.amoledDark shouldBe true
        }
    }

    @Test
    fun `a new balance is not shown before the rest of the reload`() {
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().isLoading shouldBe false }
            setBalance(10.0)
            coEvery { historyAct(any()) } coAnswers {
                delay(500)
                persistentListOf()
            }

            viewModel.onEvent(HomeEvent.SelectNextMonth)
            delay(200)

            state().balance shouldBe 0.0
            eventually(5.seconds) { state().balance shouldBe 10.0 }
        }
    }

    @Test
    fun `the eye that is tapped during a load keeps the balance hidden`() {
        coEvery { hideBalanceAct(Unit) } returns false
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().isLoading shouldBe false }
            setBalance(10.0)
            coEvery { historyAct(any()) } coAnswers {
                delay(300)
                persistentListOf()
            }

            viewModel.onEvent(HomeEvent.SelectNextMonth)
            delay(100)
            coEvery { hideBalanceAct(Unit) } returns true
            viewModel.onEvent(HomeEvent.SetHideBalance(true))

            eventually(5.seconds) { state().balance shouldBe 10.0 }
            state().hideBalance shouldBe true
        }
    }

    @Test
    fun `slow numbers of an earlier month do not replace the current ones`() {
        val calls = AtomicInteger()
        coEvery { accountDataAct(any()) } coAnswers {
            val call = calls.incrementAndGet()
            if (call == 2) delay(500)
            persistentListOf(accountData(call.toDouble()))
        }
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().balance shouldBe 1.0 }
            val first = state().period
            viewModel.onEvent(HomeEvent.SelectNextMonth)
            eventually(5.seconds) { calls.get() shouldBe 2 }
            // The name of a month is never above the numbers of another one
            state().period shouldBe first
            viewModel.onEvent(HomeEvent.SelectNextMonth)
            delay(1000)

            state().balance shouldBe 3.0
            // The second tap counts from the first one, also before its numbers are there
            val shown = YearMonth.of(checkNotNull(first.year), checkNotNull(first.month).monthValue)
            state().period.month?.monthValue shouldBe shown.plusMonths(2).monthValue
        }
    }

    @Test
    fun `the spending compares this month with the average of the last three`() {
        val today = LocalDate.now(ZoneOffset.UTC)
        val thisMonth = today.withDayOfMonth(1)
        coEvery { transactionRepository.findAllBetween(any(), any()) } returns listOf(
            expense(wallet, 100.0, thisMonth.minusMonths(3)),
            expense(wallet, 200.0, thisMonth.minusMonths(2)),
            expense(wallet, 600.0, thisMonth.minusDays(1)),
            expense(wallet, 50.0, thisMonth),
            expense(outside, 1_000.0, thisMonth)
        )
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().isLoading shouldBe false }

            val spending = state().spending.shouldNotBeNull()
            spending.from shouldBe thisMonth
            spending.latest.date shouldBe today
            spending.latest.total shouldBe 50.0
            // 300 is the most that is usual, and the scale ends there
            spending.usualLine.last().height shouldBe 1f
            spending.line.last().height shouldBe (50f / 300f plusOrMinus 0.0001f)
        }
    }

    @Test
    fun `only the accounts in the balance are parts of it`() {
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().isLoading shouldBe false }

            coVerify { accountDataAct(match { it.accounts == listOf(wallet) }) }
        }
    }

    @Test
    fun `a new account is on Home at once`() {
        val data = CreateAccountData(
            name = "Bank",
            currency = "USD",
            color = Color.Black,
            icon = null,
            balance = 10.0,
            includeBalance = true
        )
        coEvery { accountCreator.createAccount(data, any()) } coAnswers {
            setBalance(10.0)
            secondArg<suspend () -> Unit>()()
        }
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().isLoading shouldBe false }

            viewModel.onEvent(HomeEvent.CreateAccount(data))

            eventually(5.seconds) { state().balance shouldBe 10.0 }
        }
    }

    private fun setBalance(amount: Double) {
        coEvery { accountDataAct(any()) } returns persistentListOf(accountData(amount))
    }

    private fun accountData(balance: Double) = AccountData(
        account = wallet,
        balance = balance,
        balanceBaseCurrency = null,
        monthlyExpenses = 0.0,
        monthlyIncome = 0.0
    )

    private fun account(name: String, includeInBalance: Boolean = true) = Account(
        id = AccountId(UUID.randomUUID()),
        name = NotBlankTrimmedString.unsafe(name),
        asset = AssetCode.unsafe("USD"),
        color = ColorInt(1),
        icon = null,
        includeInBalance = includeInBalance,
        orderNum = 0.0
    )

    private fun expense(account: Account, amount: Double, date: LocalDate) = Expense(
        id = TransactionId(UUID.randomUUID()),
        title = null,
        description = null,
        category = null,
        time = date.atTime(LocalTime.NOON).toInstant(ZoneOffset.UTC),
        settled = true,
        metadata = TransactionMetadata(
            recurringRuleId = null,
            paidForDateTime = null,
            loanId = null,
            loanRecordId = null
        ),
        tags = emptyList(),
        value = PositiveValue(PositiveDouble.unsafe(amount), account.asset),
        account = account.id
    )
}
