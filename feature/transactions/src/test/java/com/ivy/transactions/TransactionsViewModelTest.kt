package com.ivy.transactions

import android.content.Context
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.Transaction
import com.ivy.base.legacy.appContext
import com.ivy.base.model.TransactionType
import com.ivy.base.time.impl.DeviceTimeProvider
import com.ivy.base.time.impl.TestTimeConverter
import com.ivy.data.db.dao.fake.FakeSavingsGoalDao
import com.ivy.data.db.dao.fake.FakeTransactionTemplateDao
import com.ivy.data.db.dao.read.AccountDao
import com.ivy.data.db.entity.AccountEntity
import com.ivy.data.db.entity.SavingsGoalEntity
import com.ivy.data.db.entity.TransactionTemplateEntity
import com.ivy.data.model.Account
import com.ivy.data.model.AccountId
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.TagId
import com.ivy.data.model.TransactionId
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.TagRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.data.repository.mapper.TransactionMapper
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.data.model.AccountData
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.datamodel.temp.toDomain
import com.ivy.navigation.CategoriesScreen
import com.ivy.navigation.MainScreen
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
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import java.math.BigDecimal
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlin.time.Duration.Companion.seconds
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import org.junit.Before
import org.junit.Test

class TransactionsViewModelTest {
    private val accountId = UUID.randomUUID()
    private val categoryRepository = mockk<CategoryRepository>()
    private val categoryLogic = mockk<WalletCategoryLogic>()
    private val accountRepository = mockk<AccountRepository>()
    private val accountDao = mockk<AccountDao>()
    private val transactionRepository = mockk<TransactionRepository>()
    private val tagRepository = mockk<TagRepository>()
    private val savingsGoalDao = FakeSavingsGoalDao()
    private val templateDao = FakeTransactionTemplateDao()
    private val transactionMapper = TransactionMapper(accountRepository)
    private val accountLogic = mockk<WalletAccountLogic>()
    private val accTrnsAct = mockk<AccTrnsAct>()
    private val calcAccBalanceAct = mockk<CalcAccBalanceAct>()
    private val calcAccIncomeExpenseAct = mockk<CalcAccIncomeExpenseAct>()

    private val navigation = Navigation()

    private lateinit var ivyContext: IvyWalletCtx
    private lateinit var viewModel: TransactionsViewModel

