package com.ivy.legacy.notification

import android.content.Context
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import com.ivy.legacy.backup.AutoBackupWorker
import com.ivy.wallet.domain.deprecated.logic.notification.TransactionReminderWorker
import javax.inject.Inject

/** WorkManager only knows the class name, and it can't create a worker with injected parameters. */
class ReminderWorkerFactory @Inject constructor(
    private val plannedPayments: PlannedPaymentReminderWorker.Factory,
    private val transactions: TransactionReminderWorker.Factory,
    private val autoBackup: AutoBackupWorker.Factory,
) : WorkerFactory() {
    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters
    ): ListenableWorker? = when (workerClassName) {
        PlannedPaymentReminderWorker::class.java.name ->
            plannedPayments.create(appContext, workerParameters)

        TransactionReminderWorker::class.java.name ->
            transactions.create(appContext, workerParameters)

        AutoBackupWorker::class.java.name ->
            autoBackup.create(appContext, workerParameters)

        else -> null
    }
}
