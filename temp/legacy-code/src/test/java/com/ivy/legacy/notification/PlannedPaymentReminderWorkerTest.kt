package com.ivy.legacy.notification

import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.time.TimeProvider
import com.ivy.data.db.dao.read.TransactionDao
import com.ivy.wallet.domain.deprecated.logic.notification.TransactionReminderLogic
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
import java.time.ZoneId

class PlannedPaymentReminderWorkerTest {
    private val workManager = mockk<WorkManager>(relaxed = true)
    private val sharedPrefs = mockk<SharedPrefs>()
    private val transactionDao = mockk<TransactionDao>()
    private val timeProvider = mockk<TimeProvider> {
        every { getZoneId() } returns ZoneId.of("Asia/Jakarta")
        // 22:00 in Jakarta: a run that was late because the phone was off
        every { utcNow() } returns Instant.parse("2027-01-10T15:00:00Z")
        every { localDateNow() } returns LocalDate.parse("2027-01-10")
    }

    @Before
    fun setup() {
        mockkStatic(WorkManager::class)
        every { WorkManager.getInstance(any()) } returns workManager
    }

    @After
    fun tearDown() = unmockkStatic(WorkManager::class)

    private fun worker() = PlannedPaymentReminderWorker(
        appContext = mockk(relaxed = true),
        params = mockk(relaxed = true),
        transactionDao = transactionDao,
        plannedPaymentRuleDao = mockk(),
        accountDao = mockk(),
        currencyRepository = mockk(),
        notificationService = mockk(),
        sharedPrefs = sharedPrefs,
        appStarter = mockk(),
        timeProvider = timeProvider,
        features = mockk {
            every { hideZeroDecimalsOfIdr } returns mockk { coEvery { isEnabled(any()) } returns false }
        },
        transactionReminderLogic = TransactionReminderLogic(mockk(), sharedPrefs, timeProvider),
    )

    private fun notifications(shown: Boolean) {
        every { sharedPrefs.getBoolean(SharedPrefs.SHOW_NOTIFICATIONS, true) } returns shown
    }

    private fun nextRunIsTomorrowAt9() {
        val request = slot<PeriodicWorkRequest>()
        verify {
            workManager.enqueueUniquePeriodicWork(
                "planned_payment_reminder_work",
                ExistingPeriodicWorkPolicy.UPDATE,
                capture(request),
            )
        }
        request.captured.workSpec.nextScheduleTimeOverride shouldBe
            Instant.parse("2027-01-11T02:00:00Z").toEpochMilli()
    }

    @Test
    fun `a late run moves the next one back to 9 also with notifications off`() = runTest {
        notifications(shown = false)

        worker().doWork()

        nextRunIsTomorrowAt9()
    }

    @Test
    fun `a failed run still moves the next one to 9`() = runTest {
        notifications(shown = true)
        coEvery { transactionDao.findAllDueToBetween(any(), any()) } throws IllegalStateException("broken")

        worker().doWork()

        nextRunIsTomorrowAt9()
    }

    @Test
    fun `the start of the app keeps the scheduled bill reminder`() {
        notifications(shown = true)

        TransactionReminderLogic(mockk(), sharedPrefs, timeProvider).scheduleReminder()

        verify {
            workManager.enqueueUniquePeriodicWork(
                "planned_payment_reminder_work",
                ExistingPeriodicWorkPolicy.KEEP,
                any(),
            )
        }
    }
}
