package com.ivy.transactions

import android.content.Context
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.Transaction
import com.ivy.base.legacy.appContext
import com.ivy.base.model.TransactionType
import com.ivy.data.db.dao.read.AccountDao
import com.ivy.data.db.entity.AccountEntity
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.data.model.AccountData
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.navigation.Navigation
import com.ivy.navigation.TransactionsScreen
import com.ivy.ui.testing.runAsyncTest
import com.ivy.wallet.domain.action.account.AccTrnsAct
import com.ivy.wallet.domain.action.account.AccountsAct
import com.ivy.wallet.domain.action.account.CalcAccBalanceAct
import com.ivy.wallet.domain.action.account.CalcAccIncomeExpenseAct
import com.ivy.wallet.domain.action.settings.BaseCurrencyAct
import com.ivy.wallet.domain.action.transaction.LegacyCalcTrnsIncomeExpenseAct
import com.ivy.wallet.domain.action.transaction.LegacyTrnsWithDateDivsAct
import com.ivy.wallet.domain.deprecated.logic.WalletAccountLogic
import com.ivy.wallet.domain.deprecated.logic.WalletCategoryLogic
import com.ivy.wallet.domain.pure.data.IncomeExpensePair
import com.ivy.wallet.domain.pure.data.IncomeExpenseTransferPair
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import org.junit.Before
import org.junit.Test
import java.math.BigDecimal
import java.util.UUID
import kotlin.time.Duration.Companion.seconds
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout

class TransactionsViewModelTest {
    private val accountId = UUID.randomUUID()
    private val categoryRepository = mockk<CategoryRepository>()
    private val categoryLogic = mockk<WalletCategoryLogic>()
    private val accountRepository = mockk<AccountRepository>()
    private val accountDao = mockk<AccountDao>()
    private val accountLogic = mockk<WalletAccountLogic>()
    private val accTrnsAct = mockk<AccTrnsAct>()
    private val calcAccBalanceAct = mockk<CalcAccBalanceAct>()
    private val calcAccIncomeExpenseAct = mockk<CalcAccIncomeExpenseAct>()

    private lateinit var ivyContext: IvyWalletCtx
    private lateinit var viewModel: TransactionsViewModel

    @Before
    fun setup() {
        appContext = mockk<Context>()
        every { appContext.getString(any(), *anyVararg()) } returns "Account transfers"
        every { appContext.getString(any()) } returns "Account transfers"
        coEvery { categoryRepository.findAll() } returns emptyList()
        val accountsAct = mockk<AccountsAct>()
        coEvery { accountsAct(Unit) } returns persistentListOf()
        val baseCurrencyAct = mockk<BaseCurrencyAct>()
        coEvery { baseCurrencyAct(Unit) } returns "USD"
        val withDividersAct = mockk<LegacyTrnsWithDateDivsAct>()
        coEvery { withDividersAct(any()) } answers {
            firstArg<LegacyTrnsWithDateDivsAct.Input>().transactions
        }
        val incomeExpenseAct = mockk<LegacyCalcTrnsIncomeExpenseAct>()
        coEvery { incomeExpenseAct(any()) } answers {
            val transactions = firstArg<LegacyCalcTrnsIncomeExpenseAct.Input>().transactions
            fun sum(type: TransactionType) = transactions.filter { it.type == type }
                .fold(BigDecimal.ZERO) { sum, it -> sum + it.amount }
            IncomeExpenseTransferPair(
                income = sum(TransactionType.INCOME),
                expense = sum(TransactionType.EXPENSE),
                transferIncome = BigDecimal.ZERO,
                transferExpense = sum(TransactionType.TRANSFER),
            )
        }
        ivyContext = IvyWalletCtx()
        viewModel = TransactionsViewModel(
            context = mockk(),
            accountRepository = accountRepository,
            accountDao = accountDao,
            categoryRepository = categoryRepository,
            ivyContext = ivyContext,
            nav = Navigation(),
            accountLogic = accountLogic,
            categoryLogic = categoryLogic,
            categoryCreator = mockk(),
            accountCreator = mockk(),
            plannedPaymentsLogic = mockk(),
            sharedPrefs = mockk<SharedPrefs>(relaxed = true),
            accountsAct = accountsAct,
            accTrnsAct = accTrnsAct,
            trnsWithDateDivsAct = withDividersAct,
            baseCurrencyAct = baseCurrencyAct,
            calcAccBalanceAct = calcAccBalanceAct,
            calcAccIncomeExpenseAct = calcAccIncomeExpenseAct,
            calcTrnsIncomeExpenseAct = incomeExpenseAct,
            exchangeAct = mockk(),
            transactionRepository = mockk(),
            plannedPaymentRuleWriter = mockk(),
            transactionMapper = mockk(),
            tagRepository = mockk(),
            timeProvider = mockk(relaxed = true),
            timeConverter = mockk(relaxed = true),
            features = mockk(relaxed = true),
        )
    }

