package com.ivy.wallet.domain.deprecated.logic.model

import com.ivy.data.model.IntervalType

data class CreateBudgetData(
    val name: String,
    val amount: Double,
    val categoryIdsSerialized: String,
    val accountIdsSerialized: String,
    val period: IntervalType,
    val rollover: Boolean,
)
