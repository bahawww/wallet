package com.ivy.transactions

import android.content.Context
import com.ivy.base.TestDispatchersProvider
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.appContext
import com.ivy.base.model.TransactionType
import com.ivy.base.time.impl.DeviceTimeProvider
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.db.dao.read.PlannedPaymentRuleDao
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.ExchangeRate
import com.ivy.data.model.Expense
import com.ivy.data.model.PositiveValue
import com.ivy.data.model.Transaction
import com.ivy.data.model.TransactionId
import com.ivy.data.model.TransactionMetadata
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.ColorInt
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
import com.ivy.domain.usecase.category.CategoryTypesUseCase
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.data.model.AccountData
import com.ivy.legacy.domain.undo.BillsUseCase
import com.ivy.legacy.domain.undo.UndoToken
import com.ivy.legacy.domain.undo.UndoUseCase
import com.ivy.navigation.CategoriesScreen
import com.ivy.navigation.MainScreen
import com.ivy.navigation.Navigation
import com.ivy.navigation.TransactionsScreen
import com.ivy.ui.kit.model.KitPeriod
import com.ivy.ui.testing.runAsyncTest
import com.ivy.wallet.domain.action.global.StartDayOfMonthAct
import com.ivy.wallet.domain.deprecated.logic.WalletAccountLogic
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withTimeout
import org.junit.Before
import org.junit.Test
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlin.time.Duration.Companion.seconds

class TransactionsViewModelTest {
    private val accountRepository = mockk<AccountRepository>()
    private val categoryRepository = mockk<CategoryRepository>()
    private val transactionRepository = mockk<TransactionRepository>()
    private val rates = MutableStateFlow<List<ExchangeRate>>(emptyList())
    private val sharedPrefs = mockk<SharedPrefs>(relaxed = true)
    private val billsUseCase = mockk<BillsUseCase>()
    private val undoUseCase = mockk<UndoUseCase>(relaxed = true)
    private val openingBalance = mockk<OpeningBalanceUseCase>(relaxed = true)
    private val accountLogic = mockk<WalletAccountLogic>(relaxed = true)
    private val dataObserver = DataObserver()
    private val navigation = Navigation()
    private lateinit var ivyContext: IvyWalletCtx
    private lateinit var viewModel: TransactionsViewModel

    private val today = LocalDate.now()
    private val cash = account("Cash")
    private val bank = account("Bank")
    private val yen = account("Yen", currency = "JPY")
    private val food = category("Food")

    @Before
    fun setup() {
        appContext = mockk<Context>(relaxed = true)
        ivyContext = IvyWalletCtx()
        val startDayAct = mockk<StartDayOfMonthAct>()
        coEvery { startDayAct(Unit) } returns 1
        val moneyContext = mockk<MoneyContextUseCase>()
        coEvery { moneyContext() } returns money()
        val categoryTypes = mockk<CategoryTypesUseCase>()
        coEvery { categoryTypes() } returns mapOf(food.id to TransactionType.EXPENSE)
        val ruleDao = mockk<PlannedPaymentRuleDao>()
        coEvery { ruleDao.findAll() } returns emptyList()
        coEvery { categoryRepository.findAll() } returns listOf(food)
        accounts(cash, bank, yen)
        saved(opening(cash, 100), opening(bank, 200))

        viewModel = TransactionsViewModel(
            ivyContext = ivyContext,
            accountRepository = accountRepository,
            categoryRepository = categoryRepository,
            transactionRepository = transactionRepository,
            plannedPaymentRuleDao = ruleDao,
            exchangeRatesRepository = mockk { every { findAll() } returns rates },
            moneyContext = moneyContext,
            categoryTypes = categoryTypes,
            accountOrder = AccountOrder(sharedPrefs),
            monthlySpending = mockk(),
            billsUseCase = billsUseCase,
            undoUseCase = undoUseCase,
            openingBalanceUseCase = openingBalance,
            accountLogic = accountLogic,
            startDayOfMonthAct = startDayAct,
            dataObserver = dataObserver,
            timeProvider = DeviceTimeProvider(),
            features = mockk(relaxed = true),
            sharedPrefs = sharedPrefs,
            dispatchers = TestDispatchersProvider,
            navigation = navigation,
            appScope = CoroutineScope(Dispatchers.Unconfined),
        )
    }

