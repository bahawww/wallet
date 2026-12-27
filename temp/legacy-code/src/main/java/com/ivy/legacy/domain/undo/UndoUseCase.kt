package com.ivy.legacy.domain.undo

import com.ivy.base.di.AppCoroutineScope
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.db.DatabaseTransaction
import com.ivy.data.db.dao.write.WriteLoanDao
import com.ivy.data.db.dao.write.WriteLoanRecordDao
import com.ivy.data.db.dao.write.WritePlannedPaymentRuleDao
import com.ivy.data.db.dao.write.WriteTagAssociationDao
import com.ivy.data.db.dao.write.WriteTransactionDao
import javax.inject.Inject
import timber.log.Timber
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Batalin: writes the rows of an [UndoToken] back with their ids, so twice is the same as once. */
@Suppress("LongParameterList")
class UndoUseCase @Inject constructor(
    @AppCoroutineScope
    private val scope: CoroutineScope,
    private val databaseTransaction: DatabaseTransaction,
    private val transactionWriter: WriteTransactionDao,
    private val ruleWriter: WritePlannedPaymentRuleDao,
    private val loanWriter: WriteLoanDao,
    private val loanRecordWriter: WriteLoanRecordDao,
    private val tagWriter: WriteTagAssociationDao,
    private val dataObserver: DataObserver,
) {
    /** Runs also when the screen that asked for it is gone. */
    fun launch(token: UndoToken, onFailed: () -> Unit): Job = scope.launch {
        try {
            restore(token)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e)
            onFailed()
        }
    }

    private suspend fun restore(token: UndoToken) {
        databaseTransaction.run {
            token.addedTags.forEach { tagWriter.deleteId(it.tagId, it.associatedId) }
            loanWriter.saveMany(token.loans)
            loanRecordWriter.saveMany(token.records)
            ruleWriter.saveMany(token.rules)
            transactionWriter.saveMany(token.transactions)
            tagWriter.save(token.tags)
        }
        dataObserver.post(DataWriteEvent.TransactionsChange)
    }
}
