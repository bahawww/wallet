package com.ivy.data.backup

import java.util.UUID
import java.time.Instant
import com.ivy.data.db.entity.TransactionEntity
import com.ivy.base.model.TransactionType
import com.ivy.base.TestDispatchersProvider
import com.ivy.base.di.KotlinxSerializationModule
import com.ivy.base.legacy.Theme
import com.ivy.data.db.entity.AccountEntity
import com.ivy.data.db.entity.CategoryEntity
import com.ivy.data.db.entity.SettingsEntity
import kotlinx.serialization.encodeToString
import com.ivy.data.DataObserver
import com.ivy.data.db.dao.fake.FakeAccountDao
import com.ivy.data.db.dao.fake.FakeBudgetDao
import com.ivy.data.db.dao.fake.FakeCategoryDao
import com.ivy.data.db.dao.fake.FakeLoanDao
import com.ivy.data.db.dao.fake.FakeLoanRecordDao
import com.ivy.data.db.dao.fake.FakePlannedPaymentDao
import com.ivy.data.db.dao.fake.FakeSettingsDao
import com.ivy.data.db.dao.fake.FakeTagAssociationDao
import com.ivy.data.db.dao.fake.FakeTagDao
import com.ivy.data.db.dao.fake.FakeTransactionDao
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.TagRepository
import com.ivy.data.repository.mapper.CategoryMapper
import com.ivy.data.repository.mapper.TagMapper
import com.ivy.data.repository.CurrencyRepository
import com.ivy.data.repository.fake.fakeRepositoryMemoFactory
import com.ivy.data.repository.mapper.AccountMapper
import com.ivy.data.testResource
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test

class BackupDataUseCaseTest {
    private fun newBackupDataUseCase(
        accountDao: FakeAccountDao = FakeAccountDao(),
        categoryDao: FakeCategoryDao = FakeCategoryDao(),
        transactionDao: FakeTransactionDao = FakeTransactionDao(),
        plannedPaymentDao: FakePlannedPaymentDao = FakePlannedPaymentDao(),
        budgetDao: FakeBudgetDao = FakeBudgetDao(),
        settingsDao: FakeSettingsDao = FakeSettingsDao(),
        loanDao: FakeLoanDao = FakeLoanDao(),
        loanRecordDao: FakeLoanRecordDao = FakeLoanRecordDao(),
        tagDao: FakeTagDao = FakeTagDao(),
        tagAssociationDao: FakeTagAssociationDao = FakeTagAssociationDao()
    ): BackupDataUseCase {
        val accountMapper = AccountMapper(
            CurrencyRepository(
                settingsDao = settingsDao,
                writeSettingsDao = settingsDao,
                dispatchersProvider = TestDispatchersProvider,
            )
        )
        return BackupDataUseCase(
            accountDao = accountDao,
            accountMapper = accountMapper,
            accountRepository = AccountRepository(
                accountDao = accountDao,
                writeAccountDao = accountDao,
                mapper = accountMapper,
                dispatchersProvider = TestDispatchersProvider,
                memoFactory = fakeRepositoryMemoFactory(),
            ),
            categoryRepository = CategoryRepository(
                mapper = CategoryMapper(),
                categoryDao = categoryDao,
                writeCategoryDao = categoryDao,
                dispatchersProvider = TestDispatchersProvider,
                memoFactory = fakeRepositoryMemoFactory(),
            ),
            tagRepository = TagRepository(
                mapper = TagMapper(),
                tagDao = tagDao,
                tagAssociationDao = tagAssociationDao,
                writeTagDao = tagDao,
                writeTagAssociationDao = tagAssociationDao,
                dispatchersProvider = TestDispatchersProvider,
                memoFactory = fakeRepositoryMemoFactory(),
            ),
            budgetDao = budgetDao,
            categoryDao = categoryDao,
            loanRecordDao = loanRecordDao,
            loanDao = loanDao,
            plannedPaymentRuleDao = plannedPaymentDao,
            transactionDao = transactionDao,
            transactionWriter = transactionDao,
            settingsDao = settingsDao,
            categoryWriter = categoryDao,
            settingsWriter = settingsDao,
            budgetWriter = budgetDao,
            loanWriter = loanDao,
            loanRecordWriter = loanRecordDao,
            plannedPaymentRuleWriter = plannedPaymentDao,

            context = mockk(relaxed = true),
            sharedPrefs = mockk(relaxed = true),
            json = KotlinxSerializationModule.provideJson(),
            dispatchersProvider = TestDispatchersProvider,
            fileSystem = mockk(relaxed = true),
            dataObserver = DataObserver(),
            tagsReader = tagDao,
            tagsWriter = tagDao,
            tagAssociationReader = tagAssociationDao,
            tagAssociationWriter = tagAssociationDao
        )
    }

