package com.ivy.data.db.dao.fake

import com.ivy.data.db.dao.read.PlannedPaymentRuleDao
import com.ivy.data.db.dao.write.WritePlannedPaymentRuleDao
import com.ivy.data.db.entity.PlannedPaymentRuleEntity
import org.jetbrains.annotations.VisibleForTesting
import java.util.UUID

@VisibleForTesting
class FakePlannedPaymentDao : PlannedPaymentRuleDao, WritePlannedPaymentRuleDao {
    private val items = mutableListOf<PlannedPaymentRuleEntity>()

    override suspend fun findAll(): List<PlannedPaymentRuleEntity> {
        return items.filter { !it.isDeleted }
    }

    override suspend fun findByIsSyncedAndIsDeleted(
        synced: Boolean,
        deleted: Boolean
    ): List<PlannedPaymentRuleEntity> {
        TODO("Not yet implemented")
    }

    override suspend fun findAllByOneTime(oneTime: Boolean): List<PlannedPaymentRuleEntity> {
        TODO("Not yet implemented")
    }

    override suspend fun findById(id: UUID): PlannedPaymentRuleEntity? {
        return items.find { it.id == id && !it.isDeleted }
    }

    /** Doesn't know the accounts, unlike the query of Room. */
    override suspend fun findStopped(): List<PlannedPaymentRuleEntity> {
        return items.filter { it.isDeleted && !it.oneTime }.sortedBy { it.title?.lowercase() }
    }

    override suspend fun findAnyById(id: UUID): PlannedPaymentRuleEntity? {
        return items.find { it.id == id }
    }

    override suspend fun countPlannedPayments(): Long {
        TODO("Not yet implemented")
    }

    override suspend fun save(value: PlannedPaymentRuleEntity) {
        items.removeIf { it.id == value.id }
        items.add(value)
    }

    override suspend fun saveMany(values: List<PlannedPaymentRuleEntity>) {
        values.forEach { save(it) }
    }

    override suspend fun deletedByAccountId(accountId: UUID) {
        items.removeIf { it.accountId == accountId }
    }

    override suspend fun deleteById(id: UUID) {
        items.removeIf { it.id == id }
    }

    override suspend fun deleteAll() {
        items.clear()
    }
}