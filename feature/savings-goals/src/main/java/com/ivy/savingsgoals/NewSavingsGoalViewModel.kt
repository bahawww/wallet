package com.ivy.savingsgoals

import androidx.lifecycle.ViewModel
import com.ivy.data.db.entity.SavingsGoalEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/** The form of a new goal. */
@HiltViewModel
class NewSavingsGoalViewModel @Inject constructor(private val store: GoalStore) : ViewModel() {
    val goals: StateFlow<GoalsData?> = store.goals

    internal fun save(goal: SavingsGoalEntity, onFailed: OnGoalFailed, onDone: () -> Unit) {
        store.add(goal, onFailed, onDone)
    }
}
