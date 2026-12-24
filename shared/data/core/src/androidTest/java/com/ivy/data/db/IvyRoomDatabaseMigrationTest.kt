package com.ivy.data.db

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ivy.data.db.migration.Migration123to124_LoanIncludeDateTime
import com.ivy.data.db.migration.Migration124to125_LoanEditDateTime
import com.ivy.data.db.migration.Migration126to127_LoanRecordType
import com.ivy.data.db.migration.Migration129to130_LoanIncludeNote
import com.ivy.data.db.migration.Migration130to131_SavingsGoals
import com.ivy.data.db.migration.Migration131to132_TemplatesAndBudgetPeriod
import com.ivy.data.db.migration.Migration132to133_SavingsGoalLook
import com.ivy.data.model.LoanType
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class IvyRoomDatabaseMigrationTest {

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        IvyRoomDatabase::class.java,
        listOf(IvyRoomDatabase.DeleteSEMigration()),
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    fun migrate132to133_SavingsGoalLook() {
        // given
        val accountId = UUID.randomUUID().toString()
        helper.createDatabase(TestDb, 132).apply {
            execSQL(
                "INSERT INTO savings_goals (name, amount, deadlineEpochDay, accountId) VALUES (?, ?, ?, ?)",
                arrayOf<Any?>("Laptop", 9_000_000.5, 20_818, accountId)
            )
            close()
        }

        // when
        val newDb = helper.runMigrationsAndValidate(
            TestDb,
            133,
            true,
            Migration132to133_SavingsGoalLook()
        )

        // then
        newDb.query("SELECT name, amount, deadlineEpochDay, accountId, color, icon FROM savings_goals").use {
            it.count shouldBe 1
            it.moveToFirst() shouldBe true
            it.getString(0) shouldBe "Laptop"
            it.getDouble(1) shouldBe 9_000_000.5
            it.getLong(2) shouldBe 20_818L
            it.getString(3) shouldBe accountId
            it.isNull(4) shouldBe true
            it.isNull(5) shouldBe true
        }
        newDb.execSQL(
            "UPDATE savings_goals SET color = ?, icon = ? WHERE accountId = ?",
            arrayOf<Any?>(-12_345_678, "programming", accountId)
        )
        newDb.query("SELECT color, icon FROM savings_goals").use {
            it.moveToFirst() shouldBe true
            it.getInt(0) shouldBe -12_345_678
            it.getString(1) shouldBe "programming"
        }
        newDb.close()
    }

    @Test
    fun migrate131to132_TemplatesAndBudgetPeriod() {
        // given
        val budgetId = UUID.randomUUID().toString()
        val accountId = UUID.randomUUID().toString()
        val templateId = UUID.randomUUID().toString()
        helper.createDatabase(TestDb, 131).apply {
            execSQL(
                "INSERT INTO budgets (name, amount, categoryIdsSerialized, accountIdsSerialized, " +
                    "isSynced, isDeleted, orderId, id) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                arrayOf<Any?>("Makan", 1_500_000.5, null, accountId, 0, 0, 3.0, budgetId)
            )
            close()
        }

        // when
        val newDb = helper.runMigrationsAndValidate(
            TestDb,
            132,
            true,
            Migration131to132_TemplatesAndBudgetPeriod()
        )

        // then
        newDb.query(
            "SELECT name, amount, accountIdsSerialized, orderId, id, period, rolloverSince, rolloverBase FROM budgets"
        ).use {
            it.count shouldBe 1
            it.moveToFirst() shouldBe true
            it.getString(0) shouldBe "Makan"
            it.getDouble(1) shouldBe 1_500_000.5
            it.getString(2) shouldBe accountId
            it.getDouble(3) shouldBe 3.0
            it.getString(4) shouldBe budgetId
            it.getString(5) shouldBe "MONTH"
            it.isNull(6) shouldBe true
            it.getDouble(7) shouldBe 0.0
        }
        newDb.execSQL(
            "INSERT INTO transaction_templates (title, type, amount, accountId, orderNum, id) " +
                "VALUES (?, ?, ?, ?, ?, ?)",
            arrayOf<Any?>("Kopi", "EXPENSE", 18_000.0, accountId, 0.0, templateId)
        )
        newDb.query("SELECT title, amount, toAccountId, id FROM transaction_templates").use {
            it.moveToFirst() shouldBe true
            it.getString(0) shouldBe "Kopi"
            it.getDouble(1) shouldBe 18_000.0
            it.isNull(2) shouldBe true
            it.getString(3) shouldBe templateId
        }
        newDb.close()
    }

    @Test
    fun migrate130to131_SavingsGoals() {
        // given
        val accountId = UUID.randomUUID().toString()
        helper.createDatabase(TestDb, 130).apply {
            val insertSql = """
                INSERT INTO accounts (name, currency, color, icon, orderNum, includeInBalance, isSynced, isDeleted, id)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?);
            """.trimIndent()
            compileStatement(insertSql).apply {
                bindString(1, "Dana Darurat")
                bindString(2, "IDR")
                bindLong(3, -12_345_678)
                bindString(4, "ic_vue_money_wallet")
                bindDouble(5, 2.0)
                bindLong(6, 1)
                bindLong(7, 1)
                bindLong(8, 0)
                bindString(9, accountId)
            }.executeInsert()
            close()
        }

        // when
        val newDb = helper.runMigrationsAndValidate(
            TestDb,
            131,
            true,
            Migration130to131_SavingsGoals()
        )

        // then
        newDb.query(
            "SELECT name, currency, color, icon, orderNum, includeInBalance, isSynced, isDeleted, id FROM accounts"
        ).use {
            it.count shouldBe 1
            it.moveToFirst() shouldBe true
            it.getString(0) shouldBe "Dana Darurat"
            it.getString(1) shouldBe "IDR"
            it.getLong(2) shouldBe -12_345_678L
            it.getString(3) shouldBe "ic_vue_money_wallet"
            it.getDouble(4) shouldBe 2.0
            it.getLong(5) shouldBe 1L
            it.getLong(6) shouldBe 1L
            it.getLong(7) shouldBe 0L
            it.getString(8) shouldBe accountId
        }
        newDb.execSQL(
            "INSERT INTO savings_goals (name, amount, deadlineEpochDay, accountId) VALUES (?, ?, ?, ?)",
            arrayOf<Any?>("Emergency", 12_000_000.5, null, accountId)
        )
        newDb.query("SELECT name, amount, deadlineEpochDay, accountId FROM savings_goals").use {
            it.moveToFirst() shouldBe true
            it.getString(0) shouldBe "Emergency"
            it.getDouble(1) shouldBe 12_000_000.5
            it.isNull(2) shouldBe true
            it.getString(3) shouldBe accountId
        }
        newDb.close()
    }

    @Test
    fun migrate129to130_LoanIncludeNote() {
        helper.createDatabase(TestDb, 129).apply {
            val insertSql = """
                INSERT INTO loans (name, amount, type, color, icon, orderNum, accountId, isSynced, isDeleted, dateTime, id) 
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?);
            """.trimIndent()

            val preparedStatement = compileStatement(insertSql).apply {
                // Bind values
                bindString(1, "Loan 1")
                bindDouble(2, 123.50)
                bindString(3, LoanType.BORROW.name) // Assuming you store enum as name
                bindLong(4, 13)
                bindString(5, "ic")
                bindDouble(6, 3.14)
                bindString(7, UUID.randomUUID().toString())
                bindLong(8, 1)
                bindLong(9, 0)
                bindString(10, "")
                bindString(11, UUID.randomUUID().toString())
            }
            preparedStatement.executeInsert()
            close()
        }

        val newDb = helper.runMigrationsAndValidate(
            TestDb,
            130,
            true,
            Migration129to130_LoanIncludeNote()
        )

        newDb.query("SELECT * FROM loans").apply {
            moveToFirst() shouldBe true
            getString(0) shouldBe "Loan 1"
            getDouble(1) shouldBe 123.50
            getString(2) shouldBe LoanType.BORROW.name
        }
        newDb.close()
    }

    @Test
    fun migrate123to125_LoanDateTime() {
        // given
        helper.createDatabase(TestDb, 123).apply {
            // Database has schema version 1. Insert some data using SQL queries.
            // You can't use DAO classes because they expect the latest schema.
            val insertSql = """
                INSERT INTO loans (name, amount, type, color, icon, orderNum, accountId, isSynced, isDeleted, id) 
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?);
            """.trimIndent()

            // Assuming you have an instance of LoanEntity named loanEntity
            val preparedStatement = compileStatement(insertSql).apply {
                // Bind the values from your LoanEntity instance to the prepared statement
                bindString(1, "Loan 1")
                bindDouble(2, 123.50)
                bindString(3, LoanType.BORROW.name) // Assuming you store enum as name
                bindLong(4, 13)
                bindString(5, "ic")
                bindDouble(6, 3.14)
                bindString(7, UUID.randomUUID().toString())
                bindLong(8, 1)
                bindLong(9, 0)
                bindString(10, UUID.randomUUID().toString())
            }
            preparedStatement.executeInsert()
            close()
        }

        // when
        helper.runMigrationsAndValidate(
            TestDb,
            124,
            true,
            Migration123to124_LoanIncludeDateTime()
        )
        val newDb = helper.runMigrationsAndValidate(
            TestDb,
            125,
            true,
            Migration124to125_LoanEditDateTime()
        )

        // then
        newDb.query("SELECT * FROM loans").apply {
            moveToFirst() shouldBe true
            getString(0) shouldBe "Loan 1"
            getDouble(1) shouldBe 123.50
            getString(2) shouldBe LoanType.BORROW.name
        }
        newDb.close()
    }

    @Test
    fun migrate126to127_LoanRecordType() {
        // given
        val loanId = UUID.randomUUID().toString()
        val noteString = "here is your note"
        helper.createDatabase(TestDb, 126).apply {
            // Database has schema version 1. Insert some data using SQL queries.
            // You can't use DAO classes because they expect the latest schema.
            val insertSql = """
                INSERT INTO loan_records (loanId, amount, note, dateTime, interest, accountId, convertedAmount, isSynced, isDeleted, id) 
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?);
            """.trimIndent()
            // Assuming you have an instance of LoanRecordEntity named loanRecordEntity
            val preparedStatement = compileStatement(insertSql).apply {
                // Bind the values from your LoanRecordEntity instance to the prepared statement
                bindString(1, loanId)
                bindDouble(2, 123.50)
                bindString(3, noteString)
                bindString(4, "this will fail, LocalDateTimeNeeded")
                bindLong(5, 0) // interest
                bindString(6, UUID.randomUUID().toString())
                bindDouble(7, 3.14) // convertedAmount
                bindLong(8, 1)
                bindLong(9, 0)
                bindString(10, UUID.randomUUID().toString())
            }
            preparedStatement.executeInsert()
            close()
        }

        // when
        val newDb = helper.runMigrationsAndValidate(
            TestDb,
            127,
            true,
            Migration126to127_LoanRecordType()
        )

        // then
        newDb.query("SELECT * FROM loan_records").apply {
            moveToFirst() shouldBe true
            getString(0) shouldBe loanId
            getDouble(1) shouldBe 123.50
            getString(2) shouldBe noteString
            getString(10) shouldBe "DECREASE"
        }
        newDb.close()
    }

    @Test
    fun migrateAll() {
        // given:
        // Create earliest version of the database:
        // for Ivy Wallet versions below 106 are broken :/
        helper.createDatabase(TestDb, 106).apply {
            close()
        }

        // then:
        // Open latest version of the database.
        // Room validates and executes all migrations.
        Room.databaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext,
            IvyRoomDatabase::class.java,
            TestDb
        ).addMigrations(*IvyRoomDatabase.migrations()).build().apply {
            openHelper.writableDatabase.close()
        }
    }

    companion object {
        private const val TestDb = "migration-test"
    }
}