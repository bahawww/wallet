package com.ivy.budgets

import com.ivy.budgets.EnvelopeWidth.Big
import com.ivy.budgets.EnvelopeWidth.Column
import com.ivy.budgets.EnvelopeWidth.Middle
import com.ivy.data.model.IntervalType
import com.ivy.legacy.datamodel.Budget
import com.ivy.ui.R
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.util.UUID

class BudgetRulesTest {
    @Test
    fun `the sizes of the envelopes follow how many there are`() {
        gridRows(1, hasAll = false, hasOtherGroup = false) shouldBe listOf(listOf(Big))
        gridRows(1, hasAll = false, hasOtherGroup = true) shouldBe listOf(listOf(Middle))
        gridRows(2, hasAll = false, hasOtherGroup = false) shouldBe
            listOf(listOf(Middle), listOf(Middle))
        gridRows(3, hasAll = false, hasOtherGroup = false) shouldBe
            listOf(listOf(Middle), listOf(Column, Column))
        gridRows(3, hasAll = true, hasOtherGroup = false) shouldBe
            listOf(listOf(Big), listOf(Column, Column))
        isLooseGrid(4, hasAll = false) shouldBe true
        isLooseGrid(4, hasAll = true) shouldBe false
    }

    @Test
    fun `sorting one group leaves the others in their places`() {
        val budgets = List(4) { budget(order = it.toDouble()) }
        val (first, second, third) = budgets

        val result = reordered(budgets, listOf(third.id, first.id))

        result.map { it.id } shouldBe listOf(third.id, second.id, first.id, budgets.last().id)
        result.map { it.orderId } shouldBe listOf(0.0, 1.0, 2.0, 3.0)
    }

    @Test
    fun `a budget without a name is called after its categories`() {
        autoName(emptyList(), "Semua pengeluaran", "%1\$s +%2\$d") shouldBe "Semua pengeluaran"
        autoName(listOf("Makan", "Belanja"), "Semua", "%1\$s +%2\$d") shouldBe "Makan, Belanja"
        autoName(listOf("Makan", "Belanja", "Hiburan"), "Semua", "%1\$s +%2\$d") shouldBe
            "Makan +2"
    }

    @Test
    fun `per day is rounded down and never below zero`() {
        perDay(220_000.0, daysLeft = 8, currency = "IDR", decimals = 0) shouldBe 27_500.0
        perDay(100.0, daysLeft = 3, currency = "USD", decimals = 2) shouldBe 33.33
        perDay(-5_000.0, daysLeft = 3, currency = "IDR", decimals = 0) shouldBe 0.0
    }

    @Test
    fun `the calculation of a budget shows what was carried on its own`() {
        val result = calculationOf(
            BudgetFixture.budget(com.ivy.ui.testing.kit.KitFixtureStates.AllAndWeekly[1])
        )

        result shouldBe Calculation(
            limit = 1_500_000.0,
            carried = 458_000.0,
            split = 0.0,
            spent = 1_280_000.0,
            left = 678_000.0,
        )
    }

    @Test
    fun `a budget of a deleted category has the icon of a budget`() {
        val mark = markOf(listOf(UUID.randomUUID()), BudgetFixture.categories)

        mark shouldBe BudgetMark(icon = R.drawable.kit_budget, more = 0)
    }

    private fun budget(order: Double): Budget = Budget(
        name = "Food",
        amount = 1.0,
        categoryIdsSerialized = null,
        accountIdsSerialized = null,
        orderId = order,
        period = IntervalType.MONTH,
        rolloverSince = null,
        rolloverBase = 0.0,
        id = UUID.randomUUID(),
    )
}
