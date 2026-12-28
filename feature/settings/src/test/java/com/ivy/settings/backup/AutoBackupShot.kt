package com.ivy.settings.backup

import androidx.compose.runtime.Composable
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.legacy.backup.AutoBackupFrequency
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitOpen
import com.ivy.ui.testing.kit.KitShot
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.LocalTime

/** The pictures of layar/backup.md. */
@RunWith(TestParameterInjector::class)
class AutoBackupShot : KitShot() {
    private val on = AutoBackupState(
        isOn = true,
        status = BackupStatus.Saved,
        lastDay = LocalDate.of(2026, 12, 24),
        lastTime = LocalTime.of(9, 24),
        frequency = AutoBackupFrequency.DAILY,
        folderName = "Backup",
        message = null,
    )
    private val never = on.copy(lastDay = null, lastTime = null)
    private val off = never.copy(isOn = false, status = BackupStatus.Off, folderName = null)

    @Composable
    private fun Page(state: AutoBackupState, line: Float? = null): Unit =
        AutoBackupUi(state, line, AutoBackupActions({}, {}, {}), onEvent = {})

    private fun page(picture: String, state: AutoBackupState, frame: KitFrame = KitFrame.L): Unit =
        shot(picture, frame) { Page(state) }

    @Test
    fun saved(@TestParameter("L", "D", "K") frame: KitFrame): Unit = page("backup", on, frame)

    @Test
    fun off(): Unit = page("backup-mati", off)

    @Test
    fun running(): Unit = shot("backup-jalan", KitFrame.L) { Page(never.copy(status = BackupStatus.Running), .55f) }

    @Test
    fun waiting(): Unit = page(
        "backup-nunggu",
        on.copy(status = BackupStatus.Waiting, lastDay = LocalDate.of(2026, 12, 23)),
    )

    @Test
    fun full(): Unit = page("backup-gagal", on.copy(status = BackupStatus.StorageFull))

    @Test
    fun lost(): Unit = page("backup-hilang", on.copy(status = BackupStatus.FolderLost), KitFrame.D)

    @Test
    fun noAccount(): Unit = page("backup-tanpa-akun", never.copy(status = BackupStatus.NoAccount))

    @Test
    fun refused(): Unit = shot(
        "backup-tolak",
        KitFrame.L,
        open = KitOpen(toast = KitToast("Folder Foto nggak bisa buat backup", "Ganti", isError = true)),
    ) { Page(off) }
}
