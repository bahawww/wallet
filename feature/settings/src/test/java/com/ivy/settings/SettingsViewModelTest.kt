package com.ivy.settings

import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.appContext
import com.ivy.base.legacy.refreshWidget
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.LogoutLogic
import com.ivy.widget.balance.WalletBalanceWidgetReceiver
import io.kotest.matchers.shouldBe
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import io.mockk.verify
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

    private fun createViewModel(
        ivyContext: IvyWalletCtx = mockk(),
        sharedPrefs: SharedPrefs = mockk(),
    ) = SettingsViewModel(
        settingsDao = mockk(),
        ivyContext = ivyContext,
        logoutLogic = logoutLogic,
        sharedPrefs = sharedPrefs,
        backupDataUseCase = mockk(),
        startDayOfMonthAct = mockk(),
        updateStartDayOfMonthAct = mockk(),
        syncExchangeRatesUseCase = mockk(),
        settingsAct = mockk(),
        updateSettingsAct = mockk(),
        settingsWriter = mockk(),
        exportCsvUseCase = mockk(),
        toaster = mockk(),
        transactionReminderLogic = mockk(),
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
}