    @Test
    fun `an account opens with the balance of its row`() {
        val euro = account("Euro", currency = "EUR")
        ivyContext.accountsData = listOf(AccountData(euro, balance = 7.0, balanceBaseCurrency = 8.0, 0.0, 0.0))

        val state = viewModel.openingState(screen(euro))

        state.isLoading shouldBe true
        state.account?.account?.name shouldBe "Euro"
        state.account?.account?.currency shouldBe "EUR"
        state.account?.number shouldBe 7.0
        state.account?.converted shouldBe 8.0
        state.account?.label shouldBe BalanceLabel.Foreign
    }

    @Test
    fun `an account that opens from Home has its balance, also before the list of accounts was open`() {
        ivyContext.accountsData = emptyList()

        ivyContext.updateBalances(listOf(AccountData(cash, 9.0, null, 0.0, 0.0)))

        viewModel.openingState(screen(cash)).account?.number shouldBe 9.0
    }

    @Test
    fun `new balances reach the rows of the accounts, and the others stay`() {
        ivyContext.accountsData = listOf(
            AccountData(cash, balance = 7.0, balanceBaseCurrency = null, 1.0, 2.0),
            AccountData(bank, balance = 5.0, balanceBaseCurrency = null, 0.0, 0.0),
        )

        ivyContext.updateBalances(listOf(AccountData(cash, 9.0, 10.0, 0.0, 0.0)))

        ivyContext.accountsData shouldBe listOf(
            AccountData(cash, balance = 9.0, balanceBaseCurrency = 10.0, 1.0, 2.0),
            AccountData(bank, balance = 5.0, balanceBaseCurrency = null, 0.0, 0.0),
        )
    }

    @Test
    fun `an account is new until its first transaction, also in another period`() {
        viewModel.runAsyncTest { state ->
            viewModel.start(screen(cash))
            eventually(5.seconds) { state().isLoading shouldBe false }
            state().account?.hasNoTransactions shouldBe true

            saved(opening(cash, 100), expense(cash, 10, date = today.minusYears(2)))
            viewModel.start(screen(cash))

            eventually(5.seconds) { state().account?.hasNoTransactions shouldBe false }
            state().history shouldBe emptyList()
        }
    }

    @Test
    fun `a category follows the edits of its transactions`() {
        val edited = expense(cash, 10, category = food)
        saved(edited, expense(cash, 10, category = food))
        viewModel.runAsyncTest { state ->
            viewModel.start(TransactionsScreen(categoryId = food.id.value))
            eventually(5.seconds) { state().category?.total shouldBe 20.0 }

            saved(expense(cash, 7, category = food, id = edited.id))
            dataObserver.post(DataWriteEvent.TransactionsChange)

            eventually(5.seconds) { state().category?.total shouldBe 7.0 }
            state().isLoading shouldBe false
        }
    }

    @Test
    fun `the screen of an account or a category deleted meanwhile closes`() {
        navigation.navigateTo(MainScreen)
        navigation.navigateTo(CategoriesScreen)

        viewModel.runAsyncTest {
            listOf(
                TransactionsScreen(categoryId = UUID.randomUUID()),
                TransactionsScreen(accountId = UUID.randomUUID()),
            ).forEach { screen ->
                navigation.navigateTo(screen)
                viewModel.start(screen)
                eventually(5.seconds) { navigation.currentScreen shouldBe CategoriesScreen }
            }
        }
    }

    @Test
    fun `a slow screen does not overwrite the one opened after it`() {
        var calls = 0
        coEvery { categoryRepository.findAll() } coAnswers {
            if (calls++ == 0) delay(400)
            listOf(food)
        }

        viewModel.runAsyncTest { state ->
            viewModel.start(screen(cash))
            delay(100)
            viewModel.start(screen(bank))
            eventually(5.seconds) { state().account?.number shouldBe 200.0 }
            delay(800)

            state().account?.account?.name shouldBe "Bank"
        }
    }

    @Test
    fun `an account opened after another one never shows its data`() {
        saved(opening(cash, 100), expense(cash, 1), opening(bank, 200), expense(bank, 2))
        viewModel.runAsyncTest { state ->
            viewModel.start(screen(cash))
            eventually(5.seconds) { state().account?.number shouldBe 99.0 }

            coEvery { categoryRepository.findAll() } coAnswers {
                delay(StepMillis)
                listOf(food)
            }
            viewModel.start(screen(bank))
            val seen = state.seenUntil { !it.isLoading && it.account?.account?.name == "Bank" }

            seen.none { it.account?.account?.name == "Cash" } shouldBe true
            seen.filter { it.isLoading }.forEach {
                it.account?.number shouldBe null
                it.account?.expense shouldBe 0.0
                it.history shouldBe emptyList()
            }
            seen.last().account?.number shouldBe 198.0
        }
    }

