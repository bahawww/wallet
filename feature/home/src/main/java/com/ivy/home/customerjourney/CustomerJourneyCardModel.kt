package com.ivy.home.customerjourney

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.ivy.domain.RootScreen
import com.ivy.navigation.Navigation

/** Something that the user may not have found yet. The whole card does it. */
@Immutable
data class CustomerJourneyCardModel(
    /** Also the name under which it is stored that the card was dismissed */
    val id: String,
    val condition: (trnCount: Long, plannedPaymentsCount: Long) -> Boolean,
    @StringRes val title: Int,
    @DrawableRes val icon: Int,
    val onAction: (Navigation, RootScreen) -> Unit
)
