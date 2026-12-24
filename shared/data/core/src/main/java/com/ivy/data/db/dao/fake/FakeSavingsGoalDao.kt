package com.ivy.data.db.dao.fake

import com.ivy.data.db.dao.read.SavingsGoalDao
import com.ivy.data.db.dao.write.WriteSavingsGoalDao
import com.ivy.data.db.entity.SavingsGoalEntity
import org.jetbrains.annotations.VisibleForTesting
import java.util.UUID

@VisibleForTesting
class FakeSavingsGoalDao : SavingsGoalDao, WriteSavingsGoalDao {
    private val goals = mutableMapOf<UUID, SavingsGoalEntity>()

    override suspend fun findAll(): List<SavingsGoalEntity> {
        return goals.values.sortedBy { it.name.lowercase() }
    }

    override suspend fun save(value: SavingsGoalEntity) {
        goals[value.accountId] = value
    }

    override suspend fun saveMany(value: List<SavingsGoalEntity>) {
        value.forEach { save(it) }
    }

    override suspend fun saveMissingColor(accountId: UUID, color: Int) {
        goals.computeIfPresent(accountId) { _, goal -> goal.copy(color = goal.color ?: color) }
    }

    override suspend fun deleteByAccountId(accountId: UUID) {
        goals.remove(accountId)
    }

    override suspend fun deleteAll() {
        goals.clear()
    }
}
