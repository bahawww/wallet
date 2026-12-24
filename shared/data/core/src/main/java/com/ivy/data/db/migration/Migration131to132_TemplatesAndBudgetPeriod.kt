package com.ivy.data.db.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Suppress("MagicNumber", "ClassNaming")
class Migration131to132_TemplatesAndBudgetPeriod : Migration(131, 132) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `budgets` ADD COLUMN `period` TEXT NOT NULL DEFAULT 'MONTH'")
        db.execSQL("ALTER TABLE `budgets` ADD COLUMN `rolloverSince` INTEGER")
        db.execSQL("ALTER TABLE `budgets` ADD COLUMN `rolloverBase` REAL NOT NULL DEFAULT 0")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `transaction_templates` (`title` TEXT, " +
                "`type` TEXT NOT NULL, `amount` REAL NOT NULL, `accountId` TEXT NOT NULL, " +
                "`toAccountId` TEXT, `toAmount` REAL, `categoryId` TEXT, `description` TEXT, " +
                "`orderNum` REAL NOT NULL, `id` TEXT NOT NULL, PRIMARY KEY(`id`))"
        )
    }
}
