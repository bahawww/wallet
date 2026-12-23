package com.ivy.wallet.domain.deprecated.logic.notification

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.ivy.base.legacy.SharedPrefs
import com.ivy.legacy.notification.PlannedPaymentReminderWorker
import com.ivy.legacy.notification.secondsUntil
import com.ivy.legacy.utils.timeNowLocal
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@Deprecated("Use FP style, look into `domain.fp` package")
class TransactionReminderLogic @Inject constructor(
    @ApplicationContext
    private val appContext: Context,
    private val sharedPrefs: SharedPrefs,
) {
    companion object {
        private const val UNIQUE_WORK_NAME_V1 = "transaction_reminder_work"
        private const val UNIQUE_WORK_NAME_V2 = "transaction_reminder_work_v2"
        private const val UNIQUE_WORK_NAME_TEST = "transaction_reminder_work_test"
        private const val UNIQUE_WORK_NAME_BILLS = "planned_payment_reminder_work"
        private const val REMINDER_HOUR = 20
        private const val BILL_REMINDER_HOUR = 9
    }

    fun testNow() {
        val workBuilder = PeriodicWorkRequestBuilder<TransactionReminderWorker>(5, TimeUnit.MINUTES)

        WorkManager
            .getInstance(appContext)
            .enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME_TEST,
                ExistingPeriodicWorkPolicy.REPLACE,
                workBuilder.build()
            )
    }

    fun scheduleReminder() {
        if (!fetchShowNotifications()) {
            return
        }

        val workBuilder = PeriodicWorkRequestBuilder<TransactionReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(secondsUntil(REMINDER_HOUR, timeNowLocal()), TimeUnit.SECONDS)

        WorkManager
            .getInstance(appContext)
            .enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME_V2,
                ExistingPeriodicWorkPolicy.KEEP,
                workBuilder.build()
            )

        scheduleBillReminder()
    }

    private fun scheduleBillReminder() {
        val workBuilder =
            PeriodicWorkRequestBuilder<PlannedPaymentReminderWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(secondsUntil(BILL_REMINDER_HOUR, timeNowLocal()), TimeUnit.SECONDS)

        WorkManager
            .getInstance(appContext)
            .enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME_BILLS,
                ExistingPeriodicWorkPolicy.KEEP,
                workBuilder.build()
            )
    }

    private fun fetchShowNotifications(): Boolean =
        sharedPrefs.getBoolean(SharedPrefs.SHOW_NOTIFICATIONS, true)
}