    @Test
    fun `a reload replaces all the content at once`() {
        saved(opening(cash, 100), expense(cash, 1))
        viewModel.runAsyncTest { state ->
            viewModel.start(screen(cash))
            eventually(5.seconds) { state().account?.number shouldBe 99.0 }

            coEvery { categoryRepository.findAll() } coAnswers {
                delay(StepMillis)
                listOf(food)
            }
            saved(opening(cash, 100), expense(cash, 2))
            dataObserver.post(DataWriteEvent.TransactionsChange)
            val seen = state.seenUntil { it.account?.number == 98.0 }

            seen.none { it.isLoading } shouldBe true
            seen.map { it.account?.number to it.account?.expense }.distinct() shouldBe
                listOf(99.0 to 1.0, 98.0 to 2.0)
        }
    }

    @Test
    fun `the period is the one of the whole app`() {
        saved(expense(cash, 4, date = today.minusMonths(2)))
        viewModel.runAsyncTest { state ->
            viewModel.start(screen(cash))
            eventually(5.seconds) { state().isLoading shouldBe false }
            val month = YearMonth.from(today)

            // The second swipe counts from the first one, also before its numbers are there
            viewModel.onEvent(TransactionsEvent.MoveMonth(-1))
            viewModel.onEvent(TransactionsEvent.MoveMonth(-1))

            eventually(5.seconds) { state().account?.expense shouldBe 4.0 }
            state().period shouldBe KitPeriod.Month(month.minusMonths(2))
            ivyContext.selectedPeriod.month?.monthValue shouldBe month.minusMonths(2).monthValue
        }
    }

    @Test
    fun `edit balance records only the difference, and nothing without one`() {
        saved(opening(cash, 8_465_500))
        viewModel.runAsyncTest { state ->
            viewModel.start(screen(cash))
            eventually(5.seconds) { state().isLoading shouldBe false }

            viewModel.onEvent(TransactionsEvent.EditBalance(8_465_500.0, "Adjustment") {})
            var result: WriteResult? = null
            viewModel.onEvent(TransactionsEvent.EditBalance(8_000_000.0, "Adjustment") { result = it })

            eventually(5.seconds) { result shouldBe WriteResult.Done(undo = null) }
            coVerify(exactly = 1) {
                accountLogic.adjustBalance(
                    account = match { it.id == cash.id.value },
                    actualBalance = 465_500.0,
                    newBalance = 0.0,
                    adjustTransactionTitle = "Adjustment",
                    isFiat = any(),
                    trnIsSyncedFlag = any(),
                )
            }
        }
    }

