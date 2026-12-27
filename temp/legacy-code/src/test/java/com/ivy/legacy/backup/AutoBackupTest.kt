package com.ivy.legacy.backup

import android.app.PendingIntent
import android.net.Uri
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ListenableWorker.Result
import androidx.work.OneTimeWorkRequest
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ivy.base.TestDispatchersProvider
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.time.TimeProvider
import com.ivy.data.backup.AutoBackupResult
import com.ivy.data.backup.AutoBackupUseCase
import com.ivy.data.backup.BackupFolder
import com.ivy.wallet.android.notification.NotificationService
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.concurrent.TimeUnit

class AutoBackupTest {
    private val saved = mutableMapOf<String, Any?>()
    private val sharedPrefs = mockk<SharedPrefs> {
        every { getString(any(), any()) } answers { saved[firstArg()] as String? ?: secondArg() }
        every { getLong(any(), any()) } answers { saved[firstArg()] as Long? ?: secondArg() }
        every { getBoolean(any(), any()) } answers { saved[firstArg()] as Boolean? ?: secondArg() }
        every { putString(any(), any()) } answers { saved[firstArg()] = secondArg() }
        every { putLong(any(), any()) } answers { saved[firstArg()] = secondArg<Long>() }
        every { putBoolean(any(), any()) } answers { saved[firstArg()] = secondArg<Boolean>() }
        every { remove(any()) } answers { saved.remove(firstArg<String>()) }
    }
    private val workManager = mockk<WorkManager>(relaxed = true)
    private val backupFolder = mockk<BackupFolder>(relaxed = true) {
        every { name(any()) } returns "Backups"
    }
    private val useCase = mockk<AutoBackupUseCase>()
    private val notificationService = mockk<NotificationService>(relaxed = true)
    private val folder = Uri.parse("content://first")

    @Before
    fun setup() {
        mockkStatic(WorkManager::class, PendingIntent::class)
        every { PendingIntent.getActivity(any(), any(), any(), any()) } returns mockk()
        every { WorkManager.getInstance(any()) } returns workManager
        coEvery { useCase.backUp(any(), any()) } returns AutoBackupResult.SAVED
    }

    @After
    fun tearDown() = unmockkStatic(WorkManager::class, PendingIntent::class)

    private fun autoBackup() = AutoBackup(
        context = mockk(),
        sharedPrefs = sharedPrefs,
        backupFolder = backupFolder,
        autoBackupUseCase = useCase,
        timeProvider = mockk<TimeProvider> {
            every { utcNow() } returns NOW
            every { localNow() } returns LocalDateTime.ofInstant(NOW, ZoneOffset.UTC)
        },
        dispatchers = TestDispatchersProvider,
    )

    private fun worker(autoBackup: AutoBackup, attempt: Int = 0) = AutoBackupWorker(
        appContext = mockk(relaxed = true),
        params = mockk<WorkerParameters>(relaxed = true) { every { runAttemptCount } returns attempt },
        autoBackup = autoBackup,
        notificationService = notificationService,
        sharedPrefs = sharedPrefs,
        appStarter = mockk(relaxed = true),
    )

    private fun announcedTimes(times: Int) =
        verify(exactly = times) { notificationService.showNotification(any(), any()) }

    @Test
    fun `it is off until a folder was picked`() = runTest {
        val autoBackup = autoBackup()

        autoBackup.settings.value.shouldBeNull()
        autoBackup.keepScheduled()
        autoBackup.run().shouldBeNull()

        verify(exactly = 0) { workManager.enqueueUniquePeriodicWork(any(), any(), any()) }
        coVerify(exactly = 0) { useCase.backUp(any(), any()) }
    }

    @Test
    fun `a picked folder turns it on, schedules it and backs up at once`() = runTest {
        val periodic = slot<PeriodicWorkRequest>()
        val now = slot<OneTimeWorkRequest>()

        autoBackup().chooseFolder(folder) shouldBe true

        verify {
            backupFolder.keepAccess(folder)
            workManager.enqueueUniquePeriodicWork(any(), any(), capture(periodic))
            workManager.enqueueUniqueWork(any<String>(), ExistingWorkPolicy.REPLACE, capture(now))
        }
        periodic.captured.workSpec.intervalDuration shouldBe TimeUnit.DAYS.toMillis(1)
        listOf(periodic.captured, now.captured).forEach {
            it.workSpec.constraints.requiresBatteryNotLow() shouldBe true
            it.workSpec.constraints.requiresStorageNotLow() shouldBe true
        }
        // It is still on after a restart of the app
        autoBackup().settings.value.shouldNotBeNull().folderName shouldBe "Backups"
    }

    @Test
    fun `a folder without a lasting permission leaves it off`() = runTest {
        every { backupFolder.keepAccess(folder) } throws SecurityException("not persistable")
        val autoBackup = autoBackup()

        autoBackup.chooseFolder(folder) shouldBe false

        autoBackup.settings.value.shouldBeNull()
        verify(exactly = 0) { workManager.enqueueUniqueWork(any<String>(), any(), any<OneTimeWorkRequest>()) }
    }

    @Test
    fun `the start of the app keeps the running period`() = runTest {
        autoBackup().chooseFolder(folder)

        autoBackup().keepScheduled()

        verify(exactly = 1) {
            workManager.enqueueUniquePeriodicWork(any(), ExistingPeriodicWorkPolicy.KEEP, any())
        }
    }

