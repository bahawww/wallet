package com.ivy.piechart.action

import android.content.Context
import com.ivy.base.legacy.Transaction
import com.ivy.base.legacy.appContext
import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.repository.CategoryRepository
import com.ivy.legacy.data.model.FromToTimeRange
import com.ivy.legacy.datamodel.Account
import com.ivy.wallet.domain.action.account.AccountsAct
import com.ivy.wallet.domain.action.category.LegacyCategoryIncomeWithAccountFiltersAct
import com.ivy.wallet.domain.action.exchange.ExchangeAct
import com.ivy.wallet.domain.action.transaction.LegacyCalcTrnsIncomeExpenseAct
import com.ivy.wallet.domain.action.transaction.TrnsWithRangeAndAccFiltersAct
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import java.util.UUID
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

class PieChartActTest {
    private val cash = Account(name = "Cash", currency = "USD", color = 0)
    private val bank = Account(name = "Bank", currency = "USD", color = 0)
    private val savings =
        Account(name = "Savings", currency = "USD", color = 0, includeInBalance = false)
    private val food = Category(
        id = CategoryId(UUID.randomUUID()),
        name = NotBlankTrimmedString.unsafe("Food"),
        color = ColorInt(0),
        icon = null,
        orderNum = 0.0,
    )
    private val transactionsAct = mockk<TrnsWithRangeAndAccFiltersAct>()

    private lateinit var pieChartAct: PieChartAct

    @Before
    fun setup() {
        appContext = mockk<Context>(relaxed = true)
        every { appContext.getString(any()) } returns "text"
        every { appContext.getString(any(), *anyVararg()) } returns "text"
        val accountsAct = mockk<AccountsAct>()
        coEvery { accountsAct(Unit) } returns persistentListOf(cash, bank, savings)
        val categoryRepository = mockk<CategoryRepository>()
        coEvery { categoryRepository.findAll() } returns listOf(food)
        val incomeExpenseAct = LegacyCalcTrnsIncomeExpenseAct(ExchangeAct(mockk()))
        pieChartAct = PieChartAct(
            accountsAct = accountsAct,
            trnsWithRangeAndAccFiltersAct = transactionsAct,
            calcTrnsIncomeExpenseAct = incomeExpenseAct,
            categoryRepository = categoryRepository,
            categoryIncomeWithAccountFiltersAct = LegacyCategoryIncomeWithAccountFiltersAct(incomeExpenseAct),
        )
    }

    @Test
    fun `transfers are in the slices only when they are in the total`() = runTest {
        coEvery { transactionsAct(any()) } returns listOf(expense(30.0, food), transfer(savings, 50.0))

        val without = pieChartAct(input(treatTransferAsIncExp = false)).expenses
        without.total shouldBe 30.0
        without.categories.map { it.amount } shouldBe listOf(30.0)

        val with = pieChartAct(input(treatTransferAsIncExp = true)).expenses
        with.total shouldBe 80.0
        with.categories.map { it.amount } shouldBe listOf(50.0, 30.0)
    }

    @Test
    fun `a transfer between two accounts of a report is its expense and its income`() = runTest {
        val out = transfer(savings, 50.0)
        val between = transfer(bank, 1_000.0)

        val output = pieChartAct(
            input(treatTransferAsIncExp = true)
                .copy(existingTransactions = listOf(expense(30.0, food), out, between))
        )

        output.expenses.total shouldBe 1_080.0
        output.expenses.categories.map { it.amount } shouldBe listOf(1_050.0, 30.0)
        output.expenses.categories.first().associatedTransactions shouldBe listOf(out, between)
        output.income.total shouldBe 1_000.0
        output.income.categories.single().associatedTransactions shouldBe listOf(between)
    }

    @Test
    fun `income and expenses of one category are apart`() = runTest {
        val refund = expense(12.0, food).copy(type = TransactionType.INCOME)
        coEvery { transactionsAct(any()) } returns listOf(expense(30.0, food), refund)

        val output = pieChartAct(input(treatTransferAsIncExp = false))

        output.expenses.categories.map { it.category to it.amount } shouldBe listOf(food to 30.0)
        output.income.categories.map { it.category to it.amount } shouldBe listOf(food to 12.0)
    }

    @Test
    fun `without an account filter the chart is of the accounts in the balance`() = runTest {
        coEvery { transactionsAct(any()) } returns listOf(expense(30.0, food))

        val output = pieChartAct(
            input(treatTransferAsIncExp = false).copy(accountIdFilterList = emptyList())
        )

        output.accountIds shouldBe listOf(cash.id, bank.id)
    }

    @Test
    fun `expenses of a deleted category are in the unspecified slice`() = runTest {
        val deleted = food.copy(id = CategoryId(UUID.randomUUID()))
        coEvery { transactionsAct(any()) } returns
            listOf(expense(30.0, food), expense(20.0, deleted), expense(5.0, category = null))

        val output = pieChartAct(input(treatTransferAsIncExp = false)).expenses

        output.total shouldBe 55.0
        output.categories.map { it.category to it.amount } shouldBe listOf(food to 30.0, null to 25.0)
    }

    private fun input(treatTransferAsIncExp: Boolean) = PieChartAct.Input(
        baseCurrency = "USD",
        range = FromToTimeRange(null, null),
        accountIdFilterList = listOf(cash.id, bank.id),
        treatTransferAsIncExp = treatTransferAsIncExp,
    )

    private fun expense(amount: Double, category: Category?) = Transaction(
        accountId = cash.id,
        type = TransactionType.EXPENSE,
        amount = amount.toBigDecimal(),
        categoryId = category?.id?.value,
    )

    private fun transfer(to: Account, amount: Double) = Transaction(
        accountId = cash.id,
        type = TransactionType.TRANSFER,
        amount = amount.toBigDecimal(),
        toAccountId = to.id,
    )
}
