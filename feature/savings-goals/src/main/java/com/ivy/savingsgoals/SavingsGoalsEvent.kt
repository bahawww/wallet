package com.ivy.savingsgoals

import com.ivy.data.db.entity.SavingsGoalEntity
import java.util.UUID

sealed interface SavingsGoalsEvent {
    data class Edit(val goal: SavingsGoalItem?) : SavingsGoalsEvent
    data object Dismiss : SavingsGoalsEvent
    data class Save(val previousAccountId: UUID?, val goal: SavingsGoalEntity) : SavingsGoalsEvent
    data class Delete(val accountId: UUID) : SavingsGoalsEvent
}