    @Test
    fun `weekly runs every 7 days`() = runTest {
        val autoBackup = autoBackup()
        autoBackup.chooseFolder(folder)

        autoBackup.setFrequency(AutoBackupFrequency.WEEKLY)

        val requests = mutableListOf<PeriodicWorkRequest>()
        verify {
            workManager.enqueueUniquePeriodicWork(any(), ExistingPeriodicWorkPolicy.UPDATE, capture(requests))
        }
        requests.last().workSpec.intervalDuration shouldBe TimeUnit.DAYS.toMillis(7)
        autoBackup.settings.value?.frequency shouldBe AutoBackupFrequency.WEEKLY
    }

    @Test
    fun `turning it off cancels the work and releases the folder`() = runTest {
        val autoBackup = autoBackup()
        autoBackup.chooseFolder(folder)

        autoBackup.turnOff()

        autoBackup.settings.value.shouldBeNull()
        verify {
            workManager.cancelUniqueWork("auto_backup_work")
            workManager.cancelUniqueWork("auto_backup_now_work")
            backupFolder.releaseAccess(folder)
        }
    }

    @Test
    fun `the folder is released only after the run that uses it`() = runTest {
        val autoBackup = autoBackup()
        autoBackup.chooseFolder(folder)
        val writing = CompletableDeferred<AutoBackupResult>()
        coEvery { useCase.backUp(folder, any()) } coAnswers { writing.await() }
        val run = async(start = CoroutineStart.UNDISPATCHED) { autoBackup.run() }

        val turnOff = async(start = CoroutineStart.UNDISPATCHED) { autoBackup.turnOff() }
        verify(exactly = 0) { backupFolder.releaseAccess(any()) }
        writing.complete(AutoBackupResult.SAVED)
        turnOff.await()

        run.await().shouldBeNull()
        verify { backupFolder.releaseAccess(folder) }
        saved.keys shouldBe setOf(SharedPrefs.AUTO_BACKUP_FOLDER_NAME)
    }

    @Test
    fun `another folder releases the old one and forgets its status`() = runTest {
        val autoBackup = autoBackup()
        autoBackup.chooseFolder(folder)
        autoBackup.run()
        autoBackup.settings.value?.lastSuccess shouldBe NOW

        autoBackup.chooseFolder(Uri.parse("content://second"))

        verify { backupFolder.releaseAccess(folder) }
        autoBackup.settings.value.shouldNotBeNull().lastSuccess.shouldBeNull()
    }

    @Test
    fun `a lost folder is announced once until a backup succeeds again`() = runTest {
        val autoBackup = autoBackup()
        autoBackup.chooseFolder(folder)
        suspend fun runWith(result: AutoBackupResult): Result {
            coEvery { useCase.backUp(any(), any()) } returns result
            return worker(autoBackup).doWork()
        }

        runWith(AutoBackupResult.FOLDER_LOST) shouldBe Result.failure()
        runWith(AutoBackupResult.FOLDER_LOST) shouldBe Result.failure()
        announcedTimes(1)
        autoBackup.settings.value?.lastResult shouldBe AutoBackupResult.FOLDER_LOST

        runWith(AutoBackupResult.SAVED) shouldBe Result.success()
        runWith(AutoBackupResult.FOLDER_LOST)
        announcedTimes(2)
    }

    @Test
    fun `a lost folder is not announced with notifications off`() = runTest {
        saved[SharedPrefs.SHOW_NOTIFICATIONS] = false
        val autoBackup = autoBackup()
        autoBackup.chooseFolder(folder)
        coEvery { useCase.backUp(any(), any()) } returns AutoBackupResult.FOLDER_LOST

        worker(autoBackup).doWork()

        announcedTimes(0)
    }

    @Test
    fun `before the upgrade the one switch of 2_0 stands for the backup`() = runTest {
        saved[SharedPrefs.SHOW_NOTIFICATIONS] = true
        saved[SharedPrefs.NOTIF_BACKUP] = false
        val autoBackup = autoBackup()
        autoBackup.chooseFolder(folder)
        coEvery { useCase.backUp(any(), any()) } returns AutoBackupResult.FOLDER_LOST

        worker(autoBackup).doWork()

        announcedTimes(1)
    }

    @Test
    fun `after the upgrade the backup switch decides about the announcement`() = runTest {
        saved[SharedPrefs.WALLET3_READY] = true
        saved[SharedPrefs.SHOW_NOTIFICATIONS] = true
        saved[SharedPrefs.NOTIF_BACKUP] = false
        val autoBackup = autoBackup()
        autoBackup.chooseFolder(folder)
        coEvery { useCase.backUp(any(), any()) } returns AutoBackupResult.FOLDER_LOST

        worker(autoBackup).doWork()
        announcedTimes(0)

        saved[SharedPrefs.SHOW_NOTIFICATIONS] = false
        saved[SharedPrefs.NOTIF_BACKUP] = true
        worker(autoBackup).doWork()
        announcedTimes(1)
    }

    @Test
    fun `an error is retried and announced when the retries are used up`() = runTest {
        val autoBackup = autoBackup()
        autoBackup.chooseFolder(folder)
        coEvery { useCase.backUp(any(), any()) } returns AutoBackupResult.FAILED

        worker(autoBackup, attempt = 0).doWork() shouldBe Result.retry()
        announcedTimes(0)
        worker(autoBackup, attempt = 3).doWork() shouldBe Result.failure()
        announcedTimes(1)
    }

    private companion object {
        val NOW: Instant = Instant.parse("2026-12-24T02:30:05Z")
    }
}
