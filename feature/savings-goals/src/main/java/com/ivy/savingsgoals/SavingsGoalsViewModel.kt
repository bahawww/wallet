package com.ivy.savingsgoals

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/** The list of all goals. */
@HiltViewModel
class SavingsGoalsViewModel @Inject constructor(store: GoalStore) : ViewModel() {
    val goals: StateFlow<GoalsData?> = store.goals
}
