package com.ivy.legacy.csv

import java.util.Locale
import java.time.Instant
import com.ivy.data.db.entity.AccountEntity
import com.ivy.base.model.TransactionType
import com.ivy.data.db.entity.TransactionEntity
import com.ivy.wallet.domain.deprecated.logic.csv.model.RowMapping
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.util.UUID

class CSVImporterTest {
    private val fakes = ImportFakes()
    private val importer = fakes.importer

    private val mapping = RowMapping(
        date = 0,
        amount = 1,
        account = 2,
        id = 3,
        category = null,
        title = null,
    )

    @Test
    fun `a row with an unreadable date is reported as failed`() = runTest {
        val result = importer.import(
            csv = "date,amount,account,id\nsomeday,10,Cash,\n",
            rowMapping = mapping,
            onProgress = {}
        )

        result.failedRows.map { it.index } shouldBe listOf(2)
        result.failedReasons shouldBe listOf("date")
        result.transactionsImported shouldBe 0
        fakes.accounts.size shouldBe 0
    }

    @Test
    fun `a row that already exists is skipped and not overwritten`() = runTest {
        val id = UUID.randomUUID()
        coEvery { fakes.transactionDao.findById(id) } returns mockk<TransactionEntity>()

        val result = importer.import(
            csv = "date,amount,account,id\n2020-01-02T10:00:00,10,Cash,$id\n",
            rowMapping = mapping,
            onProgress = {}
        )

        result.duplicateRows shouldBe 1
        result.rowsFound shouldBe 1
        result.failedRows.size shouldBe 0
        fakes.transactions.size shouldBe 0
        fakes.accounts.size shouldBe 0
    }

    private suspend fun importToCash(csv: String, mapping: RowMapping): List<TransactionEntity> {
        val cash = ImportFakes(listOf(AccountEntity(name = "Cash", currency = "USD", color = 0)))
        cash.importer.import(csv = csv, rowMapping = mapping, onProgress = {})
        return cash.transactions
    }

    @Test
    fun `half of the rows or less and nothing is written`() = runTest {
        val rows = "2020-01-02T10:00:00,10,Cash,\nsomeday,10,Cash,\n"

        val result = importer.import(csv = "date,amount,account,id\n$rows", rowMapping = mapping, onProgress = {})

        result.transactionsImported shouldBe 0
        result.failedRows.map { it.index } shouldBe listOf(3)
        fakes.accounts.size shouldBe 0
        fakes.transactions.size shouldBe 0
    }

    @Test
    fun `the same file twice adds nothing the second time`() = runTest {
        val csv = "date,amount,account\n2020-01-02T10:00:00,10,Cash\n2020-01-02T11:00:00,10,Cash\n"
        val withoutId = mapping.copy(id = null)

        importer.import(csv = csv, rowMapping = withoutId, onProgress = {})
        val second = importer.import(csv = csv, rowMapping = withoutId, onProgress = {})

        second.transactionsImported shouldBe 0
        second.duplicateRows shouldBe 2
        second.createdAccounts.size shouldBe 0
        fakes.transactions.size shouldBe 2
    }

    @Test
    fun `equal rows are skipped one for one`() = runTest {
        val row = "2020-01-02T10:00:00,10,Cash\n"
        val withoutId = mapping.copy(id = null)
        importer.import(csv = "date,amount,account\n$row", rowMapping = withoutId, onProgress = {})

        val result = importer.import(csv = "date,amount,account\n$row$row", rowMapping = withoutId, onProgress = {})

        result.duplicateRows shouldBe 1
        result.transactionsImported shouldBe 1
    }

    @Test
    fun `one file has one order of day and month`() = runTest {
        val monthFirst = importToCash(
            "date,amount,account\n01/05/2020 10:00:00,1,Cash\n01/13/2020 10:00:00,1,Cash\n",
            mapping
        )
        monthFirst.map { it.dateTime } shouldBe listOf(
            Instant.parse("2020-01-05T10:00:00Z"),
            Instant.parse("2020-01-13T10:00:00Z"),
        )

        val dayFirst = importToCash(
            "date,amount,account\n05/01/2020,1,Cash\n13/01/2020,1,Cash\n",
            mapping
        )
        dayFirst.map { it.dateTime } shouldBe listOf(
            Instant.parse("2020-01-05T12:00:00Z"),
            Instant.parse("2020-01-13T12:00:00Z"),
        )
    }

    @Test
    fun `an exported income is read on a Turkish device`() = runTest {
        val locale = Locale.getDefault()
        Locale.setDefault(Locale.forLanguageTag("tr-TR"))
        try {
            val saved = importToCash(
                "date,amount,account,type\n2020-01-02T10:00:00,10,Cash,${TransactionType.INCOME.name}\n",
                mapping.copy(id = null, type = 3)
            )
            saved.single().type shouldBe TransactionType.INCOME
        } finally {
            Locale.setDefault(locale)
        }
    }
}
