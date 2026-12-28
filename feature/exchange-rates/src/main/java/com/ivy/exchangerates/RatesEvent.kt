package com.ivy.exchangerates

sealed interface RatesEvent {
    data class Select(val code: String) : RatesEvent

    /** Lists the currency at the bottom when it isn't listed yet, and selects it. */
    data class Add(val code: String) : RatesEvent

    /** A rate of the user: 1 [code] = [price] of the currency of the app. */
    data class SetRate(val code: String, val price: Double) : RatesEvent
    data class UseAutomatic(val code: String) : RatesEvent
    data class Delete(val code: String) : RatesEvent
    data object Retry : RatesEvent
}
