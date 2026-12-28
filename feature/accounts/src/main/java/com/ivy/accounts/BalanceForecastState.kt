package com.ivy.accounts

import androidx.compose.runtime.Immutable
import com.ivy.data.model.AccountId
import com.ivy.ui.kit.model.AccountUi
import kotlinx.collections.immutable.ImmutableList

@Immutable
data class BalanceForecastState(
    val baseCurrency: String,
    /** Null while loading. */
    val months: ImmutableList<ForecastMonth>?,
    /** A new app where no balance is filled in yet: the numbers are what has to be paid. */
    val isNothingFilled: Boolean,
    /** The account that "Isi" asks for. */
    val toFill: AccountUi?,
    val failed: BalanceForecastEvent.FillBalance?,
)

sealed interface BalanceForecastEvent {
    data class FillBalance(val account: AccountId, val amount: Double) : BalanceForecastEvent
    data object FailureShown : BalanceForecastEvent
}
