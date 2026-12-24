package com.ivy.categories

import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.wallet.domain.data.SortOrder
import io.kotest.matchers.shouldBe
import java.util.UUID
import kotlinx.collections.immutable.toImmutableList
import org.junit.Test

class CategoryGroupsTest {
    private val food = data("Food", expenses = 100.0)
    private val salary = data("Salary", income = 500.0)
    private val gifts = data("Gifts")
    private val rent = data("Rent", expenses = 900.0)
    private val friends = data("Friends", expenses = 300.0, income = 1_000.0)
    private val interest = data("Interest", income = 800.0)
    private val pets = data("Pets")

    private val categories = listOf(food, salary, gifts, rent, friends, interest, pets)

    private fun List<CategoryData>.names() = map { it.category.name.value }

    @Test
    fun `every category is in exactly one group`() {
        val groups = groupByUse(categories, SortOrder.DEFAULT)

        groups.expenses.names() shouldBe listOf("Food", "Rent", "Friends")
        groups.income.names() shouldBe listOf("Salary", "Interest")
        groups.unused.names() shouldBe listOf("Gifts", "Pets")
    }

    @Test
    fun `custom and alphabetical orders keep the incoming order`() {
        listOf(SortOrder.DEFAULT, SortOrder.ALPHABETICAL).forEach { sortOrder ->
            val groups = groupByUse(categories.reversed(), sortOrder)

            groups.expenses.names() shouldBe listOf("Friends", "Rent", "Food")
            groups.income.names() shouldBe listOf("Interest", "Salary")
            groups.unused.names() shouldBe listOf("Pets", "Gifts")
        }
    }

    @Test
    fun `amount orders put the biggest shown amount first`() {
        listOf(SortOrder.BALANCE_AMOUNT, SortOrder.EXPENSES).forEach { sortOrder ->
            val groups = groupByUse(categories, sortOrder)

            groups.expenses.names() shouldBe listOf("Rent", "Friends", "Food")
            groups.income.names() shouldBe listOf("Interest", "Salary")
            groups.unused.names() shouldBe listOf("Gifts", "Pets")
        }
    }

    @Test
    fun `the reorder sheet has the order of the screen`() {
        val byBalance = categories.sortedByDescending { it.monthlyBalance }.toImmutableList()

        groupByUse(byBalance, SortOrder.BALANCE_AMOUNT)
            .toReorder(byBalance, SortOrder.BALANCE_AMOUNT)
            .names() shouldBe
            listOf("Rent", "Friends", "Food", "Interest", "Salary", "Gifts", "Pets")
        // The groups keep this order, and other screens use it too
        groupByUse(categories, SortOrder.DEFAULT)
            .toReorder(categories.toImmutableList(), SortOrder.DEFAULT) shouldBe categories
    }

    @Test
    fun `equal amounts keep the incoming order`() {
        val first = data("First", expenses = 10.0)
        val second = data("Second", expenses = 10.0)

        groupByUse(listOf(first, second), SortOrder.EXPENSES).expenses.names() shouldBe
            listOf("First", "Second")
    }

    @Test
    fun `the bar has the order of the expenses list`() {
        SortOrder.values().forEach { sortOrder ->
            val expenses = groupByUse(categories, sortOrder).expenses

            spendingShares(expenses, maxShares = 8).map { it.category } shouldBe expenses
        }
    }

    @Test
    fun `the smaller categories are one part at the end of the bar`() {
        val expenses = listOf(
            data("A", expenses = 5.0),
            data("B", expenses = 50.0),
            data("C", expenses = 10.0),
            data("D", expenses = 40.0),
        )

        val shares = spendingShares(expenses, maxShares = 2)

        shares.map { it.category?.category?.name?.value } shouldBe listOf("B", "D", null)
        shares.map { it.amount } shouldBe listOf(50.0, 40.0, 15.0)
    }

    private fun data(name: String, expenses: Double = 0.0, income: Double = 0.0) = CategoryData(
        category = Category(
            id = CategoryId(UUID.randomUUID()),
            name = NotBlankTrimmedString.unsafe(name),
            color = ColorInt(0),
            icon = null,
            orderNum = 0.0,
        ),
        monthlyBalance = income - expenses,
        monthlyExpenses = expenses,
        monthlyIncome = income,
    )
}
