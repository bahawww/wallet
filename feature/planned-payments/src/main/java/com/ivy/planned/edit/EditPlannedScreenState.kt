package com.ivy.planned.edit

import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.data.model.IntervalType
import com.ivy.legacy.datamodel.Account
import java.time.LocalDateTime
import javax.annotation.concurrent.Immutable
import kotlinx.collections.immutable.ImmutableList

@Immutable
data class EditPlannedScreenState(
    val isLoading: Boolean,
    val currency: String,
    val baseCurrency: String,
    val transactionType: TransactionType,
    val startDate: LocalDateTime?,
    val intervalN: Int?,
    val intervalType: IntervalType?,
    val oneTime: Boolean,
    val title: String?,
    val description: String?,
    val categories: ImmutableList<Category>,
    val accounts: ImmutableList<Account>,
    val account: Account?,
    val category: Category?,
    val amount: Double
)
