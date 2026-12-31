package com.ivy.settings

import androidx.compose.runtime.Composable
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.base.legacy.Theme
import com.ivy.ui.kit.frame.KitTab
import com.ivy.ui.kit.model.FileJob
import com.ivy.ui.testing.kit.KitFixture
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitOpen
import com.ivy.ui.testing.kit.KitShot
import com.ivy.ui.testing.kit.floatingOn
import io.mockk.mockk
import kotlinx.collections.immutable.persistentSetOf
import org.junit.Test
import org.junit.runner.RunWith

/** The pictures `setting-*` and `backup-simpan` etc. of docs/wallet-3/gambar. */
@RunWith(TestParameterInjector::class)
class SettingsShot : KitShot() {

    private val base = SettingsState(
        theme = Theme.AUTO,
        name = "Bahar",
        currencyCode = "IDR",
        startDay = 1,
        notifyingKinds = persistentSetOf(),
        lockApp = false,
        hideBalance = false,
        hideTotalBalance = false,
        hideAccountBalances = false,
        backup = BackupValue.Never,
        autoBackup = AutoBackupValue.Off,
        deletion = null,
        isDeleting = false,
        export = null,
    )

    private val today = BackupValue.At(KitFixture.Today)

    private fun settings(
        picture: String,
        frame: KitFrame,
        state: SettingsState = base,
        open: KitOpen = KitOpen(),
        height: Int = frame.height,
        sheet: SettingsSheet = SettingsSheet.None,
        isNotifying: Boolean = false,
    ): Unit = shot(
        picture = picture,
        frame = frame,
        floating = floatingOn(KitTab.More),
        open = open,
        height = height,
    ) { Screen(state, sheet, isNotifying) }

    @Composable
    private fun Screen(state: SettingsState, sheet: SettingsSheet, isNotifying: Boolean) {
        SettingsUi(
            state = state,
            home = SettingsHomeFixture.state(state.startDay ?: 1).copy(
                hideBalance = state.hideBalance,
                hideTotalBalance = state.hideTotalBalance,
                hideAccountBalances = state.hideAccountBalances,
            ),
            clock = "17.20",
            isNotifying = isNotifying,
            onEvent = {},
            actions = SettingsActions(onOpen = {}, onBack = {}, root = { mockk() }),
            start = sheet,
        )
    }

    @Test
    fun setting(@TestParameter("L", "D", "K") frame: KitFrame): Unit = settings("setting", frame)

    @Test
    fun full(): Unit = settings("setting-penuh", KitFrame.L, height = 1500)

    @Test
    fun folderLost(): Unit = settings(
        picture = "setting-bawah",
        frame = KitFrame.D,
        state = base.copy(
            startDay = 25,
            lockApp = true,
            backup = today,
            autoBackup = AutoBackupValue.FolderLost,
        ),
        open = KitOpen(scroll = 900),
        isNotifying = true,
    )

    @Test
    fun hide(): Unit = settings("setting-hide", KitFrame.L, base.copy(hideBalance = true))

    @Test
    fun language(): Unit = settings("setting-bahasa", KitFrame.L, sheet = SettingsSheet.Language)

    @Test
    fun currency(): Unit = settings("setting-uang", KitFrame.L, sheet = SettingsSheet.Currency)

    @Test
    fun payday(): Unit = settings(
        picture = "setting-awal",
        frame = KitFrame.L,
        state = base.copy(startDay = 25),
        sheet = SettingsSheet.StartDay,
    )

    @Test
    fun startDaySmall(): Unit = settings("setting-awal", KitFrame.K, sheet = SettingsSheet.StartDay)

    @Test
    fun delete(): Unit = settings(
        picture = "setting-hapus",
        frame = KitFrame.L,
        state = base.copy(deletion = DeletePrompt(DeletedThing.Transactions, 969, hasBackup = false)),
        open = KitOpen(scroll = 560),
    )

    @Test
    fun deleteWithBackup(): Unit = settings(
        picture = "setting-hapus-backup",
        frame = KitFrame.D,
        state = base.copy(
            backup = today,
            deletion = DeletePrompt(DeletedThing.Transactions, 969, hasBackup = true),
        ),
        open = KitOpen(scroll = 560),
    )

    @Test
    fun saving(): Unit = settings(
        picture = "backup-simpan",
        frame = KitFrame.L,
        state = base.copy(export = FileJob.Running("WalletBackup_20261224-1720.zip")),
    )

    @Test
    fun saved(@TestParameter("L", "D") frame: KitFrame): Unit = settings(
        picture = "backup-jadi",
        frame = frame,
        state = base.copy(
            backup = today,
            export = FileJob.Done("WalletBackup_20261224-1720.zip"),
        ),
    )

    @Test
    fun saveFailed(): Unit = settings(
        picture = "backup-gagal-simpan",
        frame = KitFrame.L,
        state = base.copy(export = FileJob.Failed(isBackup = true, isFull = true)),
    )
}
