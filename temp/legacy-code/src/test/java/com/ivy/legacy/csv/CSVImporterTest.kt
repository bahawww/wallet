package com.ivy.legacy.csv

import com.ivy.base.time.TimeConverter
import com.ivy.data.db.dao.read.AccountDao
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.dao.read.TransactionDao
import com.ivy.data.db.entity.TransactionEntity
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.CurrencyRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.data.repository.mapper.TransactionMapper
import com.ivy.legacy.domain.deprecated.logic.csv.CSVImporter
import com.ivy.wallet.domain.deprecated.logic.csv.model.RowMapping
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.util.UUID

class CSVImporterTest {
    private val transactionDao = mockk<TransactionDao>()
    private val accountDao = mockk<AccountDao>()
    private val accountRepository = mockk<AccountRepository>(relaxed = true)
    private val transactionRepository = mockk<TransactionRepository>(relaxed = true)

    private val importer = CSVImporter(
        settingsDao = mockk<SettingsDao> {
            coEvery { findFirst() } returns mockk(relaxed = true)
        },
        transactionDao = transactionDao,
        accountDao = accountDao,
        categoryRepository = mockk<CategoryRepository> {
            coEvery { findAll() } returns emptyList()
        },
        transactionRepository = transactionRepository,
        transactionMapper = mockk<TransactionMapper>(relaxed = true),
        accountRepository = accountRepository,
        currencyRepository = mockk<CurrencyRepository>(relaxed = true),
        timeConverter = mockk<TimeConverter>(relaxed = true),
    )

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
        coEvery { accountDao.findAll() } returns emptyList()

        val result = importer.import(
            csv = "date,amount,account,id\nsomeday,10,Cash,\n",
            rowMapping = mapping,
            onProgress = {}
        )

        result.failedRows.map { it.index } shouldBe listOf(2)
        result.transactionsImported shouldBe 0
        coVerify(exactly = 0) { accountRepository.save(any()) }
    }

    @Test
    fun `a row that already exists is skipped and not overwritten`() = runTest {
        val id = UUID.randomUUID()
        coEvery { accountDao.findAll() } returns emptyList()
        coEvery { transactionDao.findById(id) } returns mockk<TransactionEntity>()

        val result = importer.import(
            csv = "date,amount,account,id\n2020-01-02T10:00:00,10,Cash,$id\n",
            rowMapping = mapping,
            onProgress = {}
        )

        result.duplicateRows shouldBe 1
        result.rowsFound shouldBe 1
        result.failedRows.size shouldBe 0
        coVerify(exactly = 0) { transactionRepository.save(any()) }
        coVerify(exactly = 0) { accountRepository.save(any()) }
    }
}
