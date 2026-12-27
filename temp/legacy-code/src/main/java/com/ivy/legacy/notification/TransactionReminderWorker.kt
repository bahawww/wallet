package com.ivy.wallet.domain.deprecated.logic.notification

import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.db.dao.read.TransactionDao
import com.ivy.domain.AppStarter
import com.ivy.legacy.notification.isNotifying
import com.ivy.legacy.utils.atEndOfDay
import com.ivy.ui.R
import com.ivy.wallet.android.notification.IvyNotificationChannel
import com.ivy.wallet.android.notification.NotificationService
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber

class TransactionReminderWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val transactionDao: TransactionDao,
    private val notificationService: NotificationService,
    private val sharedPrefs: SharedPrefs,
    private val appStarter: AppStarter,
    private val timeProvider: TimeProvider,
    private val timeConverter: TimeConverter,
    private val transactionReminderLogic: TransactionReminderLogic,
) : CoroutineWorker(appContext, params) {

    @AssistedFactory
    interface Factory {
        fun create(appContext: Context, params: WorkerParameters): TransactionReminderWorker
    }

    companion object {
        const val MINIMUM_TRANSACTIONS_PER_DAY = 1
    }

    @Suppress("TooGenericExceptionCaught")
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            if (sharedPrefs.isNotifying(SharedPrefs.NOTIF_DAILY)) {
                remind()
            }
        } catch (e: CancellationException) {
            // A stopped run is run again by WorkManager, so it must not move to tomorrow
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Cannot remind of the transactions")
        }
        transactionReminderLogic.moveDailyReminderToNextTime()
        Result.success()
    }

    private suspend fun remind() {
        val transactionsToday = with(timeConverter) {
            transactionDao.findAllBetween(
                startDate = timeProvider.localDateNow().atStartOfDay().toUTC(),
                endDate = timeProvider.localDateNow().atEndOfDay().toUTC(),
            )
        }
        if (transactionsToday.size >= MINIMUM_TRANSACTIONS_PER_DAY) return

        val notification = notificationService
            .defaultIvyNotification(
                channel = IvyNotificationChannel.TRANSACTION_REMINDER,
                priority = NotificationCompat.PRIORITY_HIGH
            )
            .setContentTitle("Wallet")
            .setContentText(randomText())
            .setContentIntent(
                PendingIntent.getActivity(
                    applicationContext,
                    1,
                    appStarter.getRootIntent(),
                    PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_UPDATE_CURRENT
                            or PendingIntent.FLAG_IMMUTABLE
                )
            )

        notificationService.showNotification(notification, 1)
    }

    private fun randomText(): String = applicationContext.getString(
        listOf(
            R.string.notification_1,
            R.string.notification_2,
            R.string.notification_3,
        ).random()
    )
}
