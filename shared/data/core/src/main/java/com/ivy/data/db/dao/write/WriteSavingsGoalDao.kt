package com.ivy.data.db.dao.write

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.ivy.data.db.entity.SavingsGoalEntity
import java.util.UUID

@Dao
interface WriteSavingsGoalDao {
    @Upsert
    suspend fun save(value: SavingsGoalEntity)

    @Upsert
    suspend fun saveMany(value: List<SavingsGoalEntity>)

    /** Changes nothing when the goal has a color by now, or is gone. */
    @Query("UPDATE savings_goals SET color = :color WHERE accountId = :accountId AND color IS NULL")
    suspend fun saveMissingColor(accountId: UUID, color: Int)

    @Query("DELETE FROM savings_goals WHERE accountId = :accountId")
    suspend fun deleteByAccountId(accountId: UUID)

    @Query("DELETE FROM savings_goals")
    suspend fun deleteAll()
}
