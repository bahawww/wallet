package com.ivy.wallet.domain.deprecated.logic.notification

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.db.dao.read.TransactionDao
import com.ivy.domain.AppStarter
import com.ivy.legacy.notification.AndroidNotificationStrings
import com.ivy.legacy.notification.dailyText
import com.ivy.legacy.notification.isNotifying
import com.ivy.legacy.notification.millisUntilEndOf
import com.ivy.legacy.notification.notificationLocale
import com.ivy.legacy.utils.atEndOfDay
import com.ivy.wallet.android.notification.IvyNotificationChannel
import com.ivy.wallet.android.notification.NotificationContent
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
        private const val NOTIFICATION_ID = 1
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

        val today = timeProvider.localDateNow()
        notificationService.show(
            NotificationContent(
                channel = IvyNotificationChannel.TRANSACTION_REMINDER,
                number = NOTIFICATION_ID,
                text = dailyText(
                    strings = AndroidNotificationStrings(applicationContext),
                    today = today,
                    locale = applicationContext.notificationLocale(),
                ),
                contentIntent = appStarter.defaultStartIntent(),
                picture = null,
                // Gone when the day it asks about is over
                timeoutMillis = millisUntilEndOf(today, timeProvider),
                group = null,
                dueDay = null,
                isGroupSummary = false,
                isQuiet = false,
            )
        )
    }
}
