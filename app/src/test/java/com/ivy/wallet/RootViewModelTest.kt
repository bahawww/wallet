package com.ivy.wallet

import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.Theme
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.legacy.IvyWalletCtx
import com.ivy.navigation.MainScreen
import com.ivy.navigation.Navigation
import com.ivy.navigation.SettingsScreen
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Test

class RootViewModelTest {
    private val navigation = mockk<Navigation>(relaxed = true)
    private val sharedPrefs = mockk<SharedPrefs>(relaxed = true)
    private lateinit var viewModel: RootViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        every { sharedPrefs.getBoolean(SharedPrefs.ONBOARDING_COMPLETED, false) } returns true
        viewModel = createViewModel()
    }

    private fun createViewModel(
        ivyContext: IvyWalletCtx = mockk(relaxed = true),
        settingsDao: SettingsDao = mockk { coEvery { findAll() } returns emptyList() },
        navigation: Navigation = this.navigation,
    ) = RootViewModel(
        ivyContext = ivyContext,
        nav = navigation,
        settingsDao = settingsDao,
        sharedPrefs = sharedPrefs,
        transactionReminderLogic = mockk(relaxed = true),
        legalRepo = mockk(relaxed = true),
    )

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `activity recreation does not navigate again`() {
        viewModel.start(systemDarkMode = false, intent = mockk(relaxed = true))
        verify(timeout = 5_000, exactly = 1) { navigation.navigateTo(MainScreen) }

        viewModel.start(systemDarkMode = true, intent = mockk(relaxed = true))
        Thread.sleep(500)
        verify(exactly = 1) { navigation.navigateTo(MainScreen) }
    }

    @Test
    fun `a new activity does not go back to the screens of the old one`() {
        val navigation = Navigation()
        navigation.navigateTo(MainScreen)
        navigation.navigateTo(SettingsScreen)
        val viewModel = createViewModel(navigation = navigation)

        viewModel.start(systemDarkMode = false, intent = mockk(relaxed = true))
        runBlocking { withTimeout(5_000) { viewModel.appLocked.first { it != null } } }

        // The disclaimer is above the main screen
        navigation.back() shouldBe true
        navigation.currentScreen shouldBe MainScreen
        navigation.back() shouldBe false
    }

    @Test
    fun `the theme is known before the first screen shows`() {
        val settingsDao = mockk<SettingsDao>()
        coEvery { settingsDao.findAll() } coAnswers {
            delay(300)
            emptyList()
        }
        val ivyContext = mockk<IvyWalletCtx>(relaxed = true)
        val viewModel = createViewModel(ivyContext, settingsDao)

        viewModel.start(systemDarkMode = true, intent = mockk(relaxed = true))
        viewModel.appLocked.value shouldBe null

        runBlocking { withTimeout(5_000) { viewModel.appLocked.first { it != null } } }
        verify { ivyContext.switchTheme(Theme.DARK) }
        viewModel.appLocked.value shouldBe false
    }

    @Test
    fun `app locks after a minute away even if nothing ran meanwhile`() {
        viewModel.unlockApp()

        viewModel.startUserInactiveTimeCounter(now = 0)
        viewModel.checkUserInactiveTimeStatus(now = 3_600_000)

        viewModel.isAppLocked() shouldBe true
    }

    @Test
    fun `a short absence keeps the app unlocked`() {
        viewModel.unlockApp()

        viewModel.startUserInactiveTimeCounter(now = 0)
        viewModel.checkUserInactiveTimeStatus(now = 5_000)

        viewModel.isAppLocked() shouldBe false
    }
}
