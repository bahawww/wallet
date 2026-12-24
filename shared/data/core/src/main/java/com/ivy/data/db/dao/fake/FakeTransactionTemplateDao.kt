package com.ivy.data.db.dao.fake

import com.ivy.data.db.dao.read.TransactionTemplateDao
import com.ivy.data.db.dao.write.WriteTransactionTemplateDao
import com.ivy.data.db.entity.TransactionTemplateEntity
import org.jetbrains.annotations.VisibleForTesting
import java.util.UUID

@VisibleForTesting
class FakeTransactionTemplateDao : TransactionTemplateDao, WriteTransactionTemplateDao {
    private val templates = mutableMapOf<UUID, TransactionTemplateEntity>()

    override suspend fun findAll(): List<TransactionTemplateEntity> {
        return templates.values.sortedWith(compareBy({ it.orderNum }, { it.id.toString() }))
    }

    override suspend fun findById(id: UUID): TransactionTemplateEntity? = templates[id]

    override suspend fun save(value: TransactionTemplateEntity) {
        templates[value.id] = value
    }

    override suspend fun saveMany(value: List<TransactionTemplateEntity>) {
        value.forEach { save(it) }
    }

    override suspend fun deleteById(id: UUID) {
        templates.remove(id)
    }

    override suspend fun deleteAllByAccountId(accountId: UUID) {
        templates.values.removeAll { it.accountId == accountId || it.toAccountId == accountId }
    }

    override suspend fun deleteAll() {
        templates.clear()
    }
}
