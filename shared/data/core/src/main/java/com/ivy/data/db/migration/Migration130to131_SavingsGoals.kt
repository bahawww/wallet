package com.ivy.data.db.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Suppress("MagicNumber", "ClassNaming")
class Migration130to131_SavingsGoals : Migration(130, 131) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `savings_goals` (`name` TEXT NOT NULL, " +
                "`amount` REAL NOT NULL, `deadlineEpochDay` INTEGER, " +
                "`accountId` TEXT NOT NULL, PRIMARY KEY(`accountId`))"
        )
    }
}
