package com.ivy.data.db.dao.read

import androidx.room.Dao
import androidx.room.Query
import com.ivy.data.db.entity.TransactionTemplateEntity
import java.util.UUID

@Dao
interface TransactionTemplateDao {
    @Query("SELECT * FROM transaction_templates ORDER BY orderNum ASC, id ASC")
    suspend fun findAll(): List<TransactionTemplateEntity>

    @Query("SELECT * FROM transaction_templates WHERE id = :id")
    suspend fun findById(id: UUID): TransactionTemplateEntity?
}
