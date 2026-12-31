package com.ivy.wallet

import android.content.Intent
import com.ivy.base.legacy.SharedPrefs
import com.ivy.data.db.dao.read.PlannedPaymentRuleDao
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.db.dao.write.WriteSettingsDao
import com.ivy.data.model.primitive.AssetCode
import com.ivy.data.repository.TransactionRepository
import com.ivy.domain.usecase.exchange.SyncExchangeRatesUseCase
import com.ivy.domain.usecase.upgrade.UpgradeToWallet3
import com.ivy.navigation.Navigation
import com.ivy.ui.kit.pin.PinMode
import com.ivy.wallet.domain.deprecated.logic.notification.TransactionReminderLogic
import com.ivy.wallet.ui.applocked.AppLock
import com.ivy.wallet.ui.applocked.LockClock
import com.ivy.wallet.ui.applocked.LockViewModel
import com.ivy.wallet.ui.applocked.PinFlow
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppLockFlowTest {
    private val values = mutableMapOf<String, Any?>()
    private val prefs = fakePrefs(values)
    private var now = 1_000L
    private var virtualNow: () -> Long = { 0L }
    private var boot = 1
    private val clock = mockk<LockClock> {
        every { this@mockk.now() } answers { this@AppLockFlowTest.now + this@AppLockFlowTest.virtualNow() }
        every { this@mockk.boot() } answers { this@AppLockFlowTest.boot }
    }
    private lateinit var appLock: AppLock
    private lateinit var root: RootViewModel
    private lateinit var lockVm: LockViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        values.clear()
        values[SharedPrefs.ONBOARDING_COMPLETED] = true
        now = 1_000L
        virtualNow = { 0L }
        boot = 1
        appLock = AppLock(prefs, clock)
        root = RootViewModel(
            ivyContext = mockk(relaxed = true),
            nav = Navigation(),
            settingsDao = mockk<SettingsDao> { coEvery { findAll() } returns emptyList() },
            settingsWriter = mockk<WriteSettingsDao>(relaxed = true),
            sharedPrefs = prefs,
            transactionReminderLogic = mockk<TransactionReminderLogic>(relaxed = true),
            legalRepo = mockk(relaxed = true),
            currencyRepository = mockk { coEvery { getBaseCurrency() } returns AssetCode.unsafe("IDR") },
            syncExchangeRatesUseCase = mockk<SyncExchangeRatesUseCase>(relaxed = true),
            transactionRepository = mockk<TransactionRepository>(relaxed = true),
            upgradeToWallet3 = mockk<UpgradeToWallet3>(relaxed = true),
            appLock = appLock,
            plannedRules = mockk<PlannedPaymentRuleDao>(relaxed = true),
        )
        lockVm = LockViewModel(appLock)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun startApp() {
        val intent = mockk<Intent> {
            every { getSerializableExtra(any()) } returns null
            every { getStringExtra(any()) } returns null
            every { getBooleanExtra(any(), false) } returns false
        }
        root.start(systemDarkMode = false, intent = intent)
        runBlocking { withTimeout(5_000) { root.appLocked.first { it != null } } }
    }

    private fun TestScope.type(flow: PinFlow, pin: String) {
        pin.forEach(flow::digit)
        testScheduler.advanceTimeBy(300L)
        testScheduler.runCurrent()
    }

    private fun TestScope.await(isDone: () -> Boolean) {
        val end = System.currentTimeMillis() + 5_000
        while (!isDone() && System.currentTimeMillis() < end) {
            Thread.sleep(10)
            testScheduler.runCurrent()
        }
        isDone() shouldBe true
    }

    private fun TestScope.unlockWithDigits(pin: String, hasFinger: Boolean = true, hasPhoneLock: Boolean = true) {
        lockVm.begin(root.lockSession, hasFinger = hasFinger, hasPhoneLock = hasPhoneLock)
        val flow = lockVm.flow!!
        type(flow, pin)
        await { flow.result != null }
        root.lockDone(flow.result!!)
    }

    @Test
    fun `cold start with stored PIN unlocks end to end`() = runTest {
        appLock.setPin("123456")
        appLock.enable()

        startApp()
        root.appLocked.value shouldBe true

        unlockWithDigits("123456")
        root.appLocked.value shouldBe false
        root.wasUnlocked shouldBe true
    }

    @Test
    fun `warm start after inactivity limit locks and unlocks again`() = runTest {
        appLock.setPin("123456")
        appLock.enable()
        appLock.afterSeconds = 60

        startApp()
        unlockWithDigits("123456")
        root.appLocked.value shouldBe false

        // Short pause: stays open
        root.paused(isRecreating = false, now = 10_000)
        root.resumed(now = 69_999)
        root.appLocked.value shouldBe false

        // At limit: locks with a new session, then unlocks again
        val prevSession = root.lockSession
        root.paused(isRecreating = false, now = 70_000)
        root.resumed(now = 130_000)
        root.appLocked.value shouldBe true
        root.lockSession shouldBe prevSession + 1

        unlockWithDigits("123456")
        root.appLocked.value shouldBe false
    }

    @Test
    fun `lock now starts a new lock session and unlocks with correct PIN`() = runTest {
        appLock.setPin("123456")
        appLock.enable()

        startApp()
        unlockWithDigits("123456")
        root.appLocked.value shouldBe false
        val prevSession = root.lockSession

        appLock.lockNow()
        root.appLocked.value shouldBe true
        root.lockSession shouldBe prevSession + 1

        unlockWithDigits("123456")
        root.appLocked.value shouldBe false
    }

    @Test
    fun `returning from fingerprint prompt that paused activity with afterSeconds zero stays unlocked`() = runTest {
        appLock.setPin("123456")
        appLock.enable()
        appLock.afterSeconds = 0

        startApp()
        lockVm.begin(root.lockSession, hasFinger = true, hasPhoneLock = true)
        val flow = lockVm.flow!!

        // Prompt opens -> activity pauses -> auth succeeds & cameBack runs -> activity resumes
        root.leaveByWallet()
        root.paused(isRecreating = false, now = 2_000)
        flow.fingerprintPassed()
        root.lockDone(flow.result!!)
        root.cameBack()
        root.resumed(now = 2_500)

        root.appLocked.value shouldBe false
    }

    @Test
    fun `returning from phone lock prompt that paused activity keeps Create mode with afterSeconds zero`() = runTest {
        appLock.setPin("123456")
        appLock.enable()
        appLock.afterSeconds = 0

        startApp()
        lockVm.begin(root.lockSession, hasFinger = true, hasPhoneLock = true)
        val flow = lockVm.flow!!
        val session = root.lockSession

        // User tapped Forgot PIN -> Continue -> confirmCredential pauses activity -> result arrives before onResume
        root.leaveByWallet()
        root.paused(isRecreating = false, now = 2_000)
        flow.phoneLockPassed()
        root.cameBack()
        root.resumed(now = 3_000)

        flow.state.mode shouldBe PinMode.Create
        root.lockSession shouldBe session
        root.appLocked.value shouldBe true
    }

    @Test
    fun `five wrong tries start wait immediately and correct PIN works after wait expires`() = runTest {
        virtualNow = { testScheduler.currentTime }
        appLock.setPin("123456")
        appLock.enable()

        startApp()
        lockVm.begin(root.lockSession, hasFinger = true, hasPhoneLock = true)
        val flow = lockVm.flow!!

        repeat(5) {
            type(flow, "000000")
            await { flow.state.filled == 0 && flow.state.isWrong }
        }
        appLock.waitSeconds() shouldBe 30

        // A fresh flow created while waiting exposes the countdown right away
        val waitingFlow = PinFlow(appLock, this, PinMode.Unlock, hasFingerprint = true)
        waitingFlow.state.waitSeconds shouldBe 30

        // Typing during wait is ignored
        type(waitingFlow, "123456")
        waitingFlow.result shouldBe null
        root.appLocked.value shouldBe true

        // After 30s wait expires, correct PIN unlocks
        testScheduler.advanceTimeBy(30_000L)
        testScheduler.runCurrent()
        await { waitingFlow.state.waitSeconds == 0 }
        type(waitingFlow, "123456")
        await { waitingFlow.result != null }
        root.lockDone(waitingFlow.result!!)
        root.appLocked.value shouldBe false
        appLock.wrongCount shouldBe 0
    }

    @Test
    fun `malformed stored PIN fails closed without hanging keypad`() = runTest {
        values[SharedPrefs.APP_LOCK_PIN] = "corrupted-no-colon"
        appLock.enable()

        startApp()
        lockVm.begin(root.lockSession, hasFinger = false, hasPhoneLock = true)
        val flow = lockVm.flow!!

        type(flow, "123456")
        await { flow.state.isWrong && flow.state.filled == 0 }
        flow.result shouldBe null
        root.appLocked.value shouldBe true

        // Keypad must still respond (isChecking was reset)
        flow.digit('9')
        flow.state.filled shouldBe 1

        // Recovery via phone lock still works and replaces the corrupted PIN
        flow.forgot(hasPhoneLock = true)
        flow.dismissPopup()
        flow.phoneLockPassed()
        flow.state.mode shouldBe PinMode.Create
        type(flow, "654321")
        type(flow, "654321")
        await { flow.result != null }
        root.lockDone(flow.result!!)
        root.appLocked.value shouldBe false
        appLock.check("654321") shouldBe true
    }

    @Test
    fun `unlock finishing after leaving the app does not clear inactivity timer`() = runTest {
        appLock.setPin("123456")
        appLock.enable()
        appLock.afterSeconds = 60

        startApp()
        lockVm.begin(root.lockSession, hasFinger = false, hasPhoneLock = true)
        val flow = lockVm.flow!!

        // User leaves the app (openedByWallet is false) right before unlock finishes
        root.paused(isRecreating = false, now = 5_000)
        type(flow, "123456")
        await { flow.result != null }
        root.lockDone(flow.result!!)

        // Returning hours later must still lock the app
        root.resumed(now = 3_605_000)
        root.appLocked.value shouldBe true
    }

    @Test
    fun `unlock from 2_0 with no stored PIN upgrades and opens app`() = runTest {
        values[SharedPrefs.APP_LOCK_ENABLED] = true

        startApp()
        lockVm.begin(root.lockSession, hasFinger = false, hasPhoneLock = true)
        val flow = lockVm.flow!!
        flow.state.mode shouldBe PinMode.Upgrade

        flow.phoneLockPassed()
        flow.state.mode shouldBe PinMode.Create
        type(flow, "654321")
        type(flow, "654321")
        await { flow.result != null }
        root.lockDone(flow.result!!)

        root.appLocked.value shouldBe false
        appLock.isEnabled shouldBe true
        appLock.hasPin shouldBe true
        appLock.check("654321") shouldBe true
    }

    @Test
    fun `rotation keeps the same PinFlow and isOffered flag for the same session`() = runTest {
        appLock.setPin("123456")
        appLock.enable()

        startApp()
        lockVm.begin(root.lockSession, hasFinger = true, hasPhoneLock = true)
        val firstFlow = lockVm.flow!!
        lockVm.isOffered = true
        firstFlow.digit('1')

        // Activity rotates -> LockLayer calls begin with the same session
        lockVm.begin(root.lockSession, hasFinger = true, hasPhoneLock = true)
        lockVm.flow shouldBe firstFlow
        lockVm.isOffered shouldBe true
        lockVm.flow!!.state.filled shouldBe 1
    }
}
