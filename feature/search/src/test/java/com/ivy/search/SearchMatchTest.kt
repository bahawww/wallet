package com.ivy.search

import com.ivy.data.model.Expense
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFixtureDomain
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.longs.shouldBeLessThan
import io.kotest.matchers.shouldBe
import kotlin.system.measureTimeMillis
import org.junit.Test

class SearchMatchTest {
    private val docs = SearchFixture.index()

    private fun found(query: String, from: List<SearchDoc> = docs): SearchResult =
        checkNotNull(searchResult(from, query, PageRows))

    private fun SearchResult.rows() = days.sumOf { it.rows.size }

    @Test
    fun `the counts and sums of the spec`() {
        listOf(
            "kopi" to (83 to -1_946_000.0),
            "KOPI tuku" to (23 to -506_000.0),
            "makan gopay" to (204 to -5_541_000.0),
            "gaji" to (15 to 89_500_000.0),
            "24.000" to (82 to -2_184_000.0),
        ).forEach { (query, expected) ->
            val result = found(query)
            (result.count to result.total) shouldBe expected
            result.isTransfersOnly shouldBe false
        }
    }

    @Test
    fun `only transfers are added up without a sign`() {
        val result = found("transfer")

        result.count shouldBe 31
        result.total shouldBe 26_700_000.0
        result.isTransfersOnly shouldBe true
    }

    @Test
    fun `a number finds the amounts that start with it and marks nothing`() {
        val result = found("Rp 24")

        result.words.shouldBeEmpty()
        result.days.flatMap { it.rows }.all { it.amount.toLong().toString().startsWith("24") } shouldBe true
        found("24.000").count shouldBe found("24000").count
    }

    @Test
    fun `nothing typed is no search`() {
        searchResult(docs, "   ", PageRows) shouldBe null
    }

    @Test
    fun `a word that is only in the note takes its place on the row`() {
        val result = found("raka", SearchFixture.withNote())

        result.count shouldBe 1
        result.notes.values.toList() shouldBe listOf("Makan siang bareng Raka")
    }

    @Test
    fun `a word that the row already shows leaves it as it is`() {
        found("makan", SearchFixture.withNote()).notes.values.toList().shouldBeEmpty()
    }

    @Test
    fun `a tag and a subscription are found and said`() {
        found("#kerja", SearchFixture.withNote()).notes.values.toList() shouldBe listOf("#Kerja")

        val subscription = found("langganan desember netflix")
        subscription.notes.values.toList() shouldBe listOf("Langganan Desember")
    }

    @Test
    fun `a long note starts near the word`() {
        val noted = KitFixtureDomain.transactionId(KitFixture.December.first { it.id == 0 })
        val long = SearchFixture.index {
            if (it is Expense && it.id.value == noted) {
                val note = "Rapat panjang sekali soal anggaran tahun depan bareng Raka"
                it.copy(description = NotBlankTrimmedString.unsafe(note))
            } else {
                it
            }
        }

        found("raka", long).notes.values.toList() shouldBe listOf("\u2026tahun depan bareng Raka")
    }

    @Test
    fun `fifty rows and the rest of the last day, then fifty more`() {
        val first = found("makan")
        first.hasMore shouldBe true
        (first.rows() >= PageRows) shouldBe true

        val next = checkNotNull(searchResult(docs, "makan", first.rows() + PageRows))
        (next.rows() >= first.rows() + PageRows) shouldBe true
        next.count shouldBe first.count
        // The last day on the page is whole
        val shown = first.days.sumOf { it.rows.size }
        val last = first.days.last().date
        docs.filter { "makan" in it.text }.drop(shown).none { it.row.date == last } shouldBe true
    }

    @Test
    fun `five thousand transactions are searched within a tenth of a second`() {
        val many = List(5_000 / docs.size + 1) { docs }.flatten()
        repeat(3) { searchResult(many, "makan gopay", PageRows) }

        val best = List(5) { measureTimeMillis { searchResult(many, "makan gopay", PageRows) } }.min()

        best shouldBeLessThan 100L
    }
}
