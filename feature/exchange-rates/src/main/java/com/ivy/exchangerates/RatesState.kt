package com.ivy.exchangerates

import androidx.compose.runtime.Immutable
import java.time.LocalDate
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet

@Immutable
data class RatesState(
    /** The currency of the app. */
    val base: String,
    val status: RatesStatus,
    val rows: ImmutableList<RateUi>,
    val selected: String?,
    /** The day of the fetched rates, null = not known. */
    val date: LocalDate?,
    /** Currencies that have a rate, listed or not. */
    val known: ImmutableSet<String>,
)

/** A currency of the list. [price] = what 1 of it is in the currency of the app, null = no rate. */
@Immutable
data class RateUi(
    val code: String,
    val price: Double?,
    val isOwn: Boolean,
    val canDelete: Boolean,
)

enum class RatesStatus { Loading, Offline, Ready }
