package com.ivy.savingsgoals

import com.ivy.data.db.entity.SavingsGoalEntity
import com.ivy.wallet.domain.deprecated.logic.model.CreateAccountData
import java.util.UUID

@Suppress("DataClassTypedIDs") // the ids of the legacy account
sealed interface SavingsGoalsEvent {
    data class Edit(val goal: SavingsGoalItem?) : SavingsGoalsEvent
    data object Dismiss : SavingsGoalsEvent
    data object Resume : SavingsGoalsEvent
    data class Save(val previousAccountId: UUID?, val goal: SavingsGoalEntity) : SavingsGoalsEvent
    data class Delete(val accountId: UUID) : SavingsGoalsEvent
    data class CreateAccount(val data: CreateAccountData) : SavingsGoalsEvent
}
