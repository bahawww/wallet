package com.ivy.legacy.domain.undo

import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.db.DatabaseTransaction
import com.ivy.data.db.dao.read.LoanRecordDao
import com.ivy.data.db.dao.read.TransactionDao
import com.ivy.data.db.dao.write.WriteLoanRecordDao
import com.ivy.data.model.TransactionId
import com.ivy.data.model.feeId
import com.ivy.wallet.domain.deprecated.logic.PlannedPaymentsLogic
import java.util.UUID
import javax.inject.Inject

class DeleteTransactionUseCase @Inject constructor(
    private val databaseTransaction: DatabaseTransaction,
    private val transactionDao: TransactionDao,
    private val loanRecordDao: LoanRecordDao,
    private val loanRecordWriter: WriteLoanRecordDao,
    private val plannedPaymentsLogic: PlannedPaymentsLogic,
    private val dataObserver: DataObserver,
) {
    /**
     * Deletes a transaction with its fee, or skips it when it is a planned payment. The record of a
     * loan goes with it, the loan of a first transaction stays. Null when it is gone already.
     */
    suspend operator fun invoke(id: UUID): UndoToken? {
        var token: UndoToken? = null
        databaseTransaction.run {
            val row = transactionDao.findById(id)?.takeUnless { it.isDeleted } ?: return@run
            val fee = transactionDao.findById(TransactionId(id).feeId().value)
            val record = row.loanRecordId?.let { loanRecordDao.findById(it) }

            plannedPaymentsLogic.skip(TransactionId(id))
            record?.let { loanRecordWriter.deleteById(it.id) }

            token = UndoToken(
                transactions = listOfNotNull(row, fee),
                records = listOfNotNull(record),
            )
        }
        if (token != null) dataObserver.post(DataWriteEvent.TransactionsChange)
        return token
    }
}
