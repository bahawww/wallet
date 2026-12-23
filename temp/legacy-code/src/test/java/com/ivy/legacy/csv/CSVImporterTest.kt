package com.ivy.legacy.csv

import java.util.Locale
import java.time.Instant
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.model.Transaction
import com.ivy.data.model.Income
import com.ivy.data.model.AccountId
import com.ivy.data.model.Account
import com.ivy.data.db.entity.AccountEntity
import com.ivy.base.time.impl.TestTimeConverter
import com.ivy.base.model.TransactionType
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

    private suspend fun importToCash(csv: String, mapping: RowMapping): List<Transaction> {
        val cash = AccountEntity(name = "Cash", currency = "USD", color = 0)
        coEvery { accountDao.findAll() } returns listOf(cash)
        coEvery { accountRepository.findById(AccountId(cash.id)) } returns Account(
            id = AccountId(cash.id),
            name = NotBlankTrimmedString.unsafe("Cash"),
            asset = AssetCode.USD,
            color = ColorInt(0),
            icon = null,
            includeInBalance = true,
            orderNum = 0.0,
        )
        val saved = mutableListOf<Transaction>()
        coEvery { transactionRepository.save(capture(saved)) } returns Unit

        CSVImporter(
            settingsDao = mockk { coEvery { findFirst() } returns mockk(relaxed = true) },
            transactionDao = transactionDao,
            accountDao = accountDao,
            categoryRepository = mockk { coEvery { findAll() } returns emptyList() },
            transactionRepository = transactionRepository,
            transactionMapper = TransactionMapper(accountRepository),
            accountRepository = accountRepository,
            currencyRepository = mockk(),
            timeConverter = TestTimeConverter(),
        ).import(csv = csv, rowMapping = mapping, onProgress = {})
        return saved
    }

    @Test
    fun `one file has one order of day and month`() = runTest {
        val monthFirst = importToCash(
            "date,amount,account\n01/05/2020 10:00:00,1,Cash\n01/13/2020 10:00:00,1,Cash\n",
            mapping
        )
        monthFirst.map { it.time } shouldBe listOf(
            Instant.parse("2020-01-05T10:00:00Z"),
            Instant.parse("2020-01-13T10:00:00Z"),
        )

        val dayFirst = importToCash(
            "date,amount,account\n05/01/2020,1,Cash\n13/01/2020,1,Cash\n",
            mapping
        )
        dayFirst.map { it.time } shouldBe listOf(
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
            (saved.single() is Income) shouldBe true
        } finally {
            Locale.setDefault(locale)
        }
    }
}
