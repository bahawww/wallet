package com.ivy.importdata.csv.domain

import com.ivy.base.model.TransactionType
import com.ivy.importdata.csv.DateMetadata
import com.ivy.importdata.csv.ImportField
import com.ivy.importdata.csv.Samples
import com.ivy.importdata.csv.TrnTypeMetadata
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.Test
import java.time.LocalDateTime

class ImportRulesTest {
    private val words = TrnTypeMetadata("Pemasukan", "Pengeluaran", "Transfer")

    private fun table(text: String) = readCsvFile(text.toByteArray(), app = null)
        .shouldBeInstanceOf<CsvFile.Table>().rows

    @Test
    fun `columns are guessed by their names`() {
        guessColumns(table(Samples.app).first()) shouldBe mapOf(
            ImportField.Amount to 2,
            ImportField.Type to 3,
            ImportField.Date to 0,
            ImportField.Account to 4,
            ImportField.ToAccount to 5,
            ImportField.Title to 1,
            ImportField.Category to 6,
            ImportField.Note to 7,
        )
        guessColumns(table(Samples.bank).first()) shouldBe mapOf(
            ImportField.Amount to 4,
            ImportField.Type to 3,
            ImportField.Date to 0,
            ImportField.Title to 1,
        )
    }

    @Test
    fun `a date which can only start with the month`() {
        dateOrder(table(Samples.bank).drop(1), 0) shouldBe DateMetadata.MonthFirst
        dateOrder(table(Samples.app).drop(1), 0) shouldBe DateMetadata.DateFirst
    }

    @Test
    fun `dots are thousands only when every number says so`() {
        dotsAreThousands(listOf(listOf("28.000"), listOf("1.750.000"), listOf("500")), 0) shouldBe true
        dotsAreThousands(listOf(listOf("28.000"), listOf("17.5")), 0) shouldBe false
        dotsAreThousands(listOf(listOf("28.000,50")), 0) shouldBe false
        dotsAreThousands(listOf(listOf("500")), 0) shouldBe false
    }

    @Test
    fun `a row of a file is read with two digits of the year`() {
        val rows = table(Samples.bank)
        val mapping = initialMapping(rows, app = null, appMapping = null, words = words)
            .copy(isMinusType = false)
        val cells = RowReader(mapping, app = null, hasDottedThousands = true).read(rows[1])

        cells.amount shouldBe 1_750_000.0
        cells.date shouldBe LocalDateTime.of(2026, 12, 23, 12, 0).withHour(checkNotNull(cells.date).hour)
        // "D" is none of the words
        cells.type shouldBe null
        RowReader(mapping.copy(words = words.copy(expense = "D")), null, true).read(rows[1]).type shouldBe
            TransactionType.EXPENSE
    }

    @Test
    fun `the required fields of a file`() {
        val rows = table(Samples.bank)
        val mapping = initialMapping(rows, app = null, appMapping = null, words = words)

        missingFields(rows, mapping, app = null, isUntouched = true, hasDottedThousands = true) shouldBe
            listOf(ImportField.Type, ImportField.Account)
    }

    @Test
    fun `what a picked file holds`() {
        val semicolons = table("Tanggal;Jumlah;Akun\n1/2/2026;5;BCA")
        semicolons[1] shouldBe listOf("1/2/2026", "5", "BCA")
        readCsvFile("a,b,c\n1,2,3".toByteArray(Charsets.UTF_16), null).shouldBeInstanceOf<CsvFile.Table>()
        readCsvFile("a,b,c\n".toByteArray(), null) shouldBe CsvFile.Empty
        readCsvFile("a,b\n1,2".toByteArray(), null) shouldBe CsvFile.NotCsv
        readCsvFile(byteArrayOf(1, 0, 0, 5, -40, -1, 0, 0, 3), null) shouldBe CsvFile.NotCsv
        readCsvFile("""{"accounts":[]}""".toByteArray(), null) shouldBe CsvFile.Backup
        readCsvFile("PK\u0003\u0004rest".toByteArray(), null) shouldBe CsvFile.Backup
    }
}
