package com.ivy.disclaimer

import com.ivy.navigation.AfterAgree
import kotlinx.collections.immutable.ImmutableList

data class DisclaimerViewState(
    val checkboxes: ImmutableList<CheckboxViewState>,
    /** Counts the taps that could not be saved: each one shows the toast. */
    val failures: Int,
)

data class CheckboxViewState(
    val text: String,
    /** The part of [text] that sums it up. */
    val keyPhrase: String,
)

sealed interface DisclaimerViewEvent {
    data class OnAgreeClick(val next: AfterAgree) : DisclaimerViewEvent
}
