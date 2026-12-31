package com.ivy.data.backup

import android.content.Context
import android.net.Uri
import arrow.core.Either
import com.ivy.base.di.KotlinxSerializationModule
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.Theme
import com.ivy.base.legacy.unzip
import com.ivy.base.model.LoanRecordType
import com.ivy.base.model.TransactionType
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
import com.ivy.data.db.entity.AccountEntity
import com.ivy.data.db.entity.BudgetEntity
import com.ivy.data.db.entity.CategoryEntity
import com.ivy.data.db.entity.LoanEntity
import com.ivy.data.db.entity.LoanRecordEntity
import com.ivy.data.db.entity.PlannedPaymentRuleEntity
import com.ivy.data.db.entity.SavingsGoalEntity
import com.ivy.data.db.entity.SettingsEntity
import com.ivy.data.db.entity.TagAssociationEntity
import com.ivy.data.db.entity.TagEntity
import com.ivy.data.db.entity.TransactionEntity
import com.ivy.data.db.entity.TransactionTemplateEntity
import com.ivy.data.file.FileSystem
import com.ivy.data.model.AccountId
import com.ivy.data.model.IntervalType
import com.ivy.data.model.LoanType
import com.ivy.data.model.openingId
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.Instant
import java.util.UUID

/** What 3.0 adds to a backup and to a restore. */
class Wallet3BackupTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private val json = KotlinxSerializationModule.provideJson()

    /** The database and the preferences of one phone. */
    private inner class Phone {
        val accounts = FakeAccountDao()
        val categories = FakeCategoryDao()
        val transactions = FakeTransactionDao()
        val rules = FakePlannedPaymentDao()
        val budgets = FakeBudgetDao()
        val settings = FakeSettingsDao()
        val loans = FakeLoanDao()
        val records = FakeLoanRecordDao()
        val tags = FakeTagDao()
        val associations = FakeTagAssociationDao()
        val goals = FakeSavingsGoalDao()
        val templates = FakeTransactionTemplateDao()
        val values = mutableMapOf<String, Any?>()
        val cache = temporary.newFolder()
        val fileSystem = mockk<FileSystem>()

        val useCase = BackupDataUseCaseTest().newBackupDataUseCase(
            accountDao = accounts,
            categoryDao = categories,
            transactionDao = transactions,
            plannedPaymentDao = rules,
            budgetDao = budgets,
            settingsDao = settings,
            loanDao = loans,
            loanRecordDao = records,
            tagDao = tags,
            tagAssociationDao = associations,
            savingsGoalDao = goals,
            transactionTemplateDao = templates,
            sharedPrefs = prefs(values),
            context = mockk<Context>(relaxed = true) { every { cacheDir } returns cache },
            fileSystem = fileSystem,
        )
    }

    private fun prefs(values: MutableMap<String, Any?>): SharedPrefs = mockk {
        every { has(any()) } answers { firstArg<String>() in values }
        every { getBoolean(any(), any()) } answers { values[firstArg()] as Boolean? ?: secondArg() }
        every { getInt(any(), any()) } answers { values[firstArg()] as Int? ?: secondArg() }
        every { getString(any(), any()) } answers {
            values[firstArg<String>()] as String? ?: secondArg<String?>()
        }
        every { putBoolean(any(), any()) } answers { values[firstArg()] = secondArg<Boolean>() }
        every { putInt(any(), any()) } answers { values[firstArg()] = secondArg<Int>() }
        every { putString(any(), any()) } answers { values[firstArg()] = secondArg<String?>() }
        every { remove(any()) } answers {
            values.remove(firstArg<String>())
            Unit
        }
    }

    private val cash = AccountEntity(name = "Cash", currency = "IDR", color = 0)

    private fun expense(account: AccountEntity, amount: Double = 100.0) = TransactionEntity(
        accountId = account.id,
        type = TransactionType.EXPENSE,
        amount = amount,
        dateTime = Instant.ofEpochMilli(2_000),
    )

    private fun opening(account: AccountEntity, amount: Double) = TransactionEntity(
        accountId = account.id,
        type = TransactionType.INCOME,
        amount = amount,
        title = "Saldo awal",
        dateTime = Instant.ofEpochMilli(1_000),
        id = openingId(AccountId(account.id)).value,
    )

    private val stoppedRule = PlannedPaymentRuleEntity(
        startDate = Instant.ofEpochMilli(1_000),
        intervalN = 1,
        intervalType = IntervalType.MONTH,
        oneTime = false,
        type = TransactionType.EXPENSE,
        accountId = cash.id,
        amount = 5.0,
        isDeleted = true,
    )

    @Test
    fun `a backup of version 2 reads with the defaults of version 3`() = runTest {
        val category = UUID.randomUUID()
        val loan = UUID.randomUUID()
        val backup = """{"accounts":[{"name":"Cash","currency":"IDR","color":0,"id":"${cash.id}"}],
            "categories":[{"name":"Food","color":0,"id":"$category"}],
            "loans":[{"name":"Car","amount":10.0,"type":"BORROW","id":"$loan"}],
            "savingsGoals":[{"name":"Laptop","amount":6000000.0,"accountId":"${cash.id}"}],
            "sharedPrefs":{"show_notifications":"false"}}"""
        val phone = Phone()
        phone.values[SharedPrefs.START_DATE_OF_MONTH] = 25
        phone.values[SharedPrefs.INTRO_PICK_PENDING] = true
        phone.values[SharedPrefs.ACCOUNTS_WITHOUT_BALANCE] = cash.id.toString()

        phone.useCase.importJson(backup)

        phone.goals.findAll() shouldBe listOf(
            SavingsGoalEntity(
                name = "Laptop",
                amount = 6_000_000.0,
                accountId = cash.id,
                id = cash.id,
                saved = null,
                orderNum = 0,
            )
        )
        phone.categories.findById(category)?.type.shouldBeNull()
        phone.loans.findById(loan)?.run {
            Triple(installments, dueMonth, dueDay)
        } shouldBe Triple(1, null, null)
        phone.values shouldBe mapOf(
            SharedPrefs.NOTIF_DAILY to false,
            SharedPrefs.NOTIF_BILLS to false,
            SharedPrefs.NOTIF_BUDGET to false,
            SharedPrefs.NOTIF_BACKUP to false,
            SharedPrefs.SHOW_NOTIFICATIONS to false,
            SharedPrefs.START_DATE_OF_MONTH to 25,
            SharedPrefs.INTRO_PICK_PENDING to false,
            SharedPrefs.ACCOUNTS_WITHOUT_BALANCE to "",
        )
    }

    @Test
    fun `the new columns and the stopped rules survive a backup and a restore`() = runTest {
        val original = Phone()
        original.accounts.save(cash)
        val category = CategoryEntity(name = "Salary", color = 0, type = TransactionType.INCOME)
        original.categories.save(category)
        val loan = LoanEntity(
            name = "Car",
            amount = 12.0,
            type = LoanType.BORROW,
            installments = 12,
            dueMonth = 2026 * 12,
            dueDay = 31,
        )
        original.loans.save(loan)
        val goals = listOf(
            SavingsGoalEntity("Laptop", 6.0, accountId = cash.id, saved = 2.0, orderNum = 1),
            SavingsGoalEntity(
                name = "Trip",
                amount = 5.0,
                accountId = cash.id,
                id = UUID.randomUUID(),
                saved = 5.0,
                orderNum = 2,
            ),
        )
        original.goals.saveMany(goals)
        original.rules.save(stoppedRule)
        original.transactions.save(opening(cash, 500.0))

        val restored = Phone()
        restored.useCase.importJson(original.useCase.generateJsonBackup())

        restored.goals.findAll() shouldBe goals
        restored.categories.findAll() shouldBe listOf(category)
        restored.loans.findAll() shouldBe listOf(loan)
        restored.rules.findStopped() shouldBe listOf(stoppedRule)
        restored.transactions.findAll() shouldBe listOf(opening(cash, 500.0))
    }

    @Test
    fun `the new switches go into a backup and the secrets of this phone do not`() = runTest {
        val original = Phone()
        val switches = mapOf<String, Any?>(
            SharedPrefs.HIDE_TOTAL_BALANCE to true,
            SharedPrefs.HIDE_ACCOUNT_BALANCES to true,
            SharedPrefs.START_DATE_OF_MONTH to 25,
            SharedPrefs.ACCOUNTS_OWN_ORDER to true,
            SharedPrefs.NOTIF_DAILY to false,
            SharedPrefs.NOTIF_BILLS to true,
            SharedPrefs.NOTIF_BUDGET to false,
            SharedPrefs.NOTIF_BACKUP to false,
            SharedPrefs.NOTIF_DAILY_MINUTE to 480,
            SharedPrefs.RATES_LIST to "USD,SGD",
        )
        original.values.putAll(switches)
        original.values[SharedPrefs.APP_LOCK_PIN] = "1234"
        original.values[SharedPrefs.LAST_BACKUP_AT] = 1L
        original.values[SharedPrefs.AUTO_BACKUP_FOLDER] = "content://folder"

        val backup = original.useCase.generateJsonBackup()
        val restored = Phone()
        restored.useCase.importJson(backup)

        backup shouldNotContain "app_lock_pin"
        backup shouldNotContain "last_backup_at"
        backup shouldNotContain "auto_backup"
        switches.forEach { (key, value) -> restored.values[key] shouldBe value }
        // One of the four is on
        restored.values[SharedPrefs.SHOW_NOTIFICATIONS] shouldBe true
    }

    @Test
    fun `old backups carrying hide_income restore without error and leave it ignored`() = runTest {
        val backup = IvyWalletCompleteData(
            sharedPrefs = hashMapOf(
                SharedPrefs.HIDE_INCOME to "true",
                SharedPrefs.HIDE_TOTAL_BALANCE to "true",
                SharedPrefs.HIDE_ACCOUNT_BALANCES to "false",
            ),
        )
        val phone = Phone()
        phone.values[SharedPrefs.HIDE_INCOME] = false

        phone.useCase.importJson(json.encodeToString(backup))

        phone.values[SharedPrefs.HIDE_INCOME] shouldBe false
        phone.values[SharedPrefs.HIDE_TOTAL_BALANCE] shouldBe true
        phone.values[SharedPrefs.HIDE_ACCOUNT_BALANCES] shouldBe false
    }

    @Test
    fun `an account of the same name ends up with one opening balance, also the second time`() =
        runTest {
            val phone = Phone()
            phone.accounts.save(cash)
            phone.transactions.save(opening(cash, 100.0))
            val inBackup = cash.copy(id = UUID.randomUUID())
            val spent = expense(inBackup)
            val backup = IvyWalletCompleteData(
                accounts = listOf(inBackup),
                transactions = listOf(opening(inBackup, 500.0), spent),
            )
            val expected = listOf(spent.copy(accountId = cash.id), opening(cash, 500.0))

            phone.useCase.restore(backup).addedTransactions shouldBe 1
            phone.transactions.findAll() shouldBe expected

            phone.useCase.restore(backup).addedTransactions shouldBe 0
            phone.transactions.findAll() shouldBe expected
            // The restore writes accounts through the mapper, which sets the sync flag
            phone.accounts.findAll() shouldBe listOf(cash.copy(isSynced = true))
        }

    @Test
    fun `two opening balances of one account in a backup become their sum`() = runTest {
        val phone = Phone()
        phone.accounts.save(cash)
        phone.transactions.save(opening(cash, 100.0))
        val bank = AccountEntity(name = "Bank", currency = "IDR", color = 0)
        val other = AccountEntity(name = "Other", currency = "IDR", color = 0)
        val earlier = Instant.ofEpochMilli(500)

        // As version 2.0 leaves it: the id still comes from the account the file was made with
        fun moved(account: AccountEntity, type: TransactionType, amount: Double) =
            opening(other.copy(id = UUID.randomUUID()), amount)
                .copy(accountId = account.id, type = type, dateTime = earlier)
        val backup = IvyWalletCompleteData(
            accounts = listOf(cash, bank),
            transactions = listOf(
                opening(cash, 500.0),
                moved(cash, TransactionType.EXPENSE, 200.0),
                moved(cash, TransactionType.INCOME, 999.0).copy(isDeleted = true),
                opening(bank, 30.0),
                moved(bank, TransactionType.EXPENSE, 80.5),
            ),
        )
        val expected = listOf(
            opening(cash, 300.0).copy(dateTime = earlier),
            opening(bank, 50.5).copy(type = TransactionType.EXPENSE, dateTime = earlier),
        )

        repeat(2) {
            phone.useCase.restore(backup)

            phone.transactions.findAll().shouldContainExactlyInAnyOrder(expected)
        }
    }

    @Test
    fun `an opening balance is not counted as an imported transaction`() = runTest {
        val backup = IvyWalletCompleteData(
            accounts = listOf(cash),
            transactions = listOf(opening(cash, 500.0), expense(cash)),
        )

        Phone().useCase.importJson(json.encodeToString(backup)).transactionsImported shouldBe 1
    }

    @Test
    fun `undoing a restore takes back what it brought and keeps what came after`() = runTest {
        val phone = Phone()
        val food = CategoryEntity(name = "Food", color = 1)
        val kept = expense(cash, 1.0)
        val goal = SavingsGoalEntity("Laptop", 6.0, accountId = cash.id, saved = 2.0, orderNum = 1)
        val settings = SettingsEntity(Theme.DARK, "USD", 0.0, "me")
        phone.accounts.save(cash)
        phone.categories.save(food)
        phone.transactions.save(kept)
        phone.goals.save(goal)
        phone.settings.save(settings)
        phone.values[SharedPrefs.HIDE_TOTAL_BALANCE] = false
        phone.values[SharedPrefs.ACCOUNTS_WITHOUT_BALANCE] = cash.id.toString()
        val valuesBefore = phone.values.toMap()

        val bank = AccountEntity(name = "Bank", currency = "IDR", color = 0)
        val brought = expense(bank)
        val tag = TagEntity(
            id = UUID.randomUUID(),
            name = "trip",
            description = null,
            color = 0,
            icon = null,
            orderNum = 0.0,
            dateTime = Instant.EPOCH,
            isDeleted = false,
            lastSyncedTime = Instant.EPOCH,
        )
        val loan = LoanEntity(name = "Car", amount = 12.0, type = LoanType.BORROW)
        val backup = IvyWalletCompleteData(
            accounts = listOf(bank),
            categories = listOf(food.copy(color = 2)),
            transactions = listOf(brought, kept.copy(amount = 9.0)),
            savingsGoals = listOf(goal.copy(saved = 6.0), goal.copy(id = UUID.randomUUID())),
            settings = listOf(settings.copy(currency = "EUR", id = UUID.randomUUID())),
            tags = listOf(tag),
            tagAssociations = listOf(TagAssociationEntity(tag.id, brought.id, Instant.EPOCH, false)),
            budgets = listOf(
                BudgetEntity(
                    name = "Food",
                    amount = 1.0,
                    categoryIdsSerialized = null,
                    accountIdsSerialized = null,
                    orderId = 0.0,
                )
            ),
            loans = listOf(loan),
            loanRecords = listOf(
                LoanRecordEntity(
                    loanId = loan.id,
                    amount = 1.0,
                    dateTime = Instant.EPOCH,
                    loanRecordType = LoanRecordType.DECREASE,
                )
            ),
            plannedPaymentRules = listOf(stoppedRule),
            transactionTemplates = listOf(
                TransactionTemplateEntity(
                    type = TransactionType.EXPENSE,
                    amount = 1.0,
                    accountId = bank.id,
                    id = UUID.randomUUID(),
                )
            ),
            sharedPrefs = hashMapOf(
                SharedPrefs.HIDE_TOTAL_BALANCE to "true",
                SharedPrefs.HIDE_INCOME to "true",
                SharedPrefs.NOTIF_DAILY to "true",
            ),
        )

        val undo = phone.useCase.restore(backup)

        undo.addedTransactions shouldBe 1
        undo.restoredIds["transactions"] shouldBe listOf(brought.id.toString(), kept.id.toString())
        undo.restoredIds["tags_association"] shouldBe listOf("${tag.id} ${brought.id}")

        val later = CategoryEntity(name = "Later", color = 0)
        phone.categories.save(later)
        phone.useCase.undoRestore(undo)

        phone.accounts.findAll() shouldBe listOf(cash)
        phone.categories.findAll().shouldContainExactlyInAnyOrder(food, later)
        phone.transactions.findAll() shouldBe listOf(kept)
        phone.goals.findAll() shouldBe listOf(goal)
        phone.settings.findAll() shouldBe listOf(settings)
        phone.tags.findAll().shouldBeEmpty()
        phone.associations.findAll().shouldBeEmpty()
        phone.budgets.findAll().shouldBeEmpty()
        phone.loans.findAll().shouldBeEmpty()
        phone.records.findAll().shouldBeEmpty()
        phone.rules.findStopped().shouldBeEmpty()
        phone.templates.findAll().shouldBeEmpty()
        phone.values shouldBe valuesBefore
        phone.cache.listFiles().orEmpty().toList().shouldBeEmpty()
    }

    @Test
    fun `a failed restore leaves no copy of the data behind`() = runTest {
        val cache = temporary.newFolder()
        val useCase = BackupDataUseCaseTest().newBackupDataUseCase(
            context = mockk(relaxed = true) { every { cacheDir } returns cache },
            databaseTransaction = { error("disk full") },
        )

        shouldThrow<IllegalStateException> { useCase.restore(IvyWalletCompleteData()) }

        cache.listFiles().orEmpty().toList().shouldBeEmpty()
    }

    @Test
    fun `reading a backup writes nothing and a file of something else is no backup`() = runTest {
        mockkStatic("com.ivy.base.legacy.ZipUtilsKt")
        try {
            every { unzip(any(), any(), any()) } throws IllegalStateException("not a ZIP")
            val phone = Phone()
            var content = json.encodeToString(IvyWalletCompleteData(accounts = listOf(cash)))
            every { phone.fileSystem.read(any(), any()) } answers { Either.Right(content) }
            val uri = mockk<Uri>()

            phone.useCase.readBackup(uri)?.accounts shouldBe listOf(cash)
            phone.accounts.findAll().shouldBeEmpty()

            listOf("", "{}", """{"name":"x"}""", "Date,Amount", """{"accounts":1}""").forEach {
                content = it
                phone.useCase.readBackup(uri).shouldBeNull()
            }
        } finally {
            unmockkStatic("com.ivy.base.legacy.ZipUtilsKt")
        }
    }
}
