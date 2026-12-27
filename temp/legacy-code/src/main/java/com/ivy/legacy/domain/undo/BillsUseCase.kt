package com.ivy.legacy.domain.undo

import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.db.DatabaseTransaction
import com.ivy.data.db.dao.read.PlannedPaymentRuleDao
import com.ivy.data.db.dao.read.TagAssociationDao
import com.ivy.data.db.dao.read.TransactionDao
import com.ivy.data.db.dao.write.WriteTagAssociationDao
import com.ivy.data.db.entity.TagAssociationEntity
import com.ivy.data.db.entity.TransactionEntity
import com.ivy.data.model.Transaction
import com.ivy.data.model.TransactionId
import com.ivy.data.model.feeId
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.wallet.domain.deprecated.logic.PlannedPaymentsLogic
import java.util.UUID
import javax.inject.Inject

/** What the screens do with a planned payment, each with its way back. */
@Suppress("LongParameterList")
class BillsUseCase @Inject constructor(
    private val databaseTransaction: DatabaseTransaction,
    private val transactionDao: TransactionDao,
    private val transactionRepository: TransactionRepository,
    private val accountRepository: AccountRepository,
    private val ruleDao: PlannedPaymentRuleDao,
    private val tagAssociationDao: TagAssociationDao,
    private val tagWriter: WriteTagAssociationDao,
    private val plannedPaymentsLogic: PlannedPaymentsLogic,
    private val dataObserver: DataObserver,
) {
    /**
     * Pays now. [change] has the last word about what is saved, also about the date, and the tags of
     * the rule go along. Null when there is nothing to pay anymore.
     */
    suspend fun pay(id: UUID, change: (Transaction) -> Transaction = { it }): UndoToken? {
        // Nothing in the database transaction may wait for the lock of the accounts
        accountRepository.findAll()
        var token: UndoToken? = null
        databaseTransaction.run {
            val (row, bill) = unpaid(id) ?: return@run
            val before = rowsOf(listOf(row))
            plannedPaymentsLogic.payOrGet(bill) { paid -> transactionRepository.save(change(paid)) }
            token = before.copy(addedTags = copyTags(row))
        }
        if (token != null) dataObserver.post(DataWriteEvent.TransactionsChange)
        return token
    }

    suspend fun skip(ids: List<UUID>): UndoToken {
        accountRepository.findAll()
        var token = UndoToken()
        databaseTransaction.run {
            val bills = ids.mapNotNull { unpaid(it) }
            token = rowsOf(bills.map { (row, _) -> row })
            plannedPaymentsLogic.payOrGet(bills.map { (_, bill) -> bill }, skipTransaction = true) {}
        }
        dataObserver.post(DataWriteEvent.TransactionsChange)
        return token
    }

    /** Null when the rule is stopped or deleted already. */
    suspend fun stop(ruleId: UUID): UndoToken? {
        val rule = ruleDao.findById(ruleId) ?: return null
        val token = ofRule(ruleId).copy(rules = listOf(rule))
        // Outside of a database transaction, it waits for the lock of the generator
        plannedPaymentsLogic.stop(ruleId)
        return token
    }

    /** Also a stopped rule. Null when it is deleted already. */
    suspend fun delete(ruleId: UUID): UndoToken? {
        val rule = ruleDao.findAnyById(ruleId) ?: return null
        val token = ofRule(ruleId).copy(rules = listOf(rule))
        plannedPaymentsLogic.delete(ruleId)
        return token
    }

    private suspend fun unpaid(id: UUID): Pair<TransactionEntity, Transaction>? {
        val row = transactionDao.findById(id)?.takeIf { !it.isDeleted && it.dateTime == null }
        val bill = row?.let { transactionRepository.findById(TransactionId(id)) }
        return if (row != null && bill != null) row to bill else null
    }

    /** What paying or skipping changes. Only a rule that runs once is deleted with its payment. */
    private suspend fun rowsOf(bills: List<TransactionEntity>): UndoToken = UndoToken(
        transactions = bills + fees(bills),
        rules = bills.mapNotNull { it.recurringRuleId }.distinct()
            .mapNotNull { ruleDao.findById(it) }
            .filter { it.oneTime },
    )

    /** The payments of a rule that did not happen, and the tags of the rule. */
    private suspend fun ofRule(ruleId: UUID): UndoToken {
        val unpaid = transactionDao.findAllByRecurringRuleId(ruleId).filter { it.dateTime == null }
        return UndoToken(
            transactions = unpaid + fees(unpaid),
            tags = tagAssociationDao.findAll().filter { it.associatedId == ruleId },
        )
    }

    private suspend fun fees(transactions: List<TransactionEntity>): List<TransactionEntity> =
        transactions.mapNotNull { transactionDao.findById(TransactionId(it.id).feeId().value) }

    /** The added ones, not those that the payment had already. */
    private suspend fun copyTags(bill: TransactionEntity): List<TagAssociationEntity> {
        val ruleId = bill.recurringRuleId ?: return emptyList()
        val all = tagAssociationDao.findAll()
        val own = all.filter { it.associatedId == bill.id }.map { it.tagId }.toSet()
        val added = all.filter { it.associatedId == ruleId && it.tagId !in own }
            .map { it.copy(associatedId = bill.id) }
        tagWriter.save(added)
        return added
    }
}
