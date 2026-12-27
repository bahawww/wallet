package com.ivy.legacy.domain

import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.appContext
import com.ivy.base.model.TransactionType
import com.ivy.data.db.entity.CategoryEntity
import com.ivy.domain.usecase.category.CategoryTypesUseCase
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.data.model.Month
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.domain.action.category.SortedCategoriesAct
import com.ivy.wallet.domain.data.SortOrder
import io.kotest.matchers.shouldBe
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test

class SortedCategoriesActTest {
    private val fixture = LedgerFixture()

    // The context reads the month names when it is created
    private val ivyContext = run {
        appContext = mockk(relaxed = true)
        IvyWalletCtx()
    }

    private val rent = category("Rent", 0.0)
    private val salary = category("Salary", 1.0, TransactionType.INCOME)
    private val food = category("Food", 2.0)
    private val books = category("Books", 3.0)

    private val act = SortedCategoriesAct(
        categoryRepository = fixture.categoryRepository,
        categoryTypes = CategoryTypesUseCase(fixture.categoryRepository, fixture.transactionDao),
        transactionRepository = fixture.transactionRepository,
        moneyContext = fixture.moneyContext,
        sharedPrefs = fixture.sharedPrefs,
        ivyContext = ivyContext,
        timeProvider = fixture.timeProvider,
        timeConverter = fixture.timeConverter,
    )

    private fun category(name: String, orderNum: Double, type: TransactionType? = null) =
        CategoryEntity(name = name, color = 0, orderNum = orderNum, type = type)

    private suspend fun names(order: SortOrder, type: TransactionType?): List<String> {
        fixture.sharedPrefs.putInt(SharedPrefs.CATEGORY_SORT_ORDER, order.orderNum)
        return act(type).map { it.name.value }
    }

    private suspend fun prepare() {
        fixture.prepare()
        ivyContext.updateSelectedPeriodInMemory(TimePeriod(month = Month.monthsList()[11], year = 2026))
        listOf(rent, salary, food, books).forEach { fixture.categoryDao.save(it) }
        fixture.transactionDao.saveMany(
            listOf(
                fixture.entry(100.0, category = rent),
                fixture.entry(10.0, category = food),
                fixture.entry(10.0, category = food),
                fixture.entry(900.0, category = books, time = "2026-10-20T10:00"),
                fixture.entry(1.0, TransactionType.INCOME, category = salary),
            )
        )
    }

    @Test
    fun `each order sorts by the selected period`() = runTest {
        prepare()
        val expense = TransactionType.EXPENSE

        names(SortOrder.DEFAULT, expense) shouldBe listOf("Rent", "Food", "Books")
        names(SortOrder.ALPHABETICAL, expense) shouldBe listOf("Books", "Food", "Rent")
        names(SortOrder.EXPENSES, expense) shouldBe listOf("Rent", "Food", "Books")
        names(SortOrder.FREQUENT, expense) shouldBe listOf("Food", "Rent", "Books")
    }

    @Test
    fun `without a type the expense categories come first`() = runTest {
        prepare()

        names(SortOrder.DEFAULT, null) shouldBe listOf("Rent", "Food", "Books", "Salary")
        names(SortOrder.DEFAULT, TransactionType.INCOME) shouldBe listOf("Salary")
    }
}
