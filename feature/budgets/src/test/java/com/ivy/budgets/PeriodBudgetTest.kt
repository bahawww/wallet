package com.ivy.budgets

import java.util.UUID
import com.ivy.budgets.model.DisplayBudget
import com.ivy.budgets.model.PeriodBudget
import com.ivy.data.model.IntervalType
import com.ivy.legacy.datamodel.Budget
import org.junit.Assert.assertEquals
import org.junit.Test

class PeriodBudgetTest {
    private fun budget(amount: Double, spent: Double, category: Boolean) = DisplayBudget(
        budget = Budget(
            name = "Budget",
            amount = amount,
            accountIdsSerialized = null,
            categoryIdsSerialized = if (category) UUID.randomUUID().toString() else null,
            orderId = 0.0,
            period = IntervalType.MONTH,
            rolloverSince = null,
            rolloverBase = 0.0,
        ),
        spentAmount = spent,
        limit = amount,
        carried = 0.0,
        dates = null
    )

    @Test
    fun `category budgets add up`() {
        val result = periodBudget(listOf(budget(100.0, 30.0, true), budget(50.0, 70.0, true)))

        assertEquals(PeriodBudget(limit = 150.0, spent = 100.0), result)
    }

    @Test
    fun `the sums have no rounding error`() {
        val result = periodBudget(List(3) { budget(1.1, 1.1, true) })

        assertEquals(PeriodBudget(limit = 3.3, spent = 3.3), result)
    }

    @Test
    fun `a total budget is the limit`() {
        val result = periodBudget(listOf(budget(100.0, 30.0, true), budget(500.0, 90.0, false)))

        assertEquals(PeriodBudget(limit = 500.0, spent = 90.0), result)
    }
}
