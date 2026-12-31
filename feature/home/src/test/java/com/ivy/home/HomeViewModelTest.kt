package com.ivy.home

import android.content.Context
import com.ivy.base.TestDispatchersProvider
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.Theme
import com.ivy.base.legacy.appContext
import com.ivy.base.time.impl.DeviceTimeProvider
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.db.dao.read.PlannedPaymentRuleDao
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.ExchangeRate
import com.ivy.data.model.Expense
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.Transaction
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
import com.ivy.domain.money.MoneyContext
import com.ivy.domain.money.MoneyContextUseCase
import com.ivy.domain.money.openingTransaction
import com.ivy.domain.usecase.account.AccountOrder
import com.ivy.domain.usecase.account.OpeningBalanceUseCase
import com.ivy.domain.usecase.planned.NextPlannedPayment
import com.ivy.home.customerjourney.CustomerJourneyCardsProvider
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.datamodel.Settings
import com.ivy.legacy.domain.action.budget.CurrentBudgets
import com.ivy.legacy.domain.action.budget.CurrentBudgetsAct
import com.ivy.legacy.domain.undo.BillsUseCase
import com.ivy.legacy.domain.undo.UndoToken
import com.ivy.legacy.domain.undo.UndoUseCase
import com.ivy.navigation.Navigation
import com.ivy.ui.kit.model.KitPeriod
import com.ivy.ui.testing.runAsyncTest
import com.ivy.wallet.domain.action.account.AccountsAct
import com.ivy.wallet.domain.action.global.StartDayOfMonthAct
import com.ivy.wallet.domain.action.settings.SettingsAct
import com.ivy.wallet.domain.action.viewmodel.home.ShouldHideBalanceAct
import com.ivy.wallet.domain.action.viewmodel.home.UpdateAccCacheAct
import com.ivy.wallet.domain.action.viewmodel.home.UpdateCategoriesCacheAct
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Before
import org.junit.Test
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.seconds

class HomeViewModelTest {
    private val hideBalanceAct = mockk<ShouldHideBalanceAct>()
    private val accountRepository = mockk<AccountRepository>()
    private val transactionRepository = mockk<TransactionRepository>()
    private val rates = MutableStateFlow<List<ExchangeRate>>(emptyList())
    private val sharedPrefs = mockk<SharedPrefs>(relaxed = true)
    private val nextPlannedPayment = mockk<NextPlannedPayment>()
    private val billsUseCase = mockk<BillsUseCase>()
    private val undoUseCase = mockk<UndoUseCase>(relaxed = true)
    private val openingBalance = mockk<OpeningBalanceUseCase>(relaxed = true)
    private val journey = mockk<CustomerJourneyCardsProvider>(relaxed = true)
    private val dataObserver = DataObserver()
    private lateinit var ivyContext: IvyWalletCtx
    private lateinit var viewModel: HomeViewModel

    private val today = LocalDate.now(ZoneOffset.UTC)
    private val wallet = account(name = "Wallet")
    private val outside = account(name = "Outside of the balance", includeInBalance = false)

    /** "XAU" has no rate. */
    private val euro = account(name = "Euro", currency = "EUR", includeInBalance = false)
    private val gold = account(name = "Gold", currency = "XAU", includeInBalance = false)