    private fun transaction(type: TransactionType, categoryId: UUID? = null) = Transaction(
        accountId = accountId,
        type = type,
        amount = BigDecimal.TEN,
        toAccountId = UUID.randomUUID().takeIf { type == TransactionType.TRANSFER },
        categoryId = categoryId,
    )

    @Test
    fun `unspecified category of a report shows its own expenses`() {
        val expense = transaction(TransactionType.EXPENSE)
        viewModel.runAsyncTest { state ->
            viewModel.start(
                TransactionsScreen(
                    unspecifiedCategory = true,
                    accountIdFilterList = listOf(accountId),
                    transactions = listOf(expense),
                )
            )

            eventually(5.seconds) { state().history shouldBe listOf(expense) }
            state().category shouldBe null
            state().expenses shouldBe 10.0
            state().balance shouldBe -10.0
        }
    }

    @Test
    fun `account transfers with nothing in them open`() {
        viewModel.runAsyncTest { state ->
            viewModel.start(
                TransactionsScreen(
                    categoryId = UUID.randomUUID(),
                    unspecifiedCategory = true,
                    accountIdFilterList = listOf(accountId),
                )
            )

            eventually(5.seconds) {
                state().category?.name?.value shouldBe "Account transfers"
                state().expenses shouldBe 0.0
            }
        }
    }

    @Test
    fun `account transfers count a transfer that has a category`() {
        viewModel.runAsyncTest { state ->
            viewModel.start(
                TransactionsScreen(
                    categoryId = UUID.randomUUID(),
                    unspecifiedCategory = true,
                    accountIdFilterList = listOf(accountId),
                    transactions = listOf(
                        transaction(TransactionType.TRANSFER, categoryId = UUID.randomUUID())
                    ),
                )
            )

            eventually(5.seconds) { state().expenses shouldBe 10.0 }
        }
    }

    @Test
    fun `a slow screen does not overwrite the one opened after it`() {
        val slow = category("Slow")
        val current = category("Current")
        coEvery { categoryRepository.findById(slow.id) } coAnswers {
            delay(400)
            slow
        }
        coEvery { categoryRepository.findById(current.id) } returns current
        emptyCategoryLogic()

        viewModel.runAsyncTest { state ->
            viewModel.start(TransactionsScreen(categoryId = slow.id.value))
            delay(100)
            viewModel.start(TransactionsScreen(categoryId = current.id.value))
            eventually(5.seconds) { state().category shouldBe current }
            delay(800)

            state().category shouldBe current
        }
    }

    @Test
    fun `an account opened after another one never shows its data`() {
        val first = account("First", balance = 100)
        val second = account("Second", balance = 200)

        viewModel.runAsyncTest { state ->
            viewModel.start(TransactionsScreen(accountId = first.value))
            eventually(5.seconds) { state().numbers() shouldBe listOf(100.0, 101.0, 102.0, 103.0) }

            viewModel.start(TransactionsScreen(accountId = second.value))
            val seen = state.seenUntil { it.account?.name == "Second" && !it.isLoading }

            seen.none { it.account?.name == "First" } shouldBe true
            seen.filter { it.isLoading }.forEach {
                it.balance shouldBe null
                it.income shouldBe 0.0
                it.expenses shouldBe 0.0
                it.upcomingIncome shouldBe 0.0
            }
            seen.last().numbers() shouldBe listOf(200.0, 201.0, 202.0, 203.0)
        }
    }

    @Test
    fun `a reload replaces all the content at once`() {
        val id = account("Cash", balance = 100)
        val screen = TransactionsScreen(accountId = id.value)

        viewModel.runAsyncTest { state ->
            viewModel.start(screen)
            eventually(5.seconds) { state().numbers() shouldBe listOf(100.0, 101.0, 102.0, 103.0) }

            account("Cash", balance = 200, id = id)
            val nextYear = TimePeriod(month = ivyContext.selectedPeriod.month, year = 2099)
            viewModel.onEvent(TransactionsEvent.SetPeriod(screen, nextYear))
            val seen = state.seenUntil { it.numbers() == listOf(200.0, 201.0, 202.0, 203.0) }

            seen.none { it.isLoading } shouldBe true
            seen.map { it.period.year to it.numbers() }.distinct() shouldBe listOf(
                ivyContext.selectedPeriod.year to listOf(100.0, 101.0, 102.0, 103.0),
                2099 to listOf(200.0, 201.0, 202.0, 203.0),
            )
        }
    }

