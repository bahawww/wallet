package com.ivy.planned.list

import com.ivy.data.model.Category
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.datamodel.PlannedPaymentRule
import java.time.Instant
import java.util.UUID
import javax.annotation.concurrent.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap

@Immutable
data class PlannedPaymentsScreenState(
    val isLoading: Boolean,
    val currency: String,
    val categories: ImmutableList<Category>,
    val accounts: ImmutableList<Account>,
    val oneTimePlannedPayment: ImmutableList<PlannedPaymentRule>,
    val oneTimeIncome: Double,
    val oneTimeExpenses: Double,
    val recurringPlannedPayment: ImmutableList<PlannedPaymentRule>,
    val recurringIncome: Double,
    val recurringExpenses: Double,
    val isOneTimePaymentsExpanded: Boolean,
    val isRecurringPaymentsExpanded: Boolean,
    /** When the first unpaid payment of a rule is due, by the id of the rule */
    val nextDueDates: ImmutableMap<UUID, Instant>
) {
    val hasPayments: Boolean
        get() = oneTimePlannedPayment.isNotEmpty() || recurringPlannedPayment.isNotEmpty()
}
