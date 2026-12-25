package com.ivy.home

import androidx.compose.runtime.Immutable
import com.ivy.base.legacy.TransactionHistoryItem
import com.ivy.home.customerjourney.CustomerJourneyCardModel
import com.ivy.legacy.data.AppBaseData
import com.ivy.legacy.data.LegacyDueSection
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.ui.component.PartOfTotal
import kotlinx.collections.immutable.ImmutableList

@Immutable
data class HomeState(
    /** Nothing is known yet: an amount of 0 would look like lost money. */
    val isLoading: Boolean = false,
    /** False until the first transaction of the user */
    val hasTransactions: Boolean,

    val period: TimePeriod,
    val baseData: AppBaseData,

    /** In the base currency */
    val balance: Double,
    /** The accounts in the [balance] */
    val parts: ImmutableList<PartOfTotal>,
    val hideBalance: Boolean,

    /** Null while nothing is loaded */
    val spending: Spending?,

    val history: ImmutableList<TransactionHistoryItem>,
    val overdue: LegacyDueSection,

    val customerJourneyCard: CustomerJourneyCardModel?,
    val shouldShowAccountSpecificColorInTransactions: Boolean
)
