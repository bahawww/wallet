package com.ivy.importdata.csv.domain

import com.ivy.base.model.TransactionType
import com.ivy.data.backup.ImportResult
import com.ivy.data.db.entity.AccountEntity
import com.ivy.data.db.entity.TransactionEntity
import com.ivy.importdata.csv.FakeDb
import com.ivy.importdata.csv.ImportMapping
import com.ivy.importdata.csv.Samples
import com.ivy.importdata.csv.TrnTypeMetadata
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.Instant
import java.util.UUID

class ImportUndoTest {
    private val words = TrnTypeMetadata("Pemasukan", "Pengeluaran", "Transfer")
    private val bca = AccountEntity(name = "BCA", currency = "IDR", color = 1, orderNum = 0.0)
    private val db = FakeDb(listOf(bca))

    private val rows = (readCsvFile(Samples.app.toByteArray(), null) as CsvFile.Table).rows
    private val mapping: ImportMapping = initialMapping(rows, app = null, appMapping = null, words = words)

    private suspend fun import(block: (ImportMapping) -> ImportMapping = { it }): ImportResult =
        db.importerV2.import(rows, block(mapping), app = null, hasDottedThousands = true) {}

    @Test
    fun `a transfer and an unknown type`() = runTest {
        val result = import { it.copy(words = words.copy(income = "x")) }

        result.transactionsImported shouldBe 40
        result.failedReasons.distinct() shouldBe listOf("type")
    }

    @Test
    fun `one account for the whole file`() = runTest {
        import { it.copy(accountId = bca.id) }

        db.transactions.map { it.accountId }.distinct() shouldBe listOf(bca.id)
        db.transactions.first { it.title == "Warung Bu Sri" }.amount shouldBe 28_000.0
    }

    @Test
    fun `two imports and two undos leave the app as before`() = runTest {
        db.undo.push(import { it.copy(words = words.copy(income = "x")) })
        val second = import()
        db.undo.push(second)
        second.transactionsImported shouldBe 10
        second.duplicates shouldHaveSize 40

        db.undo.last()?.count shouldBe 10
        db.undo.undoLast()
        db.undo.last()?.count shouldBe 40
        db.undo.undoLast()

        db.transactions.shouldBeEmpty()
        db.categories.shouldBeEmpty()
        db.accounts shouldBe listOf(bca)
        db.undo.last() shouldBe null
    }

    @Test
    fun `what other data uses by now stays`() = runTest {
        db.undo.push(import())
        val goPay = db.accounts.first { it.name == "GoPay" }
        val own = TransactionEntity(
            accountId = goPay.id,
            type = TransactionType.EXPENSE,
            amount = 1.0,
            categoryId = db.categories.first { it.name == "Makan" }.id,
            dateTime = Instant.EPOCH,
            id = UUID.randomUUID(),
        )
        db.transactions.add(own)

        db.undo.undoLast()

        db.transactions shouldBe listOf(own)
        db.accounts.map { it.name } shouldBe listOf("BCA", "GoPay")
        db.categories.map { it.name } shouldBe listOf("Makan")
    }

    @Test
    fun `an import of which nothing is left is forgotten`() = runTest {
        db.undo.push(import())
        db.transactions.clear()
        db.categories.clear()
        db.accounts.clear()

        db.undo.last() shouldBe null
    }
}
