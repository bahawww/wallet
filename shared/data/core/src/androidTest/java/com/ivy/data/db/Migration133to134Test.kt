package com.ivy.data.db

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ivy.data.db.migration.Migration133to134_Wallet3
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** androidTest of shared/data/core. The helper also compares the tables with schema 134. */
@RunWith(AndroidJUnit4::class)
class Migration133to134Test {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        IvyRoomDatabase::class.java,
        listOf(IvyRoomDatabase.DeleteSEMigration()),
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    fun keepsTheDataOfVersion133() {
        helper.createDatabase(TestDb, 133).apply {
            execSQL("INSERT INTO savings_goals VALUES ('Laptop', 6000000.5, 20818, '$Account', -5, 'laptop')")
            execSQL("INSERT INTO savings_goals VALUES ('Umrah', 5000000, NULL, '$Other', NULL, NULL)")
            execSQL(
                "INSERT INTO loans (name, amount, type, color, orderNum, accountId, isSynced, isDeleted, id) " +
                    "VALUES ('Raka', 500000, 'LEND', 7, 2.0, '$Account', 0, 0, 'loan')"
            )
            execSQL(
                "INSERT INTO categories (name, color, icon, orderNum, isSynced, isDeleted, id) " +
                    "VALUES ('Makan', 3, 'food', 1.0, 1, 0, 'cat')"
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(TestDb, 134, true, Migration133to134_Wallet3())

        db.query(
            "SELECT name, amount, deadlineEpochDay, accountId, color, icon, id, saved, orderNum " +
                "FROM savings_goals ORDER BY name"
        ).use {
            it.count shouldBe 2
            it.moveToFirst()
            // getString rounds a REAL: 6e+06
            it.getDouble(1) shouldBe 6_000_000.5
            listOf(0, 2, 3, 4, 5, 6).map(it::getString) shouldBe
                listOf("Laptop", "20818", Account, "-5", "laptop", Account)
            it.isNull(7) shouldBe true
            it.getInt(8) shouldBe 0
        }
        db.query("SELECT name, amount, installments, dueMonth, dueDay FROM loans").use {
            it.moveToFirst() shouldBe true
            it.getString(0) shouldBe "Raka"
            it.getDouble(1) shouldBe 500_000.0
            it.getInt(2) shouldBe 1
            it.isNull(3) shouldBe true
            it.isNull(4) shouldBe true
        }
        db.query("SELECT name, icon, type FROM categories").use {
            it.moveToFirst() shouldBe true
            it.getString(1) shouldBe "food"
            it.isNull(2) shouldBe true
        }
        // Two goals of one account were not possible before
        db.execSQL("INSERT INTO savings_goals (name, amount, accountId, id) VALUES ('Baru', 1, '$Account', 'new')")
        db.close()
    }

    private companion object {
        const val TestDb = "migration-133-134"
        const val Account = "0a1b2c3d-0000-4000-8000-000000000001"
        const val Other = "0a1b2c3d-0000-4000-8000-000000000002"
    }
}
