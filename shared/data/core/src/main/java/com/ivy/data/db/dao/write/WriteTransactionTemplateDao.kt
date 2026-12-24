package com.ivy.data.db.dao.write

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.ivy.data.db.entity.TransactionTemplateEntity
import java.util.UUID

@Dao
interface WriteTransactionTemplateDao {
    @Upsert
    suspend fun save(value: TransactionTemplateEntity)

    @Upsert
    suspend fun saveMany(value: List<TransactionTemplateEntity>)

    @Query("DELETE FROM transaction_templates WHERE id = :id")
    suspend fun deleteById(id: UUID)

    @Query("DELETE FROM transaction_templates WHERE accountId = :accountId OR toAccountId = :accountId")
    suspend fun deleteAllByAccountId(accountId: UUID)

    @Query("DELETE FROM transaction_templates")
    suspend fun deleteAll()
}
