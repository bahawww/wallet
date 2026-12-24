package com.ivy.budgets.model

import androidx.compose.runtime.Immutable
import com.ivy.legacy.data.model.FromToTimeRange
import com.ivy.legacy.datamodel.Budget
import com.ivy.wallet.domain.data.Reorderable

/** The [limit] includes what is [carried] over. [dates] is null when the month of the app says enough. */
@Immutable
data class DisplayBudget(
    val budget: Budget,
    val spentAmount: Double,
    val limit: Double,
    val carried: Double,
    val dates: FromToTimeRange?,
) : Reorderable {
    override fun getItemOrderNum(): Double {
        return budget.orderId
    }

    override fun withNewOrderNum(newOrderNum: Double): Reorderable {
        return this.copy(
            budget = budget.copy(
                orderId = newOrderNum
            )
        )
    }
}
