package com.ivy.data.db.dao.read

import androidx.room.Dao
import androidx.room.Query
import com.ivy.data.db.entity.SavingsGoalEntity

@Dao
interface SavingsGoalDao {
    @Query("SELECT * FROM savings_goals ORDER BY orderNum, name COLLATE NOCASE ASC")
    suspend fun findAll(): List<SavingsGoalEntity>
}
