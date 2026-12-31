package com.ivy.wallet

import android.content.Intent
import android.os.Trace
import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composition
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshots.Snapshot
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
import com.ivy.wallet.ui.applocked.LockLayerSurface
import com.ivy.wallet.ui.applocked.LockViewModel
import com.ivy.wallet.ui.applocked.PinFlow
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Test

/**
 * Verifies Kotlin 2.4 strong skipping behavior for AppContent -> LockLayer:
 * reading a StateFlow with .value inside a skippable composable misses unlockApp(),
 * whereas passing the collected Boolean updates the lock state immediately.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LockLayerSkippingTest {
    private val values = mutableMapOf<String, Any?>()
    private val prefs = fakePrefs(values)
    private val clock = mockk<LockClock> {
        every { now() } returns 1_000L
        every { boot() } returns 1
    }
    private lateinit var appLock: AppLock
    private lateinit var root: RootViewModel
    private lateinit var lockVm: LockViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        mockkStatic(Trace::class)
        justRun { Trace.beginSection(any()) }
        justRun { Trace.endSection() }
        values.clear()
        values[SharedPrefs.ONBOARDING_COMPLETED] = true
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
    fun tearDown() {
        unmockkStatic(Trace::class)
        Dispatchers.resetMain()
    }

    private fun startLocked() {
        runBlocking {
            appLock.setPin("123456")
            appLock.enable()
        }
        val intent = mockk<Intent> {
            every { getSerializableExtra(any()) } returns null
            every { getStringExtra(any()) } returns null
            every { getBooleanExtra(any(), false) } returns false
        }
        root.start(systemDarkMode = false, intent = intent)
        runBlocking { withTimeout(5_000) { root.appLocked.first { it != null } } }
    }

    private fun TestScope.unlockWithPin() {
        lockVm.begin(root.lockSession, hasFinger = false, hasPhoneLock = true)
        val flow = lockVm.flow!!
        "123456".forEach(flow::digit)
        testScheduler.advanceTimeBy(300L)
        testScheduler.runCurrent()
        val end = System.currentTimeMillis() + 5_000
        while (flow.result == null && System.currentTimeMillis() < end) {
            Thread.sleep(10)
            testScheduler.runCurrent()
        }
        root.lockDone(flow.result!!)
    }

    private fun runComposition(
        content: @Composable () -> Unit,
        afterFirstFrame: TestScope.() -> Unit,
    ) = runTest {
        val frameClock = BroadcastFrameClock()
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher + frameClock)
        val recomposer = Recomposer(scope.coroutineContext)
        val composition = Composition(NoOpApplier, recomposer)
        val job = scope.launch { recomposer.runRecomposeAndApplyChanges() }
        try {
            composition.setContent(content)
            testScheduler.runCurrent()
            frameClock.sendFrame(1_000_000L)
            testScheduler.runCurrent()
            Snapshot.sendApplyNotifications()
            testScheduler.runCurrent()

            afterFirstFrame()
            testScheduler.runCurrent()
            Snapshot.sendApplyNotifications()
            testScheduler.runCurrent()
            frameClock.sendFrame(16_000_000L)
            testScheduler.runCurrent()
            Snapshot.sendApplyNotifications()
            testScheduler.runCurrent()
            frameClock.sendFrame(32_000_000L)
            testScheduler.runCurrent()
        } finally {
            composition.dispose()
            recomposer.cancel()
            job.cancel()
            scope.cancel()
        }
    }

    @Test
    fun `old pattern reading StateFlow value is skipped after correct PIN unlock`() {
        startLocked()
        val observed = mutableListOf<Boolean>()
        var parentRuns = 0
        val leave = { }

        runComposition(
            content = {
                val appLocked by root.appLocked.collectAsState()
                parentRuns++
                if (appLocked != null) {
                    OldStyleLockLayer(root = root, onLeave = leave, onObserve = { observed += it })
                }
            },
            afterFirstFrame = {
                observed.last() shouldBe true
                unlockWithPin()
                root.appLocked.value shouldBe false
            },
        )

        // Parent recomposed with false, yet OldStyleLockLayer was skipped so it never saw false
        (parentRuns >= 2) shouldBe true
        observed.last() shouldBe true
    }

    @Test
    fun `fixed pattern passing collected isLocked recomposes and clears after correct PIN unlock`() {
        startLocked()
        val observed = mutableListOf<Boolean>()
        var parentRuns = 0
        val leave = { }

        runComposition(
            content = {
                val appLocked by root.appLocked.collectAsState()
                parentRuns++
                appLocked?.let { locked ->
                    FixedStyleLockLayer(
                        root = root,
                        isLocked = locked,
                        onLeave = leave,
                        onObserve = { observed += it },
                    )
                }
            },
            afterFirstFrame = {
                observed.last() shouldBe true
                unlockWithPin()
                root.appLocked.value shouldBe false
            },
        )

        // Parent recomposed and fixed LockLayer received false immediately on unlock
        (parentRuns >= 2) shouldBe true
        observed.last() shouldBe false
    }

    private class RealLockHost(
        val scope: TestScope,
        private val frameClock: BroadcastFrameClock,
        private val state: HostState,
    ) {
        var nowNanos = 1_000_000L

        fun pumpFrames(count: Int = 4, stepMs: Long = 16L) {
            repeat(count) {
                scope.testScheduler.runCurrent()
                Snapshot.sendApplyNotifications()
                scope.testScheduler.runCurrent()
                nowNanos += stepMs * 1_000_000L
                frameClock.sendFrame(nowNanos)
                scope.testScheduler.runCurrent()
                Snapshot.sendApplyNotifications()
                scope.testScheduler.runCurrent()
            }
        }

        fun typePin(pin: String) {
            val flow = checkNotNull(state.shownFlow) { "PIN page must be visible to type" }
            pin.forEach(flow::digit)
            scope.testScheduler.advanceTimeBy(300L)
            val end = System.currentTimeMillis() + 5_000
            while (flow.result == null && flow.state.mode != PinMode.Repeat && System.currentTimeMillis() < end) {
                Thread.sleep(10)
                pumpFrames(2)
            }
            // Drive the 160ms unlock fade-out to completion
            pumpFrames(20, stepMs = 16L)
        }

        fun unlockWithFingerprint() {
            val flow = checkNotNull(state.shownFlow) { "PIN page must be visible for fingerprint" }
            flow.fingerprintPassed()
            pumpFrames(20, stepMs = 16L)
        }
    }

    private class HostState {
        var isLockShown = false
        var isAppShown = false
        var shownFlow: PinFlow? = null
        var lastDismiss: (() -> Unit)? = null
        var leaveCalls = 0
    }

    private fun runRealLockLayer(
        hasFinger: Boolean = true,
        hasPhoneLock: Boolean = true,
        block: RealLockHost.(HostState) -> Unit,
    ) = runTest {
        val frameClock = BroadcastFrameClock()
        val dispatcher = StandardTestDispatcher(testScheduler)
        val scope = CoroutineScope(SupervisorJob() + dispatcher + frameClock)
        val recomposer = Recomposer(scope.coroutineContext)
        val composition = Composition(NoOpApplier, recomposer)
        val job = scope.launch { recomposer.runRecomposeAndApplyChanges() }
        val state = HostState()
        try {
            composition.setContent {
                val appLocked by root.appLocked.collectAsState()
                val locked = appLocked ?: return@setContent
                state.isAppShown = !locked || root.wasUnlocked
                LockLayerSurface(
                    root = root,
                    isLocked = locked,
                    onLeave = { state.leaveCalls++ },
                    onReady = {},
                    model = lockVm,
                    hasFinger = { hasFinger },
                    hasPhoneLock = { hasPhoneLock },
                ) { flow, _, onDismiss ->
                    state.shownFlow = flow
                    state.lastDismiss = onDismiss
                    DisposableEffect(Unit) {
                        state.isLockShown = true
                        onDispose {
                            state.isLockShown = false
                            state.shownFlow = null
                        }
                    }
                    LaunchedEffect(flow.result) {
                        flow.result?.takeIf { root.isAppLocked() }?.let(root::lockDone)
                    }
                }
            }
            val host = RealLockHost(this, frameClock, state)
            host.pumpFrames(6)
            host.block(state)
        } finally {
            composition.dispose()
            recomposer.cancel()
            job.cancel()
            scope.cancel()
        }
    }

    @Test
    fun `real LockLayer dismisses PIN page across cold start, warm return, lock now, cancelled prompt, and twice`() {
        startLocked()
        appLock.afterSeconds = 60

        runRealLockLayer { host ->
            // Cold start: locked, app not composed yet
            host.isLockShown shouldBe true
            host.isAppShown shouldBe false

            // 1. Correct PIN on cold start removes PIN page and reveals app
            typePin("123456")
            root.appLocked.value shouldBe false
            host.isLockShown shouldBe false
            host.isAppShown shouldBe true

            // 2. Warm return before time limit stays open
            root.paused(isRecreating = false, now = 10_000)
            root.resumed(now = 50_000)
            pumpFrames(4)
            host.isLockShown shouldBe false
            host.isAppShown shouldBe true

            // 3. Warm return after time limit re-locks; cancelled biometric prompt then fingerprint unlocks
            root.paused(isRecreating = false, now = 60_000)
            root.resumed(now = 120_000)
            pumpFrames(6)
            host.isLockShown shouldBe true

            // Cancelled biometric prompt (paused activity with afterSeconds = 0)
            appLock.afterSeconds = 0
            root.leaveByWallet()
            root.paused(isRecreating = false, now = 121_000)
            root.cameBack()
            root.resumed(now = 122_000)
            pumpFrames(6)
            host.isLockShown shouldBe true

            // Fingerprint unlocks and dismisses LockLayer
            root.leaveByWallet()
            root.paused(isRecreating = false, now = 123_000)
            unlockWithFingerprint()
            root.cameBack()
            root.resumed(now = 123_500)
            pumpFrames(6)
            root.appLocked.value shouldBe false
            host.isLockShown shouldBe false
            host.isAppShown shouldBe true

            // 4. "Lock now" -> PIN unlock -> "Lock now" -> fingerprint unlock (twice in a row)
            appLock.lockNow()
            pumpFrames(6)
            host.isLockShown shouldBe true
            typePin("123456")
            root.appLocked.value shouldBe false
            host.isLockShown shouldBe false

            appLock.lockNow()
            pumpFrames(6)
            host.isLockShown shouldBe true
            unlockWithFingerprint()
            root.appLocked.value shouldBe false
            host.isLockShown shouldBe false
            host.isAppShown shouldBe true
        }
    }

    @Test
    fun `real LockLayer upgrades 2_0 lock setting in place and ignores back during fade out`() {
        values[SharedPrefs.APP_LOCK_ENABLED] = true
        val intent = mockk<Intent> {
            every { getSerializableExtra(any()) } returns null
            every { getStringExtra(any()) } returns null
            every { getBooleanExtra(any(), false) } returns false
        }
        root.start(systemDarkMode = false, intent = intent)
        runBlocking { withTimeout(5_000) { root.appLocked.first { it != null } } }

        runRealLockLayer(hasFinger = false, hasPhoneLock = true) { host ->
            host.isLockShown shouldBe true
            host.isAppShown shouldBe false
            host.shownFlow!!.state.mode shouldBe PinMode.Upgrade

            host.shownFlow!!.phoneLockPassed()
            pumpFrames(4)
            host.shownFlow!!.state.mode shouldBe PinMode.Create

            // Create and repeat new PIN
            "654321".forEach(host.shownFlow!!::digit)
            scope.testScheduler.advanceTimeBy(300L)
            pumpFrames(4)
            host.shownFlow!!.state.mode shouldBe PinMode.Repeat

            "654321".forEach(host.shownFlow!!::digit)
            scope.testScheduler.advanceTimeBy(300L)
            val end = System.currentTimeMillis() + 5_000
            while (host.shownFlow?.result == null && System.currentTimeMillis() < end) {
                Thread.sleep(10)
                pumpFrames(1)
            }
            // During fade-out (before animation finishes), back dismiss must not background the app
            pumpFrames(2, stepMs = 16L)
            host.lastDismiss?.invoke()
            host.leaveCalls shouldBe 0

            pumpFrames(20, stepMs = 16L)
            root.appLocked.value shouldBe false
            host.isLockShown shouldBe false
            host.isAppShown shouldBe true
            runBlocking { appLock.check("654321") } shouldBe true
        }
    }
}

@Suppress("UnusedParameter")
@Composable
private fun OldStyleLockLayer(
    root: RootViewModel,
    onLeave: () -> Unit,
    onObserve: (Boolean) -> Unit,
) {
    val isLocked = root.appLocked.value == true
    val unusedSession = root.lockSession
    onObserve(isLocked || unusedSession < 0)
}

@Suppress("UnusedParameter")
@Composable
private fun FixedStyleLockLayer(
    root: RootViewModel,
    isLocked: Boolean,
    onLeave: () -> Unit,
    onObserve: (Boolean) -> Unit,
) {
    val unusedSession = root.lockSession
    onObserve(isLocked || unusedSession < 0)
}

private object NoOpApplier : AbstractApplier<Unit>(Unit) {
    override fun insertTopDown(index: Int, instance: Unit): Unit = Unit
    override fun insertBottomUp(index: Int, instance: Unit): Unit = Unit
    override fun remove(index: Int, count: Int): Unit = Unit
    override fun move(from: Int, to: Int, count: Int): Unit = Unit
    override fun onClear(): Unit = Unit
}
