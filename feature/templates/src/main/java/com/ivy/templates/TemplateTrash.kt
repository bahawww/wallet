package com.ivy.templates

import com.ivy.base.di.AppCoroutineScope
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.db.dao.write.WriteTransactionTemplateDao
import com.ivy.data.db.entity.TransactionTemplateEntity
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import timber.log.Timber
import kotlin.coroutines.cancellation.CancellationException

/** "Hapus" of a template and its "Batalin". */
class TemplateTrash @Inject constructor(
    @AppCoroutineScope
    private val scope: CoroutineScope,
    private val writer: WriteTransactionTemplateDao,
    private val dataObserver: DataObserver,
) {
    suspend fun delete(id: UUID) {
        writer.deleteById(id)
        dataObserver.post(DataWriteEvent.TransactionsChange)
    }

    /** Saves the same row again. Runs also when the page that deleted it is gone. */
    @Suppress("TooGenericExceptionCaught")
    fun restore(template: TransactionTemplateEntity, onFailed: () -> Unit): Job = scope.launch {
        try {
            writer.save(template)
            dataObserver.post(DataWriteEvent.TransactionsChange)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Cannot restore a template")
            onFailed()
        }
    }
}
