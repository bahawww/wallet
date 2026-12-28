package com.ivy.legacy.notification

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.model.TransactionType
import com.ivy.base.time.TimeProvider
import com.ivy.data.db.dao.read.CategoryDao
import com.ivy.data.db.dao.read.TransactionDao
import com.ivy.data.db.entity.CategoryEntity
import com.ivy.data.db.entity.TransactionEntity
import com.ivy.data.model.primitive.AssetCode
import com.ivy.ui.R
import com.ivy.wallet.android.notification.NotificationContent
import com.ivy.wallet.android.notification.NotificationService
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
import java.util.Locale
import java.util.UUID

class PlannedPaymentReminderWorkerTest {
    private val workManager = mockk<WorkManager>(relaxed = true)
    private val saved = mutableMapOf<String, Any>()
    private val sharedPrefs = mockk<SharedPrefs> {
        every { getBoolean(any(), any()) } answers { saved[firstArg()] as Boolean? ?: secondArg() }
        every { getInt(any(), any()) } answers { saved[firstArg()] as Int? ?: secondArg() }
    }
    private val transactionDao = mockk<TransactionDao>()
    private val categoryDao = mockk<CategoryDao>()
    private val appContext = mockk<Context>(relaxed = true) {
        every { resources.configuration.locales[0] } returns Locale("id", "ID")
    }
    private val notificationService = mockk<NotificationService>(relaxed = true)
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
        appContext = appContext,
        params = mockk(relaxed = true),
        transactionDao = transactionDao,
        plannedPaymentRuleDao = mockk { coEvery { findAll() } returns emptyList() },
        accountDao = mockk { coEvery { findById(any()) } returns null },
        categoryDao = categoryDao,
        currencyRepository = mockk { coEvery { getBaseCurrency() } returns AssetCode.unsafe("IDR") },
        notificationService = notificationService,
        sharedPrefs = sharedPrefs,
        appStarter = mockk(relaxed = true),
        timeProvider = timeProvider,
        transactionReminderLogic = TransactionReminderLogic(mockk(), sharedPrefs, timeProvider),
    )

    /** Before the upgrade to 3.0 ran. */
    private fun notifications(shown: Boolean) {
        saved[SharedPrefs.SHOW_NOTIFICATIONS] = shown
    }

    private fun upgraded(bills: Boolean, daily: Boolean = false) {
        saved[SharedPrefs.WALLET3_READY] = true
        saved[SharedPrefs.NOTIF_BILLS] = bills
        saved[SharedPrefs.NOTIF_DAILY] = daily
    }

    private fun billDueToday() {
        coEvery { transactionDao.findAllDueToBetween(any(), any()) } returns listOf(
            TransactionEntity(
                accountId = UUID.randomUUID(),
                type = TransactionType.EXPENSE,
                amount = 10.0,
                title = "Rent",
                dueDate = Instant.parse("2027-01-10T05:00:00Z"),
            )
        )
    }

    private fun notified(times: Int) = verify(exactly = times) {
        notificationService.show(any())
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
    fun `a bill notification expires at the end of its due day`() = runTest {
        notifications(shown = true)
        fun bill(dueDate: String) = TransactionEntity(
            accountId = UUID.randomUUID(),
            type = TransactionType.EXPENSE,
            amount = 10.0,
            dueDate = Instant.parse(dueDate),
        )
        val today = bill("2027-01-10T05:00:00Z")
        val tomorrow = bill("2027-01-11T05:00:00Z")
        coEvery { transactionDao.findAllDueToBetween(any(), any()) } returns listOf(today, tomorrow)
        val hour = 3_600_000L

        worker().doWork()

        listOf(today to 2 * hour, tomorrow to 26 * hour).forEach { (bill, timeout) ->
            verify {
                notificationService.show(
                    match { it.number == bill.id.hashCode() && it.timeoutMillis == timeout }
                )
            }
        }
    }

    @Test
    fun `two bills form a group with a summary, one bill has none`() = runTest {
        notifications(shown = true)
        fun bill(dueDate: String) = TransactionEntity(
            accountId = UUID.randomUUID(),
            type = TransactionType.EXPENSE,
            amount = 10.0,
            title = "Rent",
            dueDate = Instant.parse(dueDate),
        )
        coEvery { transactionDao.findAllDueToBetween(any(), any()) } returns listOf(
            bill("2027-01-11T05:00:00Z"),
            bill("2027-01-10T05:00:00Z"),
        )
        worker().doWork()

        verify(exactly = 2) { notificationService.show(match { it.group == "bills" }) }
        verify {
            notificationService.showBillSummary(
                listOf(LocalDate.parse("2027-01-11"), LocalDate.parse("2027-01-10")),
                false,
            )
        }
        verify(exactly = 0) { notificationService.dismissBillSummary() }

        billDueToday()
        worker().doWork()

        verify(exactly = 1) { notificationService.show(match { it.group == null }) }
        verify(exactly = 1) { notificationService.dismissBillSummary() }
        verify(exactly = 1) { notificationService.showBillSummary(any(), any()) }
    }

    @Test
    fun `a bill without a title is named after its category`() = runTest {
        notifications(shown = true)
        val water = CategoryEntity(name = "Water", color = 0)
        fun bill(title: String?, categoryId: UUID?) = TransactionEntity(
            accountId = UUID.randomUUID(),
            type = TransactionType.EXPENSE,
            amount = 10.0,
            title = title,
            categoryId = categoryId,
            dueDate = Instant.parse("2027-01-10T05:00:00Z"),
        )
        coEvery { categoryDao.findById(any()) } returns null
        coEvery { categoryDao.findById(water.id) } returns water
        coEvery { transactionDao.findAllDueToBetween(any(), any()) } returns listOf(
            bill("Rent", water.id),
            bill(" ", water.id),
            bill(null, UUID.randomUUID()),
            bill(null, null),
        )
        every { appContext.getString(R.string.expense) } returns "Expense"
        every { appContext.getString(R.string.k3_common_pair, *anyVararg()) } answers {
            secondArg<Array<Any>>().first().toString()
        }
        val shown = mutableListOf<NotificationContent>()
        every { notificationService.show(capture(shown)) } returns Unit

        worker().doWork()

        shown.map { it.text.title } shouldBe listOf("Rent", "Water", "Expense", "Expense")
    }

    @Test
    fun `before the upgrade the one switch of 2_0 stands for the bills`() = runTest {
        billDueToday()
        saved[SharedPrefs.NOTIF_BILLS] = false
        notifications(shown = true)
        worker().doWork()
        notified(1)

        saved[SharedPrefs.NOTIF_BILLS] = true
        notifications(shown = false)
        worker().doWork()
        notified(1)
    }

    @Test
    fun `with the bill switch off nothing is shown and the run still moves to 9`() = runTest {
        billDueToday()
        notifications(shown = true)
        upgraded(bills = false)

        worker().doWork()

        notified(0)
        nextRunIsTomorrowAt9()
    }

    @Test
    fun `with the bill switch on the bill is shown`() = runTest {
        billDueToday()
        notifications(shown = false)
        upgraded(bills = true)

        worker().doWork()

        notified(1)
    }

    @Test
    fun `the time of the daily reminder does not move the bills`() = runTest {
        billDueToday()
        upgraded(bills = true)
        saved[SharedPrefs.NOTIF_DAILY_MINUTE] = 450

        worker().doWork()

        nextRunIsTomorrowAt9()
    }

    @Test
    fun `before 9 the next bill reminder is today`() = runTest {
        billDueToday()
        upgraded(bills = true)
        // 08:00 in Jakarta
        every { timeProvider.utcNow() } returns Instant.parse("2027-01-10T01:00:00Z")

        worker().doWork()

        val request = slot<PeriodicWorkRequest>()
        verify { workManager.enqueueUniquePeriodicWork(any(), any(), capture(request)) }
        request.captured.workSpec.nextScheduleTimeOverride shouldBe
            Instant.parse("2027-01-10T02:00:00Z").toEpochMilli()
    }

    @Test
    fun `a bill reminder that is off is cancelled`() {
        upgraded(bills = false, daily = true)

        TransactionReminderLogic(mockk(), sharedPrefs, timeProvider).scheduleReminder()

        verify { workManager.cancelUniqueWork("planned_payment_reminder_work") }
        verify(exactly = 0) {
            workManager.enqueueUniquePeriodicWork("planned_payment_reminder_work", any(), any())
        }
        verify(exactly = 0) { workManager.cancelUniqueWork("transaction_reminder_work_v2") }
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
