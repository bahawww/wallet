package com.ivy.search

import androidx.compose.runtime.Immutable
import com.ivy.ui.kit.model.DayUi
import java.util.UUID
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap

/**
 * [chips] null = not read yet. [result] null = nothing typed, or not searched yet. [failures] goes up with each one.
 */
@Immutable
data class SearchState(
    val baseCurrency: String,
    val chips: ImmutableList<String>?,
    val recent: ImmutableList<String>,
    val isNewApp: Boolean,
    val result: SearchResult?,
    val failures: Int,
)

/**
 * Everything that matches the typed text. [count] and [total] are of all of it, [days] only of the rows on the page.
 */
@Immutable
data class SearchResult(
    val count: Int,
    val total: Double,
    val isTransfersOnly: Boolean,
    val days: ImmutableList<DayUi>,
    val words: ImmutableList<String>,
    /** The rows whose second line says where a word was found. */
    val notes: ImmutableMap<UUID, String>,
    val hasMore: Boolean,
)
