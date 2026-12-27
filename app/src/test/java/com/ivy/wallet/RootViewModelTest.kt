package com.ivy.wallet

import android.content.Intent
import arrow.core.left
import arrow.core.right
import com.ivy.base.legacy.SharedPrefs
import com.ivy.base.legacy.Theme
import com.ivy.base.legacy.appContext
import com.ivy.base.model.TransactionType
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.dao.write.WriteSettingsDao
import com.ivy.data.db.entity.SettingsEntity
import com.ivy.data.model.Expense
import com.ivy.data.model.TransactionId
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.repository.TransactionRepository
import com.ivy.domain.usecase.exchange.SyncExchangeRatesUseCase
import com.ivy.domain.usecase.upgrade.UpgradeToWallet3
import com.ivy.legacy.IvyWalletCtx
import com.ivy.navigation.BudgetScreen
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.MainScreen
import com.ivy.navigation.Navigation
import com.ivy.navigation.SettingsScreen
import com.ivy.wallet.domain.deprecated.logic.notification.TransactionReminderLogic
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.mockk
import io.mockk.spyk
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
import java.util.UUID

class RootViewModelTest {
    private val navigation = mockk<Navigation>(relaxed = true)
    private val sharedPrefs = mockk<SharedPrefs>(relaxed = true)
    private val syncExchangeRates = mockk<SyncExchangeRatesUseCase>()
    private val transactionRepository = mockk<TransactionRepository>()
    private val settingsWriter = mockk<WriteSettingsDao>(relaxed = true)
    private val transactionReminderLogic = mockk<TransactionReminderLogic>(relaxed = true)
    private val upgradeToWallet3 = mockk<UpgradeToWallet3>(relaxed = true)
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
        settingsWriter = settingsWriter,
        sharedPrefs = sharedPrefs,
        transactionReminderLogic = transactionReminderLogic,
        legalRepo = mockk(relaxed = true),
        currencyRepository = mockk { coEvery { getBaseCurrency() } returns AssetCode.unsafe("IDR") },
        syncExchangeRatesUseCase = syncExchangeRates,
        transactionRepository = transactionRepository,
        upgradeToWallet3 = upgradeToWallet3,
    )

    private fun notificationIntent(
        transactionId: String? = null,
        openBudgets: Boolean = false,
    ) = mockk<Intent> {
        every { getSerializableExtra(any()) } returns null
        every { getStringExtra(RootViewModel.EXTRA_ADD_TRANSACTION_TYPE) } returns null
        every { getStringExtra(RootViewModel.EXTRA_TRANSACTION_ID) } returns transactionId
        every { getBooleanExtra(RootViewModel.EXTRA_OPEN_BUDGETS, false) } returns openBudgets
    }

    /** Starts the app and closes the disclaimer, which is above everything. */
    private fun startWith(intent: Intent): Navigation {
        val navigation = Navigation()
        val viewModel = createViewModel(navigation = navigation)
        viewModel.start(systemDarkMode = false, intent = intent)
        runBlocking { withTimeout(5_000) { viewModel.appLocked.first { it != null } } }
        navigation.back() shouldBe true
        return navigation
    }

    @Test
    fun `the settings of 2_0 are upgraded before the first screen`() {
        val navigation = spyk(Navigation())
        val viewModel = createViewModel(navigation = navigation)

        viewModel.start(systemDarkMode = false, intent = notificationIntent())
        runBlocking { withTimeout(5_000) { viewModel.appLocked.first { it != null } } }

        coVerifyOrder {
            upgradeToWallet3.invoke()
            navigation.navigateTo(MainScreen)
        }
    }

    @Test
    fun `a bill notification opens its transaction above the main screen`() {
        val id = UUID.randomUUID()
        coEvery { transactionRepository.findById(TransactionId(id)) } returns mockk<Expense>()

        val navigation = startWith(notificationIntent(transactionId = id.toString()))

        navigation.currentScreen shouldBe EditTransactionScreen(id, TransactionType.EXPENSE)
        navigation.back() shouldBe true
        navigation.currentScreen shouldBe MainScreen
        navigation.back() shouldBe false
    }

    @Test
    fun `a bill that no longer exists opens the main screen`() {
        val id = UUID.randomUUID()
        coEvery { transactionRepository.findById(TransactionId(id)) } returns null

        val navigation = startWith(notificationIntent(transactionId = id.toString()))

        navigation.currentScreen shouldBe MainScreen
        navigation.back() shouldBe false
    }

    @Test
    fun `a budget notification opens the budgets above the main screen`() {
        val navigation = startWith(notificationIntent(openBudgets = true))

        navigation.currentScreen shouldBe BudgetScreen
        navigation.back() shouldBe true
        navigation.currentScreen shouldBe MainScreen
    }

    @Test
    fun `an extra that cannot be read opens the main screen`() {
        val broken = notificationIntent(transactionId = "not-a-uuid")
        every { broken.getSerializableExtra(any()) } throws RuntimeException("cannot unparcel")

        val navigation = startWith(broken)

        navigation.currentScreen shouldBe MainScreen
        navigation.back() shouldBe false
    }

    @Test
    fun `a start from the widget also schedules the bill reminder`() {
        val widget = notificationIntent()
        every { widget.getSerializableExtra(any()) } returns TransactionType.EXPENSE

        startWith(widget)

        verify { transactionReminderLogic.scheduleReminder() }
    }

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

    /** Starts the app with the stored theme and waits for the first frame. */
    private fun startWithTheme(stored: Theme): IvyWalletCtx {
        appContext = mockk(relaxed = true)
        val ivyContext = IvyWalletCtx()
        val settings = SettingsEntity(stored, "IDR", 0.0, "me")
        val settingsDao = mockk<SettingsDao> { coEvery { findAll() } returns listOf(settings) }
        val viewModel = createViewModel(ivyContext, settingsDao)

        viewModel.start(systemDarkMode = false, intent = mockk(relaxed = true))
        runBlocking { withTimeout(5_000) { viewModel.appLocked.first { it != null } } }
        return ivyContext
    }

    @Test
    fun `the old AMOLED theme becomes dark with the switch on, before the first frame`() {
        var stored = false
        every { sharedPrefs.putBoolean(SharedPrefs.AMOLED_DARK_MODE, true) } answers { stored = true }
        every { sharedPrefs.getBoolean(SharedPrefs.AMOLED_DARK_MODE, false) } answers { stored }

        val ivyContext = startWithTheme(Theme.AMOLED_DARK)

        ivyContext.theme shouldBe Theme.DARK
        ivyContext.amoledDark shouldBe true
        coVerify(exactly = 1) { settingsWriter.save(match { it.theme == Theme.DARK }) }
        verify { sharedPrefs.putBoolean(SharedPrefs.AMOLED_DARK_MODE, true) }
    }

    @Test
    fun `other themes are loaded as they are, with the switch`() {
        every { sharedPrefs.getBoolean(SharedPrefs.AMOLED_DARK_MODE, false) } returns true

        val ivyContext = startWithTheme(Theme.AUTO)

        ivyContext.theme shouldBe Theme.AUTO
        ivyContext.amoledDark shouldBe true
        coVerify(exactly = 0) { settingsWriter.save(any()) }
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

    @Test
    fun `an app that stays open syncs the rates again after an hour, and retries a failure`() {
        val hour = 3_600_000L
        coEvery { syncExchangeRates.sync(any()) } returns "offline".left()

        viewModel.syncExchangeRatesOnResume(now = 0)
        viewModel.syncExchangeRatesOnResume(now = hour - 1)
        coVerify(exactly = 0) { syncExchangeRates.sync(any()) }

        viewModel.syncExchangeRatesOnResume(now = hour)
        coVerify(timeout = 5_000, exactly = 1) { syncExchangeRates.sync(any()) }

        coEvery { syncExchangeRates.sync(any()) } returns Unit.right()
        viewModel.syncExchangeRatesOnResume(now = hour + 1)
        coVerify(timeout = 5_000, exactly = 2) { syncExchangeRates.sync(any()) }

        Thread.sleep(500)
        viewModel.syncExchangeRatesOnResume(now = hour + 2)
        Thread.sleep(500)
        coVerify(exactly = 2) { syncExchangeRates.sync(any()) }
    }
}
