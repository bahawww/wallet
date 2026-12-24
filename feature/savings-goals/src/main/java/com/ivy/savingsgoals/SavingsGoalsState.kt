package com.ivy.savingsgoals

import androidx.compose.runtime.Immutable
import com.ivy.legacy.datamodel.Account
import kotlinx.collections.immutable.ImmutableList
import java.time.LocalDate
import java.util.UUID

@Suppress("DataClassTypedIDs") // the ids of the legacy account
@Immutable
data class SavingsGoalItem(
    val accountId: UUID,
    val name: String,
    val color: Int,
    /** Null for the default icon. */
    val icon: String?,
    val accountName: String,
    val currency: String,
    val target: Double,
    val saved: Double,
    val deadline: LocalDate?,
    val perMonth: Double?,
)

@Immutable
data class SavingsGoalsState(
    /** Null while loading. */
    val goals: ImmutableList<SavingsGoalItem>?,
    val accounts: ImmutableList<Account>,
    val hideBalance: Boolean,
    /** Null when the sheet is closed. */
    val editing: SavingsGoalEdit?,
    val baseCurrency: String,
)

/** The goal in the sheet, null for a new one. */
@Suppress("DataClassDefaultValues", "DataClassTypedIDs")
@Immutable
data class SavingsGoalEdit(
    val goal: SavingsGoalItem?,
    /** Tells two visits to the sheet apart, so the second one does not show what the first typed. */
    val id: UUID = UUID.randomUUID(),
)