    @Test
    fun `an account opens with the balance of its row`() {
        val row = Account(
            id = AccountId(UUID.randomUUID()),
            name = NotBlankTrimmedString.unsafe("Cash"),
            asset = AssetCode.unsafe("EUR"),
            color = ColorInt(0),
            icon = null,
            includeInBalance = true,
            orderNum = 0.0,
        )
        ivyContext.accountsData = listOf(
            AccountData(row, balance = 7.0, balanceBaseCurrency = 8.0, 0.0, 0.0)
        )

        val state = viewModel.openingState(TransactionsScreen(accountId = row.id.value))

        state.isLoading shouldBe true
        state.account?.name shouldBe "Cash"
        state.currency shouldBe "EUR"
        state.balance shouldBe 7.0
        state.balanceBaseCurrency shouldBe 8.0
    }

    private fun TransactionsState.numbers() = listOf(balance, income, expenses, upcomingIncome)

    /** Every step of a load takes [StepMillis], so a state between two steps can't be missed. */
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

    /** An account with [balance] and the next numbers as its income, expenses and upcoming income. */
    private fun account(
        name: String,
        balance: Int,
        id: AccountId = AccountId(UUID.randomUUID())
    ): AccountId {
        val account = Account(
            id = id,
            name = NotBlankTrimmedString.unsafe(name),
            asset = AssetCode.unsafe("USD"),
            color = ColorInt(0),
            icon = null,
            includeInBalance = true,
            orderNum = 0.0,
        )
        coEvery { accountDao.findById(id.value) } returns
            AccountEntity(name = name, currency = "USD", color = 0, id = id.value)
        coEvery { accountRepository.findById(id) } returns account
        coEvery { calcAccBalanceAct(match { it.account.id == id }) } coAnswers {
            delay(StepMillis)
            CalcAccBalanceAct.Output(account, balance.toBigDecimal())
        }
        coEvery { calcAccIncomeExpenseAct(match { it.account.id == id }) } coAnswers {
            delay(StepMillis)
            CalcAccIncomeExpenseAct.Output(
                account,
                IncomeExpensePair(
                    income = (balance + 1).toBigDecimal(),
                    expense = (balance + 2).toBigDecimal()
                )
            )
        }
        coEvery { accTrnsAct(any()) } returns emptyList()
        coEvery { accountLogic.calculateUpcomingIncome(match { it.id == id.value }, any()) } coAnswers {
            delay(StepMillis)
            balance + 3.0
        }
        coEvery { accountLogic.calculateUpcomingExpenses(any(), any()) } returns 0.0
        coEvery { accountLogic.upcoming(any(), any()) } returns emptyList()
        coEvery { accountLogic.calculateOverdueIncome(any(), any()) } returns 0.0
        coEvery { accountLogic.calculateOverdueExpenses(any(), any()) } returns 0.0
        coEvery { accountLogic.overdue(any(), any()) } returns emptyList()
        return id
    }

    private fun emptyCategoryLogic() {
        coEvery { categoryLogic.calculateCategoryBalance(any(), any(), any(), any()) } returns 0.0
        coEvery {
            categoryLogic.calculateCategoryIncome(any(), any(), any<Set<UUID>>())
        } returns 0.0
        coEvery {
            categoryLogic.calculateCategoryExpenses(any(), any(), any<Set<UUID>>())
        } returns 0.0
        coEvery {
            categoryLogic.historyByCategoryAccountWithDateDividers(any(), any(), any(), any())
        } returns emptyList()
        coEvery { categoryLogic.calculateUpcomingIncomeByCategory(any(), any()) } returns 0.0
        coEvery { categoryLogic.calculateUpcomingExpensesByCategory(any(), any()) } returns 0.0
        coEvery { categoryLogic.upcomingByCategoryLegacy(any(), any()) } returns emptyList()
        coEvery { categoryLogic.calculateOverdueIncomeByCategory(any(), any()) } returns 0.0
        coEvery { categoryLogic.calculateOverdueExpensesByCategory(any(), any()) } returns 0.0
        coEvery { categoryLogic.overdueByCategoryLegacy(any(), any()) } returns emptyList()
    }

    private fun category(name: String) = Category(
        name = NotBlankTrimmedString.unsafe(name),
        color = ColorInt(0),
        icon = null,
        orderNum = 0.0,
        id = CategoryId(UUID.randomUUID()),
    )

    private companion object {
        const val StepMillis = 60L
    }
}
