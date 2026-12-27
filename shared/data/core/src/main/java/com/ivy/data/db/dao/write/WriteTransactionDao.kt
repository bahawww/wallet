package com.ivy.data.db.dao.write

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.ivy.base.model.TransactionType
import com.ivy.data.db.entity.TransactionEntity
import java.util.UUID

@Dao
interface WriteTransactionDao {
    @Upsert
    suspend fun save(value: TransactionEntity)

    @Upsert
    suspend fun saveMany(value: List<TransactionEntity>)

    @Query("DELETE FROM transactions WHERE recurringRuleId = :recurringRuleId AND dateTime IS NULL")
    suspend fun deletedByRecurringRuleIdAndNoDateTime(recurringRuleId: UUID)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: UUID)

    @Query("DELETE FROM transactions WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<UUID>)

    // Only a transfer uses toAccountId, other types can hold a stale one
    @Query(
        "DELETE FROM transactions WHERE accountId = :accountId OR (type = 'TRANSFER' AND toAccountId = :accountId)"
    )
    suspend fun deleteAllByAccountId(accountId: UUID)

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()

    /** The ids stay, so the notifications of the payments stay too. */
    @Query(
        "UPDATE transactions SET amount = :amount, title = :title, description = :description, " +
            "accountId = :accountId, categoryId = :categoryId, type = :type " +
            "WHERE recurringRuleId = :ruleId AND dateTime IS NULL AND isDeleted = 0"
    )
    suspend fun updateUnpaid(
        ruleId: UUID,
        amount: Double,
        title: String?,
        description: String?,
        accountId: UUID,
        categoryId: UUID?,
        type: TransactionType,
    )
}
