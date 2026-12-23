package com.ivy.wallet.domain.deprecated.logic.notification

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.time.TimeProvider
import com.ivy.legacy.notification.PlannedPaymentReminderWorker
import com.ivy.legacy.notification.nextTimeAt
import com.ivy.legacy.notification.secondsUntil
import com.ivy.legacy.utils.timeNowLocal
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@Deprecated("Use FP style, look into `domain.fp` package")
class TransactionReminderLogic @Inject constructor(
    @ApplicationContext
    private val appContext: Context,
    private val sharedPrefs: SharedPrefs,
    private val timeProvider: TimeProvider,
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

        enqueueBillReminder(ExistingPeriodicWorkPolicy.KEEP)
    }

    /**
     * The bill reminder calls this when it ends. WorkManager counts the 24 hours from the last run,
     * so one late run would move every later one.
     */
    fun moveBillReminderToNextMorning() {
        enqueueBillReminder(ExistingPeriodicWorkPolicy.UPDATE)
    }

    private fun enqueueBillReminder(policy: ExistingPeriodicWorkPolicy) {
        val now = timeProvider.utcNow().atZone(timeProvider.getZoneId())
        val next = nextTimeAt(BILL_REMINDER_HOUR, now)
        val workBuilder =
            PeriodicWorkRequestBuilder<PlannedPaymentReminderWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(Duration.between(now, next).seconds, TimeUnit.SECONDS)
        if (policy == ExistingPeriodicWorkPolicy.UPDATE) {
            workBuilder.setNextScheduleTimeOverride(next.toInstant().toEpochMilli())
        }

        WorkManager
            .getInstance(appContext)
            .enqueueUniquePeriodicWork(UNIQUE_WORK_NAME_BILLS, policy, workBuilder.build())
    }

    private fun fetchShowNotifications(): Boolean =
        sharedPrefs.getBoolean(SharedPrefs.SHOW_NOTIFICATIONS, true)
}
