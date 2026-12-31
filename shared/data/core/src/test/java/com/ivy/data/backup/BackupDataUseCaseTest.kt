package com.ivy.data.backup

import android.content.Context
import com.ivy.data.file.FileSystem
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
import com.ivy.data.db.entity.SavingsGoalEntity
import com.ivy.data.db.entity.TransactionTemplateEntity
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
import com.ivy.data.db.dao.fake.FakeSavingsGoalDao
import com.ivy.data.db.dao.fake.FakeSettingsDao
import com.ivy.data.db.dao.fake.FakeTagAssociationDao
import com.ivy.data.db.dao.fake.FakeTagDao
import com.ivy.data.db.dao.fake.FakeTransactionDao
import com.ivy.data.db.dao.fake.FakeTransactionTemplateDao
import com.ivy.data.db.entity.BudgetEntity
import com.ivy.data.model.IntervalType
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
import io.kotest.matchers.string.shouldNotContain
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.io.path.createTempDirectory

class BackupDataUseCaseTest {
    internal fun newBackupDataUseCase(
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
        savingsGoalDao: FakeSavingsGoalDao = FakeSavingsGoalDao(),
        transactionTemplateDao: FakeTransactionTemplateDao = FakeTransactionTemplateDao(),
        accountRepository: AccountRepository = accountRepository(accountDao, settingsDao),
        sharedPrefs: SharedPrefs = mockk(relaxed = true),
        databaseTransaction: DatabaseTransaction = DatabaseTransaction { it() },
        context: Context = mockk(relaxed = true) {
            every { cacheDir } returns createTempDirectory().toFile()
        },
        fileSystem: FileSystem = mockk(relaxed = true),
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

            context = context,
            sharedPrefs = sharedPrefs,
            json = KotlinxSerializationModule.provideJson(),
            dispatchersProvider = TestDispatchersProvider,
            fileSystem = fileSystem,
            dataObserver = DataObserver(),
            tagsReader = tagDao,
            tagsWriter = tagDao,
            tagAssociationReader = tagAssociationDao,
            tagAssociationWriter = tagAssociationDao,
            savingsGoalDao = savingsGoalDao,
            savingsGoalWriter = savingsGoalDao,
            transactionTemplateDao = transactionTemplateDao,
            transactionTemplateWriter = transactionTemplateDao,
            databaseTransaction = databaseTransaction,
            timeProvider = mockk { every { utcNow() } returns Instant.ofEpochMilli(NOW) },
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
    fun `an old backup with the AMOLED theme restores dark with the switch on`() = runTest {
        val settingsDao = FakeSettingsDao()
        val sharedPrefs = mockk<SharedPrefs>(relaxed = true)
        val backup = IvyWalletCompleteData(
            settings = listOf(SettingsEntity(Theme.AMOLED_DARK, "EUR", 0.0, "me")),
        )

        newBackupDataUseCase(settingsDao = settingsDao, sharedPrefs = sharedPrefs)
            .importJson(KotlinxSerializationModule.provideJson().encodeToString(backup))

        settingsDao.findAll().single().theme shouldBe Theme.DARK
        verify { sharedPrefs.putBoolean(SharedPrefs.AMOLED_DARK_MODE, true) }
    }

    @Test
    fun `the AMOLED switch is part of the backup`() = runTest {
        val original = mockk<SharedPrefs>(relaxed = true)
        every { original.getBoolean(SharedPrefs.AMOLED_DARK_MODE, false) } returns true
        val json = newBackupDataUseCase(sharedPrefs = original).generateJsonBackup()
        val restored = mockk<SharedPrefs>(relaxed = true)

        newBackupDataUseCase(sharedPrefs = restored).importJson(json)

        verify { restored.putBoolean(SharedPrefs.AMOLED_DARK_MODE, true) }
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
        val accountDao = FakeAccountDao()
        val savingsGoalDao = FakeSavingsGoalDao()
        val originalUseCase = newBackupDataUseCase(accountDao = accountDao, savingsGoalDao = savingsGoalDao)
        originalUseCase.importJson(testResource("backups/450-150.json").readText(Charsets.UTF_16))
        savingsGoalDao.save(SavingsGoalEntity("Laptop", 1.0, accountId = accountDao.findAll().first().id))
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
        verify(exactly = 13) { sharedPrefs.putBoolean(any(), any()) }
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

    @Test
    fun `savings goals survive a backup and a restore`() = runTest {
        val accountDao = FakeAccountDao()
        val savingsGoalDao = FakeSavingsGoalDao()
        val emergency = AccountEntity(name = "Dana Darurat", currency = "IDR", color = 0)
        val laptop = AccountEntity(name = "Laptop", currency = "IDR", color = 0)
        accountDao.saveMany(listOf(emergency, laptop))
        val goals = listOf(
            SavingsGoalEntity("Emergency", 12_000_000.5, deadlineEpochDay = null, emergency.id),
            SavingsGoalEntity(
                name = "New laptop",
                amount = 9_000_000.0,
                deadlineEpochDay = 20_818,
                accountId = laptop.id,
                color = -12_345_678,
                icon = "programming",
            ),
        )
        savingsGoalDao.saveMany(goals)
        val json = newBackupDataUseCase(accountDao = accountDao, savingsGoalDao = savingsGoalDao)
            .generateJsonBackup()

        val restored = FakeSavingsGoalDao()
        newBackupDataUseCase(savingsGoalDao = restored).importJson(json)

        restored.findAll() shouldBe goals
    }

    @Test
    fun `savings goals of an older backup have no color and no icon`() = runTest {
        val account = AccountEntity(name = "Laptop", currency = "IDR", color = 0)
        val goal = SavingsGoalEntity(
            name = "New laptop",
            amount = 9_000_000.0,
            accountId = account.id,
            color = -12_345_678,
            icon = "programming",
        )
        val json = backupOf(listOf(account), listOf(goal))
        val newFields = Regex(""","(color|icon)":(-12345678|"programming")""")
        newFields.findAll(json).count() shouldBe 2

        val restored = FakeSavingsGoalDao()
        newBackupDataUseCase(savingsGoalDao = restored).importJson(json.replace(newFields, ""))

        restored.findAll() shouldBe listOf(goal.copy(color = null, icon = null))
    }

    @Test
    fun `budgets of an older backup are monthly and carry nothing over`() = runTest {
        val budgetDao = FakeBudgetDao()
        val budget = BudgetEntity(
            name = "Food",
            amount = 100.0,
            categoryIdsSerialized = null,
            accountIdsSerialized = null,
            orderId = 0.0,
            period = IntervalType.WEEK,
            rolloverSince = 20_000,
            rolloverBase = 7.5,
        )
        budgetDao.save(budget)
        val json = newBackupDataUseCase(budgetDao = budgetDao).generateJsonBackup()
        val newFields = Regex(""","(period|rolloverSince|rolloverBase)":("WEEK"|[0-9.]+)""")
        newFields.findAll(json).count() shouldBe 3

        val restored = FakeBudgetDao()
        newBackupDataUseCase(budgetDao = restored).importJson(json.replace(newFields, ""))

        restored.findAll() shouldBe listOf(
            budget.copy(period = IntervalType.MONTH, rolloverSince = null, rolloverBase = 0.0)
        )
    }

    @Test
    fun `templates are restored only when their accounts exist`() = runTest {
        val accountDao = FakeAccountDao()
        val cash = AccountEntity(name = "Cash", currency = "IDR", color = 0)
        val wallet = AccountEntity(name = "GoPay", currency = "IDR", color = 0)
        accountDao.saveMany(listOf(cash, wallet))
        val coffee = TransactionTemplateEntity(
            title = "Kopi",
            type = TransactionType.EXPENSE,
            amount = 18_000.0,
            accountId = wallet.id,
            categoryId = UUID.randomUUID(),
            id = UUID.randomUUID(),
        )
        val topUp = coffee.copy(
            title = null,
            type = TransactionType.TRANSFER,
            accountId = cash.id,
            toAccountId = wallet.id,
            toAmount = 100_000.0,
            orderNum = 1.0,
            id = UUID.randomUUID(),
        )
        val templates = FakeTransactionTemplateDao()
        templates.saveMany(
            listOf(
                coffee,
                topUp,
                coffee.copy(accountId = UUID.randomUUID(), id = UUID.randomUUID()),
                topUp.copy(toAccountId = UUID.randomUUID(), id = UUID.randomUUID()),
            )
        )
        val json = newBackupDataUseCase(accountDao = accountDao, transactionTemplateDao = templates)
            .generateJsonBackup()

        val restored = FakeTransactionTemplateDao()
        newBackupDataUseCase(transactionTemplateDao = restored).importJson(json)

        restored.findAll() shouldBe listOf(coffee, topUp)
    }

    @Test
    fun `a backup without savings goals can still be restored`() = runTest {
        val accountDao = FakeAccountDao()
        val savingsGoalDao = FakeSavingsGoalDao()
        val existing = AccountEntity(name = "Savings", currency = "IDR", color = 0)
        val goal = SavingsGoalEntity("Laptop", 9_000_000.0, accountId = existing.id)
        accountDao.save(existing)
        savingsGoalDao.save(goal)
        val oldBackup = backupWithOneAccount()
        oldBackup shouldNotContain "savingsGoals"

        newBackupDataUseCase(accountDao = accountDao, savingsGoalDao = savingsGoalDao)
            .importJson(oldBackup)

        accountDao.findAll().map { it.name } shouldBe listOf("Savings", "Cash")
        savingsGoalDao.findAll() shouldBe listOf(goal)
    }

    @Test
    fun `a goal follows its account when the restore matches it by name`() = runTest {
        val accountDao = FakeAccountDao()
        val savingsGoalDao = FakeSavingsGoalDao()
        val existing = AccountEntity(name = "Dana Darurat", currency = "IDR", color = 0)
        accountDao.save(existing)
        savingsGoalDao.save(SavingsGoalEntity("Old", 1.0, accountId = existing.id))
        val inBackup = existing.copy(id = UUID.randomUUID())
        val goal = SavingsGoalEntity("Emergency", 12_000_000.0, accountId = inBackup.id)

        newBackupDataUseCase(accountDao = accountDao, savingsGoalDao = savingsGoalDao)
            .importJson(backupOf(listOf(inBackup), listOf(goal)))

        accountDao.findAll().single().id shouldBe existing.id
        savingsGoalDao.findAll() shouldBe listOf(goal.copy(accountId = existing.id, id = existing.id))
    }

    @Test
    fun `a goal is restored only when its account exists`() = runTest {
        val accountDao = FakeAccountDao()
        val savingsGoalDao = FakeSavingsGoalDao()
        val existing = AccountEntity(name = "Savings", currency = "IDR", color = 0)
        accountDao.save(existing)
        // The restore drops an account without a name
        val dropped = AccountEntity(name = " ", currency = "IDR", color = 0)
        val goal = SavingsGoalEntity("Laptop", 9_000_000.0, accountId = existing.id)
        val goals = listOf(
            goal,
            goal.copy(accountId = dropped.id),
            goal.copy(accountId = UUID.randomUUID()),
        )

        newBackupDataUseCase(accountDao = accountDao, savingsGoalDao = savingsGoalDao)
            .importJson(backupOf(listOf(dropped), goals))

        savingsGoalDao.findAll() shouldBe listOf(goal)
    }

    private fun backupOf(accounts: List<AccountEntity>, goals: List<SavingsGoalEntity>): String =
        KotlinxSerializationModule.provideJson()
            .encodeToString(IvyWalletCompleteData(accounts = accounts, savingsGoals = goals))

    private fun backupWithOneAccount(): String = KotlinxSerializationModule.provideJson().encodeToString(
        IvyWalletCompleteData(
            accounts = listOf(AccountEntity(name = "Cash", currency = "USD", color = 0)),
            sharedPrefs = hashMapOf(SharedPrefs.APP_LOCK_ENABLED to "true"),
        )
    )

    companion object {
        const val NOW = 1_800_000_000_000L
    }
}
