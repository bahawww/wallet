package com.ivy.legacy.notification

import android.app.PendingIntent
import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.time.TimeConverter
import com.ivy.base.time.TimeProvider
import com.ivy.data.db.dao.read.TransactionDao
import com.ivy.wallet.android.notification.NotificationService
import com.ivy.wallet.domain.deprecated.logic.notification.TransactionReminderLogic
import com.ivy.wallet.domain.deprecated.logic.notification.TransactionReminderWorker
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

class TransactionReminderWorkerTest {
    private val workManager = mockk<WorkManager>(relaxed = true)
    private val saved = mutableMapOf<String, Any>()
    private val sharedPrefs = mockk<SharedPrefs> {
        every { getBoolean(any(), any()) } answers { saved[firstArg()] as Boolean? ?: secondArg() }
        every { getInt(any(), any()) } answers { saved[firstArg()] as Int? ?: secondArg() }
    }
    private val transactionDao = mockk<TransactionDao> {
        coEvery { findAllBetween(any(), any()) } returns emptyList()
    }
    private val notificationService = mockk<NotificationService>(relaxed = true)
    private val timeProvider = mockk<TimeProvider> {
        every { getZoneId() } returns ZoneId.of("Asia/Jakarta")
        // 22:00 in Jakarta
        every { utcNow() } returns Instant.parse("2027-01-10T15:00:00Z")
        every { localDateNow() } returns LocalDate.parse("2027-01-10")
    }
    private val logic = TransactionReminderLogic(mockk(), sharedPrefs, timeProvider)

    @Before
    fun setup() {
        mockkStatic(WorkManager::class, PendingIntent::class)
        every { WorkManager.getInstance(any()) } returns workManager
        every { PendingIntent.getActivity(any(), any(), any(), any()) } returns mockk()
    }

    @After
    fun tearDown() = unmockkStatic(WorkManager::class, PendingIntent::class)

    private fun worker() = TransactionReminderWorker(
        appContext = mockk<Context>(relaxed = true),
        params = mockk(relaxed = true),
        transactionDao = transactionDao,
        notificationService = notificationService,
        sharedPrefs = sharedPrefs,
        appStarter = mockk(relaxed = true),
        timeProvider = timeProvider,
        timeConverter = mockk<TimeConverter> {
            every { any<LocalDateTime>().toUTC() } returns Instant.EPOCH
        },
        transactionReminderLogic = logic,
    )

    private fun upgraded(daily: Boolean, bills: Boolean = false) {
        saved[SharedPrefs.WALLET3_READY] = true
        saved[SharedPrefs.NOTIF_DAILY] = daily
        saved[SharedPrefs.NOTIF_BILLS] = bills
    }

    private fun reminded(times: Int) =
        verify(exactly = times) { notificationService.showNotification(any(), any()) }

    private fun nextRunIs(time: String) {
        val request = slot<PeriodicWorkRequest>()
        verify {
            workManager.enqueueUniquePeriodicWork(
                "transaction_reminder_work_v2",
                ExistingPeriodicWorkPolicy.UPDATE,
                capture(request),
            )
        }
        val next = Instant.parse(time)
        request.captured.workSpec.nextScheduleTimeOverride shouldBe next.toEpochMilli()
        request.captured.workSpec.initialDelay shouldBe
            next.toEpochMilli() - timeProvider.utcNow().toEpochMilli()
        request.captured.workSpec.intervalDuration shouldBe TimeUnit.DAYS.toMillis(1)
    }

    @Test
    fun `before the upgrade the one switch of 2_0 stands for the daily reminder`() = runTest {
        saved[SharedPrefs.NOTIF_DAILY] = false
        saved[SharedPrefs.SHOW_NOTIFICATIONS] = true
        worker().doWork()
        reminded(1)

        saved[SharedPrefs.NOTIF_DAILY] = true
        saved[SharedPrefs.SHOW_NOTIFICATIONS] = false
        worker().doWork()
        reminded(1)
    }

    @Test
    fun `with the daily switch off nothing is shown`() = runTest {
        saved[SharedPrefs.SHOW_NOTIFICATIONS] = true
        upgraded(daily = false)

        worker().doWork()

        reminded(0)
    }

    @Test
    fun `with the daily switch on a day without transactions is reminded`() = runTest {
        saved[SharedPrefs.SHOW_NOTIFICATIONS] = false
        upgraded(daily = true)

        worker().doWork()

        reminded(1)
    }

    @Test
    fun `a day with a transaction is not reminded`() = runTest {
        upgraded(daily = true)
        coEvery { transactionDao.findAllBetween(any(), any()) } returns listOf(mockk())

        worker().doWork()

        reminded(0)
    }

    @Test
    fun `a run at a time that has passed today moves to tomorrow`() = runTest {
        upgraded(daily = true)
        saved[SharedPrefs.NOTIF_DAILY_MINUTE] = 7 * 60 + 30

        worker().doWork()

        nextRunIs("2027-01-11T00:30:00Z")
    }

    @Test
    fun `a failed run still moves the next one`() = runTest {
        upgraded(daily = true)
        coEvery { transactionDao.findAllBetween(any(), any()) } throws IllegalStateException("broken")

        worker().doWork()

        nextRunIs("2027-01-11T13:00:00Z")
    }

    @Test
    fun `without a picked time the reminder is at 20`() {
        upgraded(daily = true)

        logic.scheduleReminder()

        nextRunIs("2027-01-11T13:00:00Z")
    }

    @Test
    fun `a picked time that is still to come is today`() {
        upgraded(daily = true)
        saved[SharedPrefs.NOTIF_DAILY_MINUTE] = 23 * 60 + 15

        logic.scheduleReminder()

        nextRunIs("2027-01-10T16:15:00Z")
    }

    @Test
    fun `the picked time itself is tomorrow`() {
        upgraded(daily = true)
        saved[SharedPrefs.NOTIF_DAILY_MINUTE] = 22 * 60

        logic.scheduleReminder()

        nextRunIs("2027-01-11T15:00:00Z")
    }

    @Test
    fun `a daily reminder that is off is cancelled`() {
        upgraded(daily = false, bills = true)

        logic.scheduleReminder()

        verify { workManager.cancelUniqueWork("transaction_reminder_work_v2") }
        verify(exactly = 0) {
            workManager.enqueueUniquePeriodicWork("transaction_reminder_work_v2", any(), any())
        }
        verify(exactly = 0) { workManager.cancelUniqueWork("planned_payment_reminder_work") }
    }
}
