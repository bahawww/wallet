package com.ivy.settings.backup

import android.net.Uri
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.time.impl.TestTimeConverter
import com.ivy.data.backup.AutoBackupResult
import com.ivy.data.backup.BackupFolder
import com.ivy.data.db.dao.read.AccountDao
import com.ivy.legacy.backup.AutoBackup
import com.ivy.legacy.backup.AutoBackupFrequency
import com.ivy.legacy.backup.AutoBackupProgress
import com.ivy.legacy.backup.AutoBackupSettings
import com.ivy.ui.testing.runTest
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime

class AutoBackupViewModelTest {
    private val folder = mockk<Uri> { every { lastPathSegment } returns "Foto" }
    private val stored = MutableStateFlow<AutoBackupSettings?>(null)
    private val doing = MutableStateFlow<AutoBackupProgress?>(null)
    private val autoBackup = mockk<AutoBackup>(relaxed = true) {
        every { settings } returns stored
        every { progress } returns doing
    }
    private var lastBackupAt = 0L
    private var isFull = false

    private val viewModel = AutoBackupViewModel(
        autoBackup = autoBackup,
        backupFolder = mockk<BackupFolder> { every { name(any()) } returns "Foto" },
        sharedPrefs = mockk<SharedPrefs> {
            every { getLong(SharedPrefs.LAST_BACKUP_AT, 0L) } answers { lastBackupAt }
        },
        accountDao = mockk<AccountDao> { coEvery { findAll() } returns listOf(mockk()) },
        space = mockk { every { isFull() } answers { isFull } },
        timeConverter = TestTimeConverter(),
    )

    private fun on(lastSuccess: Instant? = null, result: AutoBackupResult? = null) = AutoBackupSettings(
        folder = folder,
        folderName = "Backup",
        since = LocalDateTime.of(2026, 1, 1, 0, 0),
        frequency = AutoBackupFrequency.WEEKLY,
        lastSuccess = lastSuccess,
        lastResult = result,
    )

    @Test
    fun `off without a backup`() {
        viewModel.runTest {
            status shouldBe BackupStatus.Off
            lastDay shouldBe null
            folderName shouldBe null
        }
    }

    @Test
    fun `the time is shown only for an automatic backup`() {
        stored.value = on(lastSuccess = Instant.ofEpochMilli(5_000), result = AutoBackupResult.SAVED)
        lastBackupAt = 4_000

        viewModel.runTest {
            status shouldBe BackupStatus.Saved
            (lastTime != null) shouldBe true
        }
    }

    @Test
    fun `a backup saved by hand is newer`() {
        stored.value = on(lastSuccess = Instant.ofEpochMilli(5_000))
        lastBackupAt = 6_000

        viewModel.runTest {
            lastTime shouldBe null
            (lastDay != null) shouldBe true
        }
    }

    @Test
    fun `a failed run on a full phone`() {
        stored.value = on(result = AutoBackupResult.FAILED)
        isFull = true

        viewModel.runTest {
            status shouldBe BackupStatus.StorageFull
        }
    }

    @Test
    fun `running wins over the last result`() {
        stored.value = on(result = AutoBackupResult.FOLDER_LOST)
        doing.value = AutoBackupProgress.RUNNING

        viewModel.runTest {
            status shouldBe BackupStatus.Running
        }
    }

    @Test
    fun `a refused folder is named`() {
        coEvery { autoBackup.chooseFolder(folder) } returns false

        viewModel.runTest(events = listOf(AutoBackupEvent.FolderPicked(folder))) {
            message shouldBe BackupMessage.Refused("Foto")
        }
    }

    @Test
    fun `the switch, the frequency and back up now`() {
        viewModel.runTest(
            events = listOf(
                AutoBackupEvent.PickFrequency(AutoBackupFrequency.WEEKLY),
                AutoBackupEvent.BackUpNow,
                AutoBackupEvent.TurnOff,
            )
        ) {}

        coVerify { autoBackup.setFrequency(AutoBackupFrequency.WEEKLY) }
        coVerify { autoBackup.backUpNow() }
        coVerify { autoBackup.turnOff() }
    }
}
