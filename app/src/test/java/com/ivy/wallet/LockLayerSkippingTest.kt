package com.ivy.wallet

import android.content.Intent
import android.os.Trace
import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composition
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
import com.ivy.wallet.domain.deprecated.logic.notification.TransactionReminderLogic
import com.ivy.wallet.ui.applocked.AppLock
import com.ivy.wallet.ui.applocked.LockClock
import com.ivy.wallet.ui.applocked.LockViewModel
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