    @Test
    fun `fill balance sets the opening balance`() {
        viewModel.runAsyncTest { state ->
            viewModel.start(screen(cash))
            eventually(5.seconds) { state().isLoading shouldBe false }
            var result: WriteResult? = null

            viewModel.onEvent(TransactionsEvent.FillBalance(500.0, "Opening") { result = it })

            eventually(5.seconds) { result shouldBe WriteResult.Done(undo = null) }
            coVerify {
                openingBalance.setBalance(
                    account = cash,
                    target = 500.0.toBigDecimal(),
                    title = NotBlankTrimmedString.unsafe("Opening"),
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
            viewModel.onEvent(TransactionsEvent.PayBill(id) { result = it })
            eventually(5.seconds) { result.shouldNotBeNull() }

            result.shouldBeInstanceOf<WriteResult.Done>().undo?.invoke {}

            verify { undoUseCase.launch(token, any()) }
        }
    }

    @Test
    fun `a change that fails can be tried again`() {
        val ids = listOf(UUID.randomUUID(), UUID.randomUUID())
        coEvery { billsUseCase.skip(ids) } throws IllegalStateException("No space") andThen UndoToken()
        val results = mutableListOf<WriteResult>()
        viewModel.runAsyncTest {
            viewModel.onEvent(TransactionsEvent.SkipAll(ids) { results += it })
            eventually(5.seconds) { results.size shouldBe 1 }

            results.single().shouldBeInstanceOf<WriteResult.Failed>().retry()

            eventually(5.seconds) { results.size shouldBe 2 }
            results.last().shouldBeInstanceOf<WriteResult.Done>()
        }
    }

    @Test
    fun `the sheet of a bill pays it with its changes, only this time`() {
        val bill = expense(cash, 10, category = food, date = today.plusDays(1), settled = false)
        // Bills are shown once something is recorded
        saved(opening(cash, 100), expense(cash, 1), bill)
        val change = slot<(Transaction) -> Transaction>()
        coEvery { billsUseCase.pay(bill.id.value, capture(change)) } returns UndoToken()

        viewModel.runAsyncTest { state ->
            viewModel.start(screen(cash))
            eventually(5.seconds) { state().isLoading shouldBe false }
            // Tomorrow can be in the next month
            if (today.plusDays(1).month != today.month) {
                viewModel.onEvent(TransactionsEvent.MoveMonth(1))
            }
            eventually(5.seconds) { state().next.map { it.id } shouldBe listOf(bill.id.value) }

            viewModel.onEvent(TransactionsEvent.OpenBill(bill.id.value))
            viewModel.onEvent(TransactionsEvent.SetBillAmount(12.0))
            var hasNoRate = false
            viewModel.onEvent(TransactionsEvent.SetBillAccount(yen.id.value) { hasNoRate = true })
            eventually(5.seconds) { hasNoRate shouldBe true }
            viewModel.onEvent(TransactionsEvent.SetBillAccount(bank.id.value) {})
            viewModel.onEvent(TransactionsEvent.PayOpenBill {})

            eventually(5.seconds) { state().openBill shouldBe null }
            val paid = change.captured(bill) as Expense
            paid.value.amount.value shouldBe 12.0
            paid.account shouldBe bank.id
        }
    }

    @Test
    fun `an opened list of bills stays open on the next account`() {
        viewModel.runAsyncTest { state ->
            viewModel.start(screen(cash))
            eventually(5.seconds) { state().isLoading shouldBe false }

            viewModel.onEvent(TransactionsEvent.ToggleNext)
            viewModel.start(screen(bank))

            eventually(5.seconds) { state().account?.account?.name shouldBe "Bank" }
            state().isNextOpen shouldBe true
        }
    }

    private fun screen(account: Account) = TransactionsScreen(accountId = account.id.value)

    private fun accounts(vararg accounts: Account) {
        coEvery { accountRepository.findAll() } returns accounts.toList()
    }

    private fun saved(vararg transactions: Transaction) {
        coEvery { transactionRepository.findAllWithOpening() } returns transactions.toList()
    }

    private fun money() = MoneyContext(
        today = today,
        base = AssetCode.unsafe("USD"),
        decimals = 2,
        knownCategories = setOf(food.id.value),
        dayOf = { it.atZone(ZoneId.systemDefault()).toLocalDate() },
        // "JPY" has no rate
        toBase = { value ->
            val amount = value.amount.value.toBigDecimal()
            amount.takeIf { value.asset.code == "USD" || value.asset.code == "EUR" }
        },
    )

    private fun account(name: String, currency: String = "USD") = Account(
        id = AccountId(UUID.randomUUID()),
        name = NotBlankTrimmedString.unsafe(name),
        asset = AssetCode.unsafe(currency),
        color = ColorInt(1),
        icon = null,
        includeInBalance = true,
        orderNum = 0.0,
    )

    private fun category(name: String) = Category(
        id = CategoryId(UUID.randomUUID()),
        name = NotBlankTrimmedString.unsafe(name),
        color = ColorInt(1),
        icon = null,
        orderNum = 0.0,
    )

    private fun opening(account: Account, amount: Int): Transaction = checkNotNull(
        openingTransaction(
            account,
            BigDecimal.valueOf(amount.toLong()),
            NotBlankTrimmedString.unsafe("Opening"),
            Instant.EPOCH.plus(1, ChronoUnit.DAYS),
        )
    )

    private fun expense(
        account: Account,
        amount: Int,
        category: Category? = null,
        date: LocalDate = today,
        settled: Boolean = true,
        id: TransactionId = TransactionId(UUID.randomUUID()),
    ) = Expense(
        id = id,
        title = null,
        description = null,
        category = category?.id,
        time = date.atTime(LocalTime.NOON).atZone(ZoneId.systemDefault()).toInstant(),
        settled = settled,
        metadata = TransactionMetadata(recurringRuleId = null, paidForDateTime = null, loanRecordId = null),
        tags = emptyList(),
        value = PositiveValue(PositiveDouble.unsafe(amount.toDouble()), account.asset),
        account = account.id,
    )

    /** Every load takes [StepMillis], so a state between two steps can't be missed. */
    private suspend fun (() -> TransactionsState).seenUntil(
        done: (TransactionsState) -> Boolean
    ): List<TransactionsState> = withTimeout(10.seconds) {
        val seen = mutableListOf(this@seenUntil())
        while (!done(seen.last())) {
            delay(StepMillis / 10)
            seen += this@seenUntil()
        }
        seen
    }

    private companion object {
        const val StepMillis = 60L
    }
}
