package com.ivy.home.customerjourney

import androidx.compose.runtime.Immutable

/** Something that the user may not have found yet. */
@Immutable
data class CustomerJourneyCardModel(
    /** Also the name under which it is stored that the card was dismissed */
    val id: String,
    val condition: (trnCount: Long, plannedPaymentsCount: Long) -> Boolean,
)
