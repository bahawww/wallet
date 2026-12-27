package com.ivy.data.db.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** The key of a goal was its account. SQLite can't change a key, so the table is built again. */
@Suppress("MagicNumber", "ClassNaming")
class Migration133to134_Wallet3 : Migration(133, 134) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `savings_goals_new` (`name` TEXT NOT NULL, " +
                "`amount` REAL NOT NULL, `deadlineEpochDay` INTEGER, `accountId` TEXT NOT NULL, " +
                "`color` INTEGER, `icon` TEXT, `id` TEXT NOT NULL, `saved` REAL, " +
                "`orderNum` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`id`))"
        )
        db.execSQL(
            "INSERT INTO `savings_goals_new` (`name`, `amount`, `deadlineEpochDay`, `accountId`, " +
                "`color`, `icon`, `id`, `saved`, `orderNum`) SELECT `name`, `amount`, " +
                "`deadlineEpochDay`, `accountId`, `color`, `icon`, `accountId`, NULL, 0 FROM `savings_goals`"
        )
        db.execSQL("DROP TABLE `savings_goals`")
        db.execSQL("ALTER TABLE `savings_goals_new` RENAME TO `savings_goals`")

        db.execSQL("ALTER TABLE `loans` ADD COLUMN `installments` INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE `loans` ADD COLUMN `dueMonth` INTEGER")
        db.execSQL("ALTER TABLE `loans` ADD COLUMN `dueDay` INTEGER")

        db.execSQL("ALTER TABLE `categories` ADD COLUMN `type` TEXT")
    }
}