    private suspend fun backupTestCase(backupVersion: String) {
        // given
        val originalBackupUseCase = newBackupDataUseCase()
        val backupJsonData = testResource("backups/$backupVersion.json")
            .readText(Charsets.UTF_16)

        // when
        val importedDataRes = originalBackupUseCase.importJson(backupJsonData, onProgress = {})

        // then
        importedDataRes.accountsImported shouldBeGreaterThan 0
        importedDataRes.transactionsImported shouldBeGreaterThan 0
        importedDataRes.categoriesImported shouldBeGreaterThan 0
        importedDataRes.failedRows.size shouldBe 0

        // Also - exporting and re-importing the data should work
        // given
        val exportedJson = originalBackupUseCase.generateJsonBackup()

        // when
        val freshBackupUseCase = newBackupDataUseCase()
        val reImportedDataRes = freshBackupUseCase.importJson(exportedJson, onProgress = {})
        // then
        reImportedDataRes shouldBe importedDataRes

        // Finally, exporting again should yield the same result
        freshBackupUseCase.generateJsonBackup() shouldBe exportedJson
    }

    @Test
    fun `backup compatibility with 450 (150)`() = runTest {
        backupTestCase("450-150")
    }

    @Test
    fun `accounts sharing a name inside a backup stay separate`() = runTest {
        val categoryDao = FakeCategoryDao()
        categoryDao.save(CategoryEntity(name = "Food", color = 0))
        val accountDao = FakeAccountDao()
        val backup = IvyWalletCompleteData(
            accounts = listOf(
                AccountEntity(name = "Cash", currency = "USD", color = 0),
                AccountEntity(name = "Cash", currency = "EUR", color = 0),
            )
        )

        newBackupDataUseCase(accountDao = accountDao, categoryDao = categoryDao)
            .importJson(KotlinxSerializationModule.provideJson().encodeToString(backup))

        accountDao.findAll().size shouldBe 2
    }

    @Test
    fun `a JSON without settings keeps the current settings`() = runTest {
        val settingsDao = FakeSettingsDao()
        settingsDao.save(SettingsEntity(Theme.DARK, "EUR", 0.0, "me"))

        newBackupDataUseCase(settingsDao = settingsDao).importJson("{}")

        settingsDao.findAll().size shouldBe 1
    }

    @Test
    fun `an account without a currency takes the restored base currency`() = runTest {
        val settingsDao = FakeSettingsDao()
        settingsDao.save(SettingsEntity(Theme.AUTO, "USD", 0.0, ""))
        val accountDao = FakeAccountDao()
        val backup = IvyWalletCompleteData(
            accounts = listOf(AccountEntity(name = "Cash", currency = null, color = 0)),
            settings = listOf(SettingsEntity(Theme.AUTO, "EUR", 0.0, "")),
        )

        newBackupDataUseCase(accountDao = accountDao, settingsDao = settingsDao)
            .importJson(KotlinxSerializationModule.provideJson().encodeToString(backup))

        accountDao.findAll().single().currency shouldBe "EUR"
    }

    @Test
    fun `a skipped planned payment stays skipped after a restore`() = runTest {
        val skipped = TransactionEntity(
            accountId = UUID.randomUUID(),
            type = TransactionType.EXPENSE,
            amount = 10.0,
            dateTime = Instant.ofEpochMilli(1_000),
            paidForDateTime = Instant.ofEpochMilli(1_000),
            recurringRuleId = UUID.randomUUID(),
            isSynced = false,
            isDeleted = true,
        )
        val original = FakeTransactionDao()
        original.save(skipped)
        val json = newBackupDataUseCase(transactionDao = original).generateJsonBackup()

        val restored = FakeTransactionDao()
        val result = newBackupDataUseCase(transactionDao = restored).importJson(json)

        restored.findByIsSyncedAndIsDeleted(synced = false, deleted = true) shouldBe listOf(skipped)
        result.transactionsImported shouldBe 0
    }
}
