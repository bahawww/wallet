package com.ivy.wallet.domain.deprecated.logic.notification

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.time.TimeProvider
import com.ivy.legacy.notification.PlannedPaymentReminderWorker
import com.ivy.legacy.notification.isNotifying
import com.ivy.legacy.notification.nextTimeAt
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
        private const val UNIQUE_WORK_NAME_BILLS = "planned_payment_reminder_work"
        private const val BILL_REMINDER_HOUR = 9
        private const val MINUTES_PER_HOUR = 60
    }

    /**
     * Schedules the reminders that are on and cancels those that are off. Call when the app opens
     * and after every change of a switch or of the time.
     */
    fun scheduleReminder() {
        if (sharedPrefs.isNotifying(SharedPrefs.NOTIF_DAILY)) {
            moveDailyReminderToNextTime()
        } else {
            WorkManager.getInstance(appContext).cancelUniqueWork(UNIQUE_WORK_NAME_V2)
        }

        if (sharedPrefs.isNotifying(SharedPrefs.NOTIF_BILLS)) {
            enqueueBillReminder(ExistingPeriodicWorkPolicy.KEEP)
        } else {
            WorkManager.getInstance(appContext).cancelUniqueWork(UNIQUE_WORK_NAME_BILLS)
        }
    }

    /**
     * Schedules the daily reminder at the picked time. It also calls this when it ends: WorkManager
     * counts the 24 hours from the last run, so one late run would move every later one.
     */
    fun moveDailyReminderToNextTime() {
        val minuteOfDay = sharedPrefs.getInt(
            SharedPrefs.NOTIF_DAILY_MINUTE,
            SharedPrefs.NOTIF_DAILY_MINUTE_DEFAULT
        )
        enqueue(
            name = UNIQUE_WORK_NAME_V2,
            worker = TransactionReminderWorker::class.java,
            policy = ExistingPeriodicWorkPolicy.UPDATE,
            hour = minuteOfDay / MINUTES_PER_HOUR,
            minute = minuteOfDay % MINUTES_PER_HOUR,
        )
    }

    /** The bill reminder calls this when it ends, for the same reason as the daily one. */
    fun moveBillReminderToNextMorning() {
        enqueueBillReminder(ExistingPeriodicWorkPolicy.UPDATE)
    }

    private fun enqueueBillReminder(policy: ExistingPeriodicWorkPolicy) {
        enqueue(
            name = UNIQUE_WORK_NAME_BILLS,
            worker = PlannedPaymentReminderWorker::class.java,
            policy = policy,
            hour = BILL_REMINDER_HOUR,
        )
    }

    private fun enqueue(
        name: String,
        worker: Class<out ListenableWorker>,
        policy: ExistingPeriodicWorkPolicy,
        hour: Int,
        minute: Int = 0,
    ) {
        val now = timeProvider.utcNow().atZone(timeProvider.getZoneId())
        val next = nextTimeAt(hour, now, minute)
        val workBuilder = PeriodicWorkRequest.Builder(worker, 24, TimeUnit.HOURS)
            .setInitialDelay(Duration.between(now, next).seconds, TimeUnit.SECONDS)
        if (policy == ExistingPeriodicWorkPolicy.UPDATE) {
            workBuilder.setNextScheduleTimeOverride(next.toInstant().toEpochMilli())
        }

        WorkManager
            .getInstance(appContext)
            .enqueueUniquePeriodicWork(name, policy, workBuilder.build())
    }
}
