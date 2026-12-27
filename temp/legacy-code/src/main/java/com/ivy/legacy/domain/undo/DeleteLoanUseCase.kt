package com.ivy.legacy.domain.undo

import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.db.DatabaseTransaction
import com.ivy.data.db.dao.read.LoanDao
import com.ivy.data.db.dao.read.LoanRecordDao
import com.ivy.data.db.dao.read.TransactionDao
import com.ivy.data.db.dao.write.WriteLoanDao
import com.ivy.data.db.dao.write.WriteLoanRecordDao
import com.ivy.data.db.entity.TransactionEntity
import com.ivy.data.model.TransactionId
import com.ivy.data.model.feeId
import com.ivy.data.repository.TransactionRepository
import java.util.UUID
import javax.inject.Inject

/** Deletes a loan or a record with its transactions and their fees. Null when it is gone already. */
@Suppress("LongParameterList")
class DeleteLoanUseCase @Inject constructor(
    private val databaseTransaction: DatabaseTransaction,
    private val loanDao: LoanDao,
    private val loanWriter: WriteLoanDao,
    private val loanRecordDao: LoanRecordDao,
    private val loanRecordWriter: WriteLoanRecordDao,
    private val transactionDao: TransactionDao,
    private val transactionRepository: TransactionRepository,
    private val dataObserver: DataObserver,
) {
    suspend fun loan(id: UUID): UndoToken? = delete {
        val loan = loanDao.findById(id) ?: return@delete null
        val records = loanRecordDao.findAllByLoanId(id)
        val transactions = transactionDao.findAllByLoanId(id) +
            records.mapNotNull { transactionDao.findLoanRecordTransaction(it.id) }
        val deleted = deleteTransactions(transactions)
        loanRecordWriter.deleteByLoanId(id)
        loanWriter.deleteById(id)
        UndoToken(transactions = deleted, loans = listOf(loan), records = records.toList())
    }

    suspend fun record(id: UUID): UndoToken? = delete {
        val record = loanRecordDao.findById(id) ?: return@delete null
        val deleted = deleteTransactions(
            listOfNotNull(transactionDao.findLoanRecordTransaction(id))
        )
        loanRecordWriter.deleteById(id)
        UndoToken(transactions = deleted, records = listOf(record))
    }

    private suspend fun delete(block: suspend () -> UndoToken?): UndoToken? {
        var token: UndoToken? = null
        databaseTransaction.run { token = block() }
        if (token != null) dataObserver.post(DataWriteEvent.TransactionsChange)
        return token
    }

    /** The rows that are gone afterwards, the fees among them. */
    private suspend fun deleteTransactions(
        transactions: List<TransactionEntity>
    ): List<TransactionEntity> {
        val rows = transactions.filterNot { it.isDeleted }.distinctBy { it.id }
        val fees = rows.mapNotNull { transactionDao.findById(TransactionId(it.id).feeId().value) }
        rows.forEach { transactionRepository.deleteById(TransactionId(it.id)) }
        return (rows + fees).distinctBy { it.id }
    }
}
