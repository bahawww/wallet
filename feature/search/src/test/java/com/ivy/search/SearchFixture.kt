package com.ivy.search

import com.ivy.data.model.Expense
import com.ivy.data.model.TagId
import com.ivy.data.model.Transaction
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.ui.testing.kit.FxTx
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFixtureDomain
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** The data of the pictures, read the way the app reads it. */
internal object SearchFixture {
    val words = SearchWords(
        transfer = "Transfer",
        subscriptions = listOf(
            "Januari", "Februari", "Maret", "April", "Mei", "Juni",
            "Juli", "Agustus", "September", "Oktober", "November", "Desember",
        ).map { "Langganan $it" }.toImmutableList(),
    )

    val books = SearchBooks(
        accounts = KitFixtureDomain.accounts().associateBy { it.id },
        categories = KitFixtureDomain.categories().associateBy { it.id },
        tags = KitFixtureDomain.tags().associateBy { it.id },
        zone = KitFixture.Zone,
        colored = false,
        toBase = { it.amount.value.toBigDecimal() },
    )

    fun index(from: List<FxTx> = KitFixture.All, change: (Transaction) -> Transaction = { it }): List<SearchDoc> =
        searchIndex(KitFixtureDomain.transactions(from).map(change), books, words)

    /** As cari-catatan draws it: today's Warung Bu Sri has a note and a tag. */
    fun withNote(): List<SearchDoc> {
        val noted = KitFixtureDomain.transactionId(KitFixture.December.first { it.id == 0 })
        val tag: TagId = KitFixtureDomain.tags().first { it.name.value == "Kerja" }.id
        return index {
            if (it is Expense && it.id.value == noted) {
                it.copy(
                    description = NotBlankTrimmedString.unsafe("Makan siang bareng Raka"),
                    tags = listOf(tag),
                )
            } else {
                it
            }
        }
    }

    fun state(
        query: String = "",
        docs: List<SearchDoc> = index(),
        recent: List<String> = listOf("Kopi", "Superindo", "GoPay"),
        isNewApp: Boolean = false,
    ): SearchState = SearchState(
        baseCurrency = KitFixture.Currency,
        chips = KitFixture.Categories.map { it.name }.toImmutableList(),
        recent = if (recent.isEmpty()) persistentListOf() else recent.toImmutableList(),
        isNewApp = isNewApp,
        result = searchResult(docs, query, PageRows),
        failures = 0,
    )
}
