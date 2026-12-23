package com.ivy.transactions

import android.content.Context
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.Transaction
import com.ivy.base.legacy.appContext
import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.repository.CategoryRepository
import com.ivy.legacy.IvyWalletCtx
import com.ivy.navigation.Navigation
import com.ivy.navigation.TransactionsScreen
import com.ivy.ui.testing.runAsyncTest
import com.ivy.wallet.domain.action.account.AccountsAct
import com.ivy.wallet.domain.action.settings.BaseCurrencyAct
import com.ivy.wallet.domain.action.transaction.LegacyCalcTrnsIncomeExpenseAct
import com.ivy.wallet.domain.action.transaction.LegacyTrnsWithDateDivsAct
import com.ivy.wallet.domain.deprecated.logic.WalletCategoryLogic
import com.ivy.wallet.domain.pure.data.IncomeExpenseTransferPair
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import java.math.BigDecimal
import java.util.UUID
import kotlin.time.Duration.Companion.seconds
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay
import org.junit.Before
import org.junit.Test

class TransactionsViewModelTest {
    private val accountId = UUID.randomUUID()
    private val categoryRepository = mockk<CategoryRepository>()
    private val categoryLogic = mockk<WalletCategoryLogic>()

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
        viewModel = TransactionsViewModel(
            accountRepository = mockk(),
            accountDao = mockk(),
            categoryRepository = categoryRepository,
            ivyContext = IvyWalletCtx(),
            nav = Navigation(),
            accountLogic = mockk(),
            categoryLogic = categoryLogic,
            categoryCreator = mockk(),
            accountCreator = mockk(),
            plannedPaymentsLogic = mockk(),
            sharedPrefs = mockk<SharedPrefs>(relaxed = true),
            accountsAct = accountsAct,
            accTrnsAct = mockk(),
            trnsWithDateDivsAct = withDividersAct,
            baseCurrencyAct = baseCurrencyAct,
            calcAccBalanceAct = mockk(),
            calcAccIncomeExpenseAct = mockk(),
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
        coEvery { categoryLogic.calculateCategoryBalance(any(), any(), any(), any()) } returns 0.0

        viewModel.runAsyncTest { state ->
            viewModel.start(TransactionsScreen(categoryId = slow.id.value))
            delay(100)
            coEvery {
                categoryLogic.calculateCategoryIncome(any(), any(), any<Set<UUID>>())
            } coAnswers {
                delay(10_000)
                0.0
            }
            viewModel.start(TransactionsScreen(categoryId = current.id.value))
            delay(800)

            state().category shouldBe current
        }
    }

    private fun category(name: String) = Category(
        name = NotBlankTrimmedString.unsafe(name),
        color = ColorInt(0),
        icon = null,
        orderNum = 0.0,
        id = CategoryId(UUID.randomUUID()),
    )
}