    @Before
    fun setup() {
        appContext = mockk<Context>(relaxed = true)
        every { sharedPrefs.flow(any(), any()) } returns emptyFlow()
        ivyContext = IvyWalletCtx()
        coEvery { hideBalanceAct(Unit) } returns false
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
        coEvery { accountRepository.findAll() } returns listOf(wallet, outside, euro, gold)
        coEvery { transactionRepository.countHappenedTransactions() } returns NonNegativeLong.unsafe(1)
        setTransactions()
        val moneyContext = mockk<MoneyContextUseCase>()
        coEvery { moneyContext() } returns money()
        val budgets = mockk<CurrentBudgetsAct>()
        coEvery { budgets() } returns mockk<CurrentBudgets> { every { this@mockk.budgets } returns emptyList() }
        coEvery { nextPlannedPayment() } returns null
        val ruleDao = mockk<PlannedPaymentRuleDao>()
        coEvery { ruleDao.findAll() } returns emptyList()
        coEvery { journey.loadCard() } returns null

        viewModel = HomeViewModel(
            context = mockk(relaxed = true),
            ivyContext = ivyContext,
            accountRepository = accountRepository,
            transactionRepository = transactionRepository,
            categoryRepository = categoryRepository,
            plannedPaymentRuleDao = ruleDao,
            exchangeRatesRepository = mockk { every { findAll() } returns rates },
            moneyContext = moneyContext,
            accountOrder = AccountOrder(sharedPrefs),
            nextPlannedPayment = nextPlannedPayment,
            currentBudgets = budgets,
            monthlySpending = mockk(),
            customerJourneyLogic = journey,
            billsUseCase = billsUseCase,
            undoUseCase = undoUseCase,
            openingBalanceUseCase = openingBalance,
            settingsAct = settingsAct,
            accountsAct = accountsAct,
            updateAccCacheAct = accountCacheAct,
            updateCategoriesCacheAct = categoryCacheAct,
            startDayOfMonthAct = startDayAct,
            shouldHideBalanceAct = hideBalanceAct,
            dataObserver = dataObserver,
            timeProvider = DeviceTimeProvider(),
            features = mockk(relaxed = true),
            sharedPrefs = sharedPrefs,
            dispatchers = TestDispatchersProvider,
            navigation = mockk<Navigation>(relaxed = true),
            appScope = CoroutineScope(Dispatchers.Unconfined),
        )
    }

    @Test
    fun `the balance is calculated again when the exchange rates arrive`() {
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().isLoading shouldBe false }
            delay(300)
            setTransactions(balance = 10.0)

            rates.value = listOf(mockk())

