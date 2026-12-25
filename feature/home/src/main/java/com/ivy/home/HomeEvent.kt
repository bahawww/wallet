package com.ivy.home

import com.ivy.base.legacy.Transaction
import com.ivy.home.customerjourney.CustomerJourneyCardModel
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.wallet.domain.deprecated.logic.model.CreateAccountData

sealed interface HomeEvent {
    data class SetOverdueExpanded(val expanded: Boolean) : HomeEvent

    /** Shows a hidden balance for a moment. */
    data object HiddenBalanceClick : HomeEvent

    /** Hides or shows the balance until it is changed again. */
    data class SetHideBalance(val hide: Boolean) : HomeEvent

    data class CreateAccount(val data: CreateAccountData) : HomeEvent

    data class SetPeriod(val period: TimePeriod) : HomeEvent
    data object SelectNextMonth : HomeEvent
    data object SelectPreviousMonth : HomeEvent

    data class PayOrGetPlanned(val transaction: Transaction) : HomeEvent
    data class SkipPlanned(val transaction: Transaction) : HomeEvent
    data class SkipAllPlanned(val transactions: List<Transaction>) : HomeEvent

    data class DismissCustomerJourneyCard(val card: CustomerJourneyCardModel) : HomeEvent
}
