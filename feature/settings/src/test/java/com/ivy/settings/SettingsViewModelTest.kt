package com.ivy.settings

import android.net.Uri
import com.ivy.base.Toaster
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.Theme
import com.ivy.base.legacy.appContext
import com.ivy.base.legacy.refreshWidget
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.LogoutLogic
import com.ivy.legacy.backup.AutoBackup
import com.ivy.legacy.datamodel.Settings
import com.ivy.legacy.domain.action.settings.UpdateSettingsAct
import com.ivy.ui.R
import com.ivy.wallet.domain.action.settings.SettingsAct
import com.ivy.widget.balance.WalletBalanceWidgetReceiver
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import io.mockk.verify
import java.math.BigDecimal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    private val logoutLogic = mockk<LogoutLogic>(relaxed = true)

    @Before
    fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        mockkStatic("com.ivy.base.legacy.GlobalUtilsKt")
        every { refreshWidget(any()) } returns Unit
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        unmockkAll()
    }

    @Test
    fun `the AMOLED switch is stored and applies at once`() {
        val sharedPrefs = mockk<SharedPrefs>(relaxed = true)
        appContext = mockk(relaxed = true)
        val ivyContext = IvyWalletCtx()
        val viewModel = createViewModel(ivyContext = ivyContext, sharedPrefs = sharedPrefs)

        viewModel.onEvent(SettingsEvent.SetAmoledDark(true))

        ivyContext.amoledDark shouldBe true
        verify { sharedPrefs.putBoolean(SharedPrefs.AMOLED_DARK_MODE, true) }
    }

    @Test
    fun `a picked theme is stored and applies at once`() {
        appContext = mockk(relaxed = true)
        val ivyContext = IvyWalletCtx()
        val settings = Settings(Theme.AUTO, "USD", BigDecimal.ZERO, "Me")
        val settingsAct = mockk<SettingsAct> { coEvery { getSettings() } returns settings }
        val updateSettingsAct = mockk<UpdateSettingsAct>(relaxed = true)

        createViewModel(
            ivyContext = ivyContext,
            settingsAct = settingsAct,
            updateSettingsAct = updateSettingsAct,
        ).onEvent(SettingsEvent.SetTheme(Theme.DARK))

        ivyContext.theme shouldBe Theme.DARK
        coVerify { updateSettingsAct(settings.copy(theme = Theme.DARK)) }
    }

    private fun createViewModel(
        ivyContext: IvyWalletCtx = mockk(),
        sharedPrefs: SharedPrefs = mockk(),
        autoBackup: AutoBackup = mockk(),
        toaster: Toaster = mockk(),
        settingsAct: SettingsAct = mockk(),
        updateSettingsAct: UpdateSettingsAct = mockk(),
    ) = SettingsViewModel(
        settingsDao = mockk(),
        ivyContext = ivyContext,
        logoutLogic = logoutLogic,
        sharedPrefs = sharedPrefs,
        backupDataUseCase = mockk(),
        startDayOfMonthAct = mockk(),
        updateStartDayOfMonthAct = mockk(),
        syncExchangeRatesUseCase = mockk(),
        settingsAct = settingsAct,
        updateSettingsAct = updateSettingsAct,
        settingsWriter = mockk(),
        exportCsvUseCase = mockk(),
        toaster = toaster,
        transactionReminderLogic = mockk(),
        autoBackup = autoBackup,
        timeFormatter = mockk(),
        context = mockk()
    )

    @Test
    fun `the balance widget is refreshed after all data is deleted`() {
        val viewModel = createViewModel()

        viewModel.onEvent(SettingsEvent.DeleteAllUserData)

        coVerifyOrder {
            logoutLogic.logout()
            refreshWidget(WalletBalanceWidgetReceiver::class.java)
        }
    }

    @Test
    fun `a cancelled folder picker leaves the automatic backup off`() {
        val autoBackup = mockk<AutoBackup>(relaxed = true)

        createViewModel(autoBackup = autoBackup).onEvent(SettingsEvent.AutoBackupFolderPicked(null))

        coVerify(exactly = 0) { autoBackup.chooseFolder(any()) }
    }

    @Test
    fun `a folder that cannot be used is reported`() {
        val folder = mockk<Uri>()
        val autoBackup = mockk<AutoBackup> { coEvery { chooseFolder(folder) } returns false }
        val toaster = mockk<Toaster>(relaxed = true)

        createViewModel(autoBackup = autoBackup, toaster = toaster)
            .onEvent(SettingsEvent.AutoBackupFolderPicked(folder))

        coVerify { toaster.show(R.string.auto_backup_folder_refused, any()) }
    }
}