            eventually(5.seconds) { state().total shouldBe 10.0 }
        }
    }

    @Test
    fun `an account change reloads Home`() {
        val added = account(name = "Blu")
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().isLoading shouldBe false }
            coEvery { accountRepository.findAll() } returns listOf(wallet, added, outside, euro, gold)

            dataObserver.post(DataWriteEvent.SaveAccounts(listOf(added)))

            eventually(5.seconds) { state().cards.map { it.name }.toSet() shouldBe setOf("Wallet", "Blu") }
        }
    }

    @Test
    fun `an entry that a widget records is in the balance at once`() {
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().isLoading shouldBe false }
            setTransactions(balance = 10.0)

            dataObserver.post(DataWriteEvent.TransactionsChange)

            eventually(5.seconds) { state().total shouldBe 10.0 }
        }
    }

    @Test
    fun `the eye hides the balance until it is tapped again`() {
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().isLoading shouldBe false }
            state().hideBalance shouldBe false

            viewModel.onEvent(HomeEvent.SetHideBalance(true))

            eventually(5.seconds) { state().hideBalance shouldBe true }
            verify { sharedPrefs.putBoolean(SharedPrefs.HIDE_CURRENT_BALANCE, true) }
        }
    }

    @Test
    fun `hide total and account balance switches are read before the first frame`() {
        every { sharedPrefs.getBoolean(SharedPrefs.HIDE_TOTAL_BALANCE, false) } returns true
        every { sharedPrefs.getBoolean(SharedPrefs.HIDE_ACCOUNT_BALANCES, false) } returns true

        viewModel.runAsyncTest { state ->
            state().hideTotalBalance shouldBe true
            state().hideAccountBalances shouldBe true
            eventually(5.seconds) { state().isLoading shouldBe false }
            state().hideTotalBalance shouldBe true
            state().hideAccountBalances shouldBe true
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
            setTransactions(balance = 10.0)
            coEvery { nextPlannedPayment() } coAnswers {
                delay(500)
                null
            }

            viewModel.onEvent(HomeEvent.SelectNextMonth)
            delay(200)

            state().total shouldBe 0.0
            eventually(5.seconds) { state().total shouldBe 10.0 }
        }
    }

    @Test
    fun `the eye that is tapped during a load keeps the balance hidden`() {
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().isLoading shouldBe false }
            setTransactions(balance = 10.0)
            coEvery { nextPlannedPayment() } coAnswers {
                delay(300)
                null
            }

            viewModel.onEvent(HomeEvent.SelectNextMonth)
            delay(100)
            coEvery { hideBalanceAct(Unit) } returns true
            viewModel.onEvent(HomeEvent.SetHideBalance(true))

            eventually(5.seconds) { state().total shouldBe 10.0 }
            state().hideBalance shouldBe true
        }
    }

    @Test
    fun `slow numbers of an earlier month do not replace the current ones`() {
        val calls = AtomicInteger()
        coEvery { nextPlannedPayment() } coAnswers {
            if (calls.incrementAndGet() == 2) delay(500)
            null
        }
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().isLoading shouldBe false }
            val first = state().period.shouldBeInstanceOf<KitPeriod.Month>().name

            viewModel.onEvent(HomeEvent.SelectNextMonth)
            eventually(5.seconds) { calls.get() shouldBe 2 }
            // The name of a month is never above the numbers of another one
            state().period shouldBe KitPeriod.Month(first)
            viewModel.onEvent(HomeEvent.SelectNextMonth)
            delay(1000)

            // The second tap counts from the first one, also before its numbers are there
            state().period shouldBe KitPeriod.Month(first.plusMonths(2))
        }
    }

    @Test
    fun `the total is of the accounts in it, the spending of all accounts`() {
        setTransactions(
            balance = 100.0,
            others = listOf(expense(wallet, 40.0, today), expense(outside, 1_000.0, today)),
        )
        viewModel.runAsyncTest { state ->
            ivyContext.isHomeReady shouldBe false
            eventually(5.seconds) { state().isLoading shouldBe false }
            ivyContext.isHomeReady shouldBe true

            state().total shouldBe 60.0
            state().spent shouldBe 1_040.0
            state().cards.map { it.name } shouldBe listOf("Wallet")
        }
    }

    @Test
    fun `an account without a balance has only its name and is offered to be filled`() {
        every { sharedPrefs.getString(SharedPrefs.ACCOUNTS_WITHOUT_BALANCE, any()) } returns
            wallet.id.value.toString()
        var result: WriteResult? = null
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().isLoading shouldBe false }
            state().isNewApp shouldBe true
            state().cards.single().balance.shouldBeNull()
            state().accountToFill?.id shouldBe wallet.id.value

            val fill = HomeEvent.FillBalance(wallet.id.value, 500.0, "Saldo awal") { result = it }
            viewModel.onEvent(fill)

            eventually(5.seconds) { result shouldBe WriteResult.Done(undo = null) }
            coVerify {
                openingBalance.setBalance(
                    account = wallet,
                    target = 500.0.toBigDecimal(),
                    title = NotBlankTrimmedString.unsafe("Saldo awal"),
                )
            }
        }
    }

    @Test
    fun `a bill that is paid can be brought back`() {
        val id = UUID.randomUUID()
        val token = UndoToken()
        coEvery { billsUseCase.pay(id, any()) } returns token
        var result: WriteResult? = null
        viewModel.runAsyncTest {
            viewModel.onEvent(HomeEvent.PayOrGetPlanned(id) { result = it })
            eventually(5.seconds) { result.shouldNotBeNull() }

            result.shouldBeInstanceOf<WriteResult.Done>().undo?.invoke {}

            verify { undoUseCase.launch(token, any()) }
        }
    }

    @Test
    fun `a change that fails can be tried again`() {
        val id = UUID.randomUUID()
        coEvery { billsUseCase.skip(listOf(id)) } throws IllegalStateException("disk full")
        var result: WriteResult? = null
        viewModel.runAsyncTest {
            viewModel.onEvent(HomeEvent.SkipPlanned(id) { result = it })
            eventually(5.seconds) { result.shouldNotBeNull() }
            val failed = result.shouldBeInstanceOf<WriteResult.Failed>()
            coEvery { billsUseCase.skip(listOf(id)) } returns UndoToken()

            failed.retry()

            eventually(5.seconds) { result.shouldBeInstanceOf<WriteResult.Done>() }
        }
    }

    @Test
    fun `the changes of the sheet count only for this payment`() {
        val bill = expense(wallet, 50.0, today.minusDays(2), settled = false)
        setTransactions(others = listOf(bill))
        val change = slot<(Transaction) -> Transaction>()
        coEvery { billsUseCase.pay(bill.id.value, capture(change)) } returns UndoToken()
        var noRate = false
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().overdue.size shouldBe 1 }
            viewModel.onEvent(HomeEvent.OpenBill(bill.id.value))
            viewModel.onEvent(HomeEvent.SetBillAmount(60.0))
            // Without a rate the account stays
            viewModel.onEvent(HomeEvent.SetBillAccount(gold.id.value) { noRate = true })
            eventually(5.seconds) { noRate shouldBe true }
            state().openBill?.accountId shouldBe wallet.id.value

            // One euro is two dollars
            viewModel.onEvent(HomeEvent.SetBillAccount(euro.id.value) {})
            eventually(5.seconds) { state().openBill?.bill?.amount shouldBe 30.0 }
            viewModel.onEvent(HomeEvent.SetBillNote("Kas"))
            viewModel.onEvent(HomeEvent.PayOpenBill {})

            eventually(5.seconds) { change.isCaptured shouldBe true }
            val saved = change.captured(bill).shouldBeInstanceOf<Expense>()
            saved.account shouldBe euro.id
            saved.value shouldBe PositiveValue(PositiveDouble.unsafe(30.0), euro.asset)
            saved.description shouldBe NotBlankTrimmedString.unsafe("Kas")
            saved.time shouldBe bill.time
            state().openBill.shouldBeNull()
        }
    }

    @Test
    fun `the tips that are closed are gone without a load`() {
        coEvery { journey.loadCard() } returns CustomerJourneyCardsProvider.PlannedPaymentCard
        every { sharedPrefs.getBoolean(SharedPrefs.INTRO_PICK_PENDING, false) } returns true
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) { state().customerJourneyCard.shouldNotBeNull() }
            coEvery { journey.loadCard() } returns CustomerJourneyCardsProvider.WidgetCard

            viewModel.onEvent(HomeEvent.DismissCustomerJourneyCard(CustomerJourneyCardsProvider.PlannedPaymentCard))
            viewModel.onEvent(HomeEvent.DismissPickSetup)

            eventually(5.seconds) { state().canPickSetup shouldBe false }
            state().customerJourneyCard.shouldBeNull()
            verify { journey.dismissCard(CustomerJourneyCardsProvider.PlannedPaymentCard) }
            verify { sharedPrefs.putBoolean(SharedPrefs.INTRO_PICK_PENDING, false) }
        }
    }

    @Test
    fun `returning to Home keeps loaded state on the first frame and refreshes silently`() {
        setTransactions(balance = 100.0)
        viewModel.runAsyncTest { state ->
            eventually(5.seconds) {
                state().isLoading shouldBe false
                state().total shouldBe 100.0
            }
        }

        // Edited while another screen was open; next visit reloads slowly
        setTransactions(balance = 250.0)
        coEvery { nextPlannedPayment() } coAnswers {
            delay(300)
            null
        }

        viewModel.runAsyncTest { state ->
            state().isLoading shouldBe false
            state().total shouldBe 100.0
            eventually(5.seconds) { state().total shouldBe 250.0 }
            state().isLoading shouldBe false
        }
    }

    private fun money(): MoneyContext = MoneyContext(
        today = today,
        base = AssetCode.unsafe("USD"),
        decimals = 2,
        knownCategories = emptySet(),
        dayOf = { it.atZone(ZoneOffset.UTC).toLocalDate() },
        toBase = { value ->
            val amount = value.amount.value.toBigDecimal()
            when (value.asset.code) {
                "USD" -> amount
                "EUR" -> amount * BigDecimal(2)
                else -> null
            }
        },
    )

    private fun setTransactions(balance: Double = 0.0, others: List<Transaction> = emptyList()) {
        val openings = listOfNotNull(
            openingTransaction(wallet, balance.toBigDecimal(), Title, Instant.EPOCH),
        )
        coEvery { transactionRepository.findAllWithOpening() } returns openings + others
    }

    private fun account(name: String, currency: String = "USD", includeInBalance: Boolean = true) = Account(
        id = AccountId(UUID.randomUUID()),
        name = NotBlankTrimmedString.unsafe(name),
        asset = AssetCode.unsafe(currency),
        color = ColorInt(1),
        icon = null,
        includeInBalance = includeInBalance,
        orderNum = 0.0,
    )

    private fun expense(account: Account, amount: Double, date: LocalDate, settled: Boolean = true) = Expense(
        id = TransactionId(UUID.randomUUID()),
        title = null,
        description = null,
        category = null,
        time = date.atTime(LocalTime.MIN).toInstant(ZoneOffset.UTC),
        settled = settled,
        metadata = TransactionMetadata(recurringRuleId = null, paidForDateTime = null, loanRecordId = null),
        tags = emptyList(),
        value = PositiveValue(PositiveDouble.unsafe(amount), account.asset),
        account = account.id,
    )

    private companion object {
        val Title = NotBlankTrimmedString.unsafe("Opening")
    }
}
