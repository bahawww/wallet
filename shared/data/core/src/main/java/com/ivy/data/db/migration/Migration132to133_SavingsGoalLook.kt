package com.ivy.data.db.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Suppress("MagicNumber", "ClassNaming")
class Migration132to133_SavingsGoalLook : Migration(132, 133) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `savings_goals` ADD COLUMN `color` INTEGER")
        db.execSQL("ALTER TABLE `savings_goals` ADD COLUMN `icon` TEXT")
    }
}
