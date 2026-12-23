package com.ivy.data.backup

import java.util.UUID
import java.time.Instant
import com.ivy.data.db.entity.TransactionEntity
import com.ivy.base.model.TransactionType
import com.ivy.base.TestDispatchersProvider
import com.ivy.base.di.KotlinxSerializationModule
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.Theme
import com.ivy.data.db.entity.AccountEntity
import com.ivy.data.db.entity.CategoryEntity
import com.ivy.data.db.entity.SettingsEntity
import kotlinx.serialization.encodeToString
import com.ivy.data.DataObserver
import com.ivy.data.db.DatabaseTransaction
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
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import io.mockk.mockk
import io.mockk.verify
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
        tagAssociationDao: FakeTagAssociationDao = FakeTagAssociationDao(),
        accountRepository: AccountRepository = accountRepository(accountDao, settingsDao),
        sharedPrefs: SharedPrefs = mockk(relaxed = true),
        databaseTransaction: DatabaseTransaction = DatabaseTransaction { it() },
    ): BackupDataUseCase {
        return BackupDataUseCase(
            accountDao = accountDao,
            accountMapper = accountMapper(settingsDao),
            accountRepository = accountRepository,
            accountWriter = accountDao,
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
            sharedPrefs = sharedPrefs,
            json = KotlinxSerializationModule.provideJson(),
            dispatchersProvider = TestDispatchersProvider,
            fileSystem = mockk(relaxed = true),
            dataObserver = DataObserver(),
            tagsReader = tagDao,
            tagsWriter = tagDao,
            tagAssociationReader = tagAssociationDao,
            tagAssociationWriter = tagAssociationDao,
            databaseTransaction = databaseTransaction,
        )
    }

    private fun accountMapper(settingsDao: FakeSettingsDao) = AccountMapper(
        CurrencyRepository(
            settingsDao = settingsDao,
            writeSettingsDao = settingsDao,
            dispatchersProvider = TestDispatchersProvider,
        )
    )

    private fun accountRepository(
        accountDao: FakeAccountDao,
        settingsDao: FakeSettingsDao = FakeSettingsDao(),
    ) = AccountRepository(
        accountDao = accountDao,
        writeAccountDao = accountDao,
        mapper = accountMapper(settingsDao),
        dispatchersProvider = TestDispatchersProvider,
        memoFactory = fakeRepositoryMemoFactory(),
    )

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

    @Test
    fun `a restore writes everything inside one transaction and the preferences after it`() = runTest {
        val originalUseCase = newBackupDataUseCase()
        originalUseCase.importJson(testResource("backups/450-150.json").readText(Charsets.UTF_16))
        val backupJson = originalUseCase.generateJsonBackup()
        val sharedPrefs = mockk<SharedPrefs>(relaxed = true)
        var transactions = 0
        val useCase = newBackupDataUseCase(
            sharedPrefs = sharedPrefs,
            databaseTransaction = { transactions++ },
        )
        val emptyJson = useCase.generateJsonBackup()

        // This transaction skips its block, so whatever is saved was written outside of it
        useCase.importJson(backupJson)

        transactions shouldBe 1
        useCase.generateJsonBackup() shouldBe emptyJson
        verify(exactly = 4) { sharedPrefs.putBoolean(any(), any()) }
    }

    @Test
    fun `a failed restore throws and leaves no trace in the memo and the preferences`() = runTest {
        val accountDao = FakeAccountDao()
        val accountRepository = accountRepository(accountDao)
        accountRepository.findAll() shouldBe emptyList()
        val sharedPrefs = mockk<SharedPrefs>(relaxed = true)
        val useCase = newBackupDataUseCase(
            accountDao = accountDao,
            accountRepository = accountRepository,
            sharedPrefs = sharedPrefs,
            databaseTransaction = { block ->
                block()
                accountDao.deleteAll()
                error("rolled back")
            },
        )

        shouldThrow<IllegalStateException> { useCase.importJson(backupWithOneAccount()) }

        accountRepository.findAll() shouldBe emptyList()
        verify(exactly = 0) { sharedPrefs.putBoolean(any(), any()) }
    }

    @Test
    fun `restored accounts are visible in an already loaded repository`() = runTest {
        val accountDao = FakeAccountDao()
        val accountRepository = accountRepository(accountDao)
        accountRepository.findAll() shouldBe emptyList()

        newBackupDataUseCase(accountDao = accountDao, accountRepository = accountRepository)
            .importJson(backupWithOneAccount())

        accountRepository.findAll().single().name.value shouldBe "Cash"
    }

    @Test
    fun `an imported backup forgets which budget alerts were seen`() = runTest {
        val sharedPrefs = mockk<SharedPrefs>(relaxed = true)

        newBackupDataUseCase(sharedPrefs = sharedPrefs).importJson(backupWithOneAccount())

        verify { sharedPrefs.remove(SharedPrefs.BUDGET_ALERTS_SEEN) }
    }

    private fun backupWithOneAccount(): String = KotlinxSerializationModule.provideJson().encodeToString(
        IvyWalletCompleteData(
            accounts = listOf(AccountEntity(name = "Cash", currency = "USD", color = 0)),
            sharedPrefs = hashMapOf(SharedPrefs.APP_LOCK_ENABLED to "true"),
        )
    )
}
