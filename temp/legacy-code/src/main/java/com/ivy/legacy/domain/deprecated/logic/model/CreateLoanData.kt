package com.ivy.wallet.domain.deprecated.logic.model

import androidx.compose.ui.graphics.Color
import com.ivy.data.model.LoanType
import com.ivy.legacy.datamodel.Account
import java.time.LocalDateTime

@Suppress("DataClassDefaultValues")
data class CreateLoanData(
    val name: String,
    val amount: Double,
    val type: LoanType,
    val color: Color,
    val icon: String?,
    val account: Account? = null,
    val note: String?,
    val createLoanTransaction: Boolean = false,
    val dateTime: LocalDateTime,
    val installments: Int = 1,
    val dueMonth: Int? = null,
    val dueDay: Int? = null,
)