    @Before
    fun setup() {
        appContext = mockk<Context>()
        every { appContext.getString(any(), *anyVararg()) } returns "Account transfers"
        every { appContext.getString(any()) } returns "Account transfers"
        coEvery { categoryRepository.findAll() } returns emptyList()
        coEvery { tagRepository.findByIds(any<List<TagId>>()) } returns emptyList()
        coEvery { accountRepository.findById(any()) } returns domainAccount(AccountId(accountId))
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
            nav = navigation,
            accountLogic = accountLogic,
            categoryLogic = categoryLogic,
            categoryCreator = mockk(),
            accountCreator = mockk(),
            plannedPaymentsLogic = mockk(relaxed = true),
            sharedPrefs = mockk<SharedPrefs>(relaxed = true),
            accountsAct = accountsAct,
            accTrnsAct = accTrnsAct,
            trnsWithDateDivsAct = withDividersAct,
            baseCurrencyAct = baseCurrencyAct,
            calcAccBalanceAct = calcAccBalanceAct,
            calcAccIncomeExpenseAct = calcAccIncomeExpenseAct,
            calcTrnsIncomeExpenseAct = incomeExpenseAct,
            exchangeAct = mockk(),
            transactionRepository = transactionRepository,
            plannedPaymentRuleWriter = mockk(relaxed = true),
            savingsGoalWriter = savingsGoalDao,
            transactionTemplateWriter = templateDao,
            transactionMapper = transactionMapper,
            tagRepository = tagRepository,
            timeProvider = DeviceTimeProvider(),
            timeConverter = TestTimeConverter(),
            features = mockk(relaxed = true),
        )
    }

    private fun transaction(
        type: TransactionType,
        categoryId: UUID? = null,
        account: UUID = accountId,
    ) = Transaction(
        accountId = account,
        type = type,
        amount = BigDecimal.TEN,
        toAccountId = UUID.randomUUID().takeIf { type == TransactionType.TRANSFER },
        categoryId = categoryId,
        dateTime = Instant.now(),
    )

    private suspend fun saved(vararg transactions: Transaction) {
        val domain = transactions.map { checkNotNull(it.toDomain(transactionMapper)) }
        coEvery { transactionRepository.findByIds(any()) } answers {
            val ids = firstArg<List<TransactionId>>()
            domain.filter { it.id in ids }
        }
        coEvery { transactionRepository.findAllBetween(any(), any()) } returns domain
    }

    private fun TransactionsState.shownIds() =
        history.filterIsInstance<Transaction>().map { it.id }

    @Test
    fun `unspecified category of a report shows its own expenses`() {
        val expense = transaction(TransactionType.EXPENSE)
        viewModel.runAsyncTest { state ->
            saved(expense)
            viewModel.start(
                TransactionsScreen(
                    unspecifiedCategory = true,
                    accountIdFilterList = listOf(accountId),
                    transactions = listOf(expense),
                )
            )

            eventually(5.seconds) { state().shownIds() shouldBe listOf(expense.id) }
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
        val transfer = transaction(TransactionType.TRANSFER, categoryId = UUID.randomUUID())
        viewModel.runAsyncTest { state ->
            saved(transfer)
            viewModel.start(
                TransactionsScreen(
                    categoryId = UUID.randomUUID(),
                    unspecifiedCategory = true,
                    accountIdFilterList = listOf(accountId),
                    transactions = listOf(transfer),
                )
            )

            eventually(5.seconds) { state().expenses shouldBe 10.0 }
        }
    }

    @Test
    fun `a category of a report follows the edits of its transactions`() {
        val category = category("Food")
        coEvery { categoryRepository.findById(category.id) } returns category
        emptyCategoryLogic()
        val edited = transaction(TransactionType.EXPENSE, category.id.value)
        val deleted = transaction(TransactionType.EXPENSE, category.id.value)
        val screen = TransactionsScreen(
            categoryId = category.id.value,
            transactions = listOf(edited, deleted),
        )

        viewModel.runAsyncTest { state ->
            saved(edited, deleted)
            viewModel.start(screen)
            eventually(5.seconds) { state().expenses shouldBe 20.0 }

            saved(edited.copy(amount = 7.toBigDecimal()))
            viewModel.start(screen)

            eventually(5.seconds) { state().expenses shouldBe 7.0 }
            state().shownIds() shouldBe listOf(edited.id)

            saved()
            viewModel.start(screen)

            eventually(5.seconds) { state().expenses shouldBe 0.0 }
            state().shownIds() shouldBe emptyList()
        }
    }

    @Test
    fun `unspecified of one account has its transactions, also of a deleted category`() {
        val category = category("Food")
        coEvery { categoryRepository.findAll() } returns listOf(category)
        val noCategory = transaction(TransactionType.EXPENSE)
        val deletedCategory = transaction(TransactionType.EXPENSE, categoryId = UUID.randomUUID())
        val otherCategory = transaction(TransactionType.EXPENSE, category.id.value)
        val otherAccount = transaction(TransactionType.EXPENSE, account = UUID.randomUUID())
        coEvery { transactionRepository.findAllDueToBetween(any(), any()) } returns emptyList()

        viewModel.runAsyncTest { state ->
            saved(noCategory, deletedCategory, otherCategory, otherAccount)
            viewModel.start(
                TransactionsScreen(
                    unspecifiedCategory = true,
                    accountIdFilterList = listOf(accountId),
                )
            )

            eventually(5.seconds) {
                state().shownIds() shouldBe listOf(noCategory.id, deletedCategory.id)
            }
            state().expenses shouldBe 20.0
            state().balance shouldBe -20.0
        }
    }

    @Test
    fun `a category of one account has only the due payments of that account`() {
        val category = category("Rent")
        coEvery { categoryRepository.findById(category.id) } returns category
        emptyCategoryLogic()
        fun overdue(account: UUID) =
            transaction(TransactionType.EXPENSE, category.id.value, account)
                .copy(dateTime = null, dueDate = Instant.now().minus(3, ChronoUnit.DAYS))
        val own = overdue(accountId)
        coEvery { categoryLogic.overdueByCategoryLegacy(any(), any()) } returns
            listOf(own, overdue(UUID.randomUUID()))

        viewModel.runAsyncTest { state ->
            viewModel.start(
                TransactionsScreen(
                    categoryId = category.id.value,
                    accountIdFilterList = listOf(accountId),
                )
            )

            eventually(5.seconds) { state().overdue shouldBe listOf(own) }
            state().overdueExpenses shouldBe 10.0
        }
    }

    @Test
    fun `a slice of a chart opens with only its type and accounts`() {
        val category = category("Food")
        coEvery { categoryRepository.findById(category.id) } returns category
        emptyCategoryLogic()
        val expense = transaction(TransactionType.EXPENSE, category.id.value)
        coEvery { categoryLogic.historyByCategory(any(), any(), any(), any()) } returns listOf(
            expense,
            transaction(TransactionType.INCOME, category.id.value),
            transaction(TransactionType.EXPENSE, category.id.value, account = UUID.randomUUID()),
        )

        viewModel.runAsyncTest { state ->
            viewModel.start(
                TransactionsScreen(
                    categoryId = category.id.value,
                    transactionType = TransactionType.EXPENSE,
                    accountIdFilterList = listOf(accountId),
                )
            )

            eventually(5.seconds) { state().shownIds() shouldBe listOf(expense.id) }
            state().expenses shouldBe 10.0
            state().income shouldBe 0.0
        }
    }

    @Test
    fun `transfers in an income chart are not expenses too`() {
        val transfer = transaction(TransactionType.TRANSFER)
        viewModel.runAsyncTest { state ->
            saved(transfer)
            viewModel.start(
                TransactionsScreen(
                    categoryId = UUID.randomUUID(),
                    unspecifiedCategory = true,
                    transactionType = TransactionType.INCOME,
                    accountIdFilterList = listOf(accountId),
                    transactions = listOf(transfer),
                )
            )

            eventually(5.seconds) { state().shownIds() shouldBe listOf(transfer.id) }
            state().expenses shouldBe 0.0
        }
    }

    @Test
    fun `an account is new until its first transaction, also in another period`() {
        val id = account("Cash", balance = 0)
        val screen = TransactionsScreen(accountId = id.value)

        viewModel.runAsyncTest { state ->
            viewModel.start(screen)
            eventually(5.seconds) { state().isLoading shouldBe false }
            state().isNewAccount shouldBe true

            // The period begins after 1970, and the time of all transactions does not
            val old = checkNotNull(
                transaction(TransactionType.EXPENSE, account = id.value).toDomain(transactionMapper)
            )
            coEvery { accTrnsAct(match { it.range.from < Instant.EPOCH }) } returns listOf(old)
            viewModel.start(screen)

            eventually(5.seconds) { state().isNewAccount shouldBe false }
            state().history shouldBe emptyList()
        }
    }

    @Test
    fun `the screen of an account or a category deleted meanwhile closes`() {
        coEvery { categoryRepository.findById(any()) } returns null
        coEvery { accountDao.findById(any()) } returns null
        navigation.navigateTo(MainScreen)
        navigation.navigateTo(CategoriesScreen)

        viewModel.runAsyncTest {
            listOf(
                TransactionsScreen(categoryId = UUID.randomUUID()),
                TransactionsScreen(accountId = accountId),
            ).forEach { screen ->
                navigation.navigateTo(screen)
                viewModel.start(screen)
                eventually(5.seconds) { navigation.currentScreen shouldBe CategoriesScreen }
            }
        }
    }

    @Test
    fun `a delete goes back only from its own screen`() {
        coEvery { categoryRepository.deleteById(any()) } coAnswers { delay(300) }
        val screen = TransactionsScreen(categoryId = UUID.randomUUID())
        navigation.navigateTo(MainScreen)
        navigation.navigateTo(CategoriesScreen)
        navigation.navigateTo(screen)

        viewModel.runAsyncTest {
            viewModel.onEvent(TransactionsEvent.Delete(screen))
            eventually(5.seconds) { navigation.currentScreen shouldBe CategoriesScreen }

            navigation.navigateTo(screen)
            viewModel.onEvent(TransactionsEvent.Delete(screen))
            delay(100)
            navigation.back()
            delay(600)

            navigation.currentScreen shouldBe CategoriesScreen
        }
    }

    @Test
    fun `deleting an account deletes its savings goal and its templates`() {
        coEvery { transactionRepository.deleteAllByAccountId(any()) } just runs
        coEvery { accountRepository.deleteById(any()) } just runs
        val goal = SavingsGoalEntity(name = "Laptop", amount = 12_000_000.0, accountId = accountId)
        val otherGoal = goal.copy(name = "Holiday", accountId = UUID.randomUUID())
        val otherTemplate = TransactionTemplateEntity(
            type = TransactionType.EXPENSE,
            amount = 18_000.0,
            accountId = UUID.randomUUID(),
            id = UUID.randomUUID(),
        )
        val templates = listOf(
            otherTemplate,
            otherTemplate.copy(accountId = accountId, id = UUID.randomUUID()),
            otherTemplate.copy(toAccountId = accountId, id = UUID.randomUUID()),
        )
        val screen = TransactionsScreen(accountId = accountId)
        navigation.navigateTo(MainScreen)
        navigation.navigateTo(screen)

        viewModel.runAsyncTest {
            savingsGoalDao.saveMany(listOf(goal, otherGoal))
            templateDao.saveMany(templates)
            viewModel.onEvent(TransactionsEvent.Delete(screen))

            eventually(5.seconds) { navigation.currentScreen shouldBe MainScreen }
            savingsGoalDao.findAll() shouldBe listOf(otherGoal)
            templateDao.findAll() shouldBe listOf(otherTemplate)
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

    @Test
    fun `new balances reach the rows of the accounts, and the others stay`() {
        val (cash, bank) = List(2) { domainAccount(AccountId(UUID.randomUUID())) }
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
    fun `an account that opens from Home has its balance, also before the list of accounts was open`() {
        val cash = domainAccount(AccountId(UUID.randomUUID()))
        ivyContext.accountsData = emptyList()

        ivyContext.updateBalances(listOf(AccountData(cash, 9.0, null, 0.0, 0.0)))

        viewModel.openingState(TransactionsScreen(accountId = cash.id.value)).balance shouldBe 9.0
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

    private fun domainAccount(id: AccountId, name: String = "Cash") = Account(
        id = id,
        name = NotBlankTrimmedString.unsafe(name),
        asset = AssetCode.unsafe("USD"),
        color = ColorInt(0),
        icon = null,
        includeInBalance = true,
        orderNum = 0.0,
    )

    /** An account with [balance] and the next numbers as its income, expenses and upcoming income. */
    private fun account(
        name: String,
        balance: Int,
        id: AccountId = AccountId(UUID.randomUUID())
    ): AccountId {
        val account = domainAccount(id, name)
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
        coEvery { categoryLogic.upcomingByCategoryLegacy(any(), any()) } returns emptyList()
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
