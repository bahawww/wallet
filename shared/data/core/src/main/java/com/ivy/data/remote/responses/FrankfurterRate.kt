package com.ivy.data.remote.responses

import androidx.annotation.Keep
import kotlinx.serialization.Serializable

/** How much of the [quote] currency one euro is. */
@Serializable
@Keep
data class FrankfurterRate(
    val date: String,
    val quote: String,
    val rate: Double,
)
