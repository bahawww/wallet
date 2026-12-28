package com.ivy.savingsgoals

import androidx.lifecycle.ViewModel
import com.ivy.data.db.entity.SavingsGoalEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import java.util.UUID
import javax.inject.Inject

/** One goal: every field is saved as soon as it is changed. */
@HiltViewModel
class SavingsGoalDetailsViewModel @Inject constructor(private val store: GoalStore) : ViewModel() {
    val goals: StateFlow<GoalsData?> = store.goals

    internal fun change(
        id: UUID,
        onFailed: OnGoalFailed,
        transform: (SavingsGoalEntity) -> SavingsGoalEntity,
    ) {
        store.change(id, onFailed, transform)
    }

    internal fun delete(goal: SavingsGoalEntity, onFailed: OnGoalFailed, onDone: () -> Unit) {
        store.delete(goal, onFailed, onDone)
    }

    /** Also after this page is gone: the store lives as long as the app. */
    internal fun restore(goal: SavingsGoalEntity, onFailed: OnGoalFailed) {
        store.restore(goal, onFailed)
    }
}
