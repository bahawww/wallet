@file:Suppress("MagicNumber")

package com.ivy.ui.testing.kit.filter

import com.ivy.ui.kit.filter.PdfPage
import com.ivy.ui.kit.filter.PdfReport
import com.ivy.ui.kit.filter.PdfRow
import com.ivy.ui.kit.filter.pdfPages
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.floats.plusOrMinus
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test

private const val NameX = 100f
private const val DateX = 48f

class PdfPagesTest {
    @Test
    fun `december with one note is 30 and 18 rows`() {
        val pages = pages(decemberReport())

        pages shouldHaveSize 2
        rowNames(pages[0]) shouldHaveSize 30
        rowNames(pages[1]) shouldHaveSize 18
    }

    @Test
    fun `the last row of page 1 ends at 781 and the dash of page 2 is at 448`() {
        val pages = pages(decemberReport())

        // A row ends 4 below its line of 14; the baseline is 10.6 below the top of that line
        rowNames(pages[0]).last().baseline + BaselineToRowEnd shouldBe (781f plusOrMinus 0.1f)
        pages[0].dashY.shouldBeNull()
        pages[1].dashY.shouldNotBeNull() shouldBe 448f
    }

    @Test
    fun `the day is written where it begins and again on a new page`() {
        val pages = pages(report(rows = 40) { "24 Des" })

        pages.map { page -> page.texts.count { it.x == DateX && it.text == "24 Des" } } shouldBe listOf(1, 1)
    }

    @Test
    fun `totals that do not fit move to the next page whole`() {
        // 30 rows of 22 end at 768, below that there is no room for 81
        val pages = pages(report(rows = 30) { "24 Des" })

        pages shouldHaveSize 2
        rowNames(pages[0]) shouldHaveSize 30
        rowNames(pages[1]) shouldHaveSize 0
        pages[1].dashY shouldBe 52f
        pages[0].texts.none { it.text == "Selisih" && it.size == 13f } shouldBe true
        pages[1].texts.map { it.text } shouldBe
            listOf("Pemasukan", "+1", "Pengeluaran", "−2", "Selisih", "Rp −1", "2 / 2")
    }

    @Test
    fun `one direction has only the last row`() {
        val page = pages(report(rows = 1, end = listOf("Pengeluaran" to "Rp −1")) { "1 Des" }).single()

        page.texts.count { it.text == "Pengeluaran" } shouldBe 1
    }

    @Test
    fun `a long name wraps, a long category is cut`() {
        val row = PdfRow("1 Des", "kata ".repeat(16).trim(), null, "K".repeat(40), "BCA", "−1")
        val page = pages(PdfReport("Desember", "", "Rp −1", "Selisih", listOf(row), emptyList())).single()

        page.texts.count { it.x == NameX } shouldBe 3
        page.texts.single { it.text.startsWith("KK") }.text.last() shouldBe '…'
    }

    @Test
    fun `another currency has the base value below`() {
        val row = PdfRow("1 Des", "Game", null, "", "BCA", "−$5", baseAmount = "Rp −83.500")
        val page = pages(PdfReport("Desember", "", "Rp −1", "Selisih", listOf(row), emptyList())).single()
        val amount = page.texts.single { it.text == "−$5" }
        val base = page.texts.single { it.text == "Rp −83.500" }

        base.x shouldBe amount.x
        (base.baseline > amount.baseline) shouldBe true
    }

    private fun pages(report: PdfReport): List<PdfPage> =
        pdfPages(report, { text, size, _ -> text.length * size / 2 }) { page, count -> "$page / $count" }

    private fun rowNames(page: PdfPage) = page.texts.filter { it.x == NameX && it.size == 10f }

    private fun report(
        rows: Int,
        end: List<Pair<String, String>> = listOf("Pemasukan" to "+1", "Pengeluaran" to "−2", "Selisih" to "Rp −1"),
        day: (Int) -> String,
    ) = PdfReport(
        period = "Desember",
        filter = "",
        amount = "Rp −1",
        label = "Selisih",
        rows = List(rows) { PdfRow(day(it), "Kopi", null, "Makan", "BCA", "−1") },
        end = end,
    )

    private companion object {
        const val BaselineToRowEnd = 7.37f
    }
}
