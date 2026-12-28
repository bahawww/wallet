package com.ivy.legacy.backup

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.ivy.base.legacy.SharedPrefs
import com.ivy.data.backup.AutoBackupResult
import com.ivy.domain.AppStarter
import com.ivy.legacy.notification.AndroidNotificationStrings
import com.ivy.legacy.notification.backupText
import com.ivy.legacy.notification.isNotifying
import com.ivy.wallet.android.notification.IvyNotificationChannel
import com.ivy.wallet.android.notification.NotificationContent
import com.ivy.wallet.android.notification.NotificationService
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject

class AutoBackupWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val autoBackup: AutoBackup,
    private val notificationService: NotificationService,
    private val sharedPrefs: SharedPrefs,
    private val appStarter: AppStarter,
) : CoroutineWorker(appContext, params) {

    @AssistedFactory
    interface Factory {
        fun create(appContext: Context, params: WorkerParameters): AutoBackupWorker
    }

    // A periodic work that ends with a failure still runs in its next period
    override suspend fun doWork(): Result = when (autoBackup.run()) {
        AutoBackupResult.SAVED -> {
            sharedPrefs.remove(SharedPrefs.AUTO_BACKUP_FAILURE_ANNOUNCED)
            notificationService.dismissNotification(NOTIFICATION_ID)
            Result.success()
        }

        AutoBackupResult.FOLDER_LOST -> {
            announceOnce(isFolderLost = true)
            Result.failure()
        }

        AutoBackupResult.FAILED -> if (runAttemptCount < MAX_RETRIES) {
            Result.retry()
        } else {
            announceOnce(isFolderLost = false)
            Result.failure()
        }

        AutoBackupResult.NOTHING_TO_BACK_UP, null -> Result.success()
    }

    private fun announceOnce(isFolderLost: Boolean) {
        val isAllowed = sharedPrefs.isNotifying(SharedPrefs.NOTIF_BACKUP)
        val isAnnounced = sharedPrefs.getBoolean(SharedPrefs.AUTO_BACKUP_FAILURE_ANNOUNCED, false)
        if (!isAllowed || isAnnounced) return

        notificationService.show(
            NotificationContent(
                channel = IvyNotificationChannel.AUTO_BACKUP,
                number = NOTIFICATION_ID,
                text = backupText(AndroidNotificationStrings(applicationContext), isFolderLost),
                contentIntent = appStarter.autoBackupStartIntent(),
                picture = null,
                timeoutMillis = 0,
                group = null,
                dueDay = null,
                isGroupSummary = false,
                isQuiet = false,
            )
        )
        sharedPrefs.putBoolean(SharedPrefs.AUTO_BACKUP_FAILURE_ANNOUNCED, true)
    }

    private companion object {
        const val NOTIFICATION_ID = 2
        const val MAX_RETRIES = 3
    }
}
