package com.ivy.settings

import com.ivy.legacy.datamodel.Settings
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.Theme
import com.ivy.base.legacy.appContext
import com.ivy.base.legacy.refreshWidget
import com.ivy.legacy.IvyWalletCtx
import com.ivy.legacy.LogoutLogic
import com.ivy.wallet.domain.action.settings.SettingsAct
import com.ivy.legacy.domain.action.settings.UpdateSettingsAct
import com.ivy.widget.balance.WalletBalanceWidgetReceiver
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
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
import java.math.BigDecimal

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

    private fun createViewModel(
        ivyContext: IvyWalletCtx = mockk(),
        sharedPrefs: SharedPrefs = mockk(),
        settingsAct: SettingsAct = mockk(),
        updateSettingsAct: UpdateSettingsAct = mockk(),
    ) = SettingsViewModel(
        settingsDao = mockk(),
        settingsWriter = mockk(),
        settingsAct = settingsAct,
        updateSettingsAct = updateSettingsAct,
        ivyContext = ivyContext,
        sharedPrefs = sharedPrefs,
        startDayOfMonthAct = mockk(),
        updateStartDayOfMonthAct = mockk(),
        changeBaseCurrency = mockk(),
        logoutLogic = logoutLogic,
        autoBackup = mockk(),
        backupDataUseCase = mockk(),
        exportCsvUseCase = mockk(),
        transactionRepository = mockk(),
        accountRepository = mockk(),
        ruleDao = mockk(),
        budgetDao = mockk(),
        goalDao = mockk(),
        loanDao = mockk(),
        timeProvider = mockk(),
        timeConverter = mockk(),
        context = mockk(),
    )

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

    @Test
    fun `total and account balance hide switches persist to preferences`() {
        val stored = mutableMapOf<String, Boolean>()
        val sharedPrefs = mockk<SharedPrefs>(relaxed = true) {
            every { putBoolean(any(), any()) } answers {
                stored[firstArg()] = secondArg()
            }
        }
        val vm = createViewModel(sharedPrefs = sharedPrefs)

        vm.onEvent(SettingsEvent.SetHideTotalBalance(true))
        vm.onEvent(SettingsEvent.SetHideAccountBalances(true))

        stored[SharedPrefs.HIDE_TOTAL_BALANCE] shouldBe true
        stored[SharedPrefs.HIDE_ACCOUNT_BALANCES] shouldBe true
    }

    @Test
    fun `the widget is refreshed and the toast sent after all data is deleted`() {
        var isDone = false

        createViewModel().onEvent(SettingsEvent.DeleteAllUserData { isDone = true })

        isDone shouldBe true
        coVerifyOrder {
            logoutLogic.logout()
            refreshWidget(WalletBalanceWidgetReceiver::class.java)
        }
    }
}
