package com.ivy.settings

import com.ivy.base.legacy.refreshWidget
import com.ivy.legacy.LogoutLogic
import com.ivy.widget.balance.WalletBalanceWidgetReceiver
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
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
    fun `the balance widget is refreshed after all data is deleted`() {
        val viewModel = SettingsViewModel(
            settingsDao = mockk(),
            ivyContext = mockk(),
            logoutLogic = logoutLogic,
            sharedPrefs = mockk(),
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

        viewModel.onEvent(SettingsEvent.DeleteAllUserData)

        coVerifyOrder {
            logoutLogic.logout()
            refreshWidget(WalletBalanceWidgetReceiver::class.java)
        }
    }
}
