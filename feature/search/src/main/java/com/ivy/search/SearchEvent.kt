package com.ivy.search

import kotlinx.collections.immutable.ImmutableList

sealed interface SearchEvent {
    /** The screen shows, also again after a detail. [query] is what stands in its box. */
    data class Show(val query: String, val words: SearchWords) : SearchEvent
    data class Type(val query: String) : SearchEvent

    /** [query] goes on top of "Terakhir". */
    data class Remember(val query: String) : SearchEvent
    data object ForgetRecent : SearchEvent
    data object ShowMore : SearchEvent
    data object Retry : SearchEvent
}

/** What the search itself says, in the language of the screen. [subscriptions] from January to December. */
data class SearchWords(
    val transfer: String,
    val subscriptions: ImmutableList<String>,
)
