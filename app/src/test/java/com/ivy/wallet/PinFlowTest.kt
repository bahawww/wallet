package com.ivy.wallet

import com.ivy.base.legacy.SharedPrefs
import com.ivy.ui.kit.pin.PinMode
import com.ivy.wallet.ui.applocked.AppLock
import com.ivy.wallet.ui.applocked.LockClock
import com.ivy.wallet.ui.applocked.PinFlow
import com.ivy.wallet.ui.applocked.PinResult
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PinFlowTest {
    private val values = mutableMapOf<String, Any?>()
    private val clock = mockk<LockClock> {
        every { now() } returns 0L
        every { boot() } returns 1
    }
    private val appLock = AppLock(fakePrefs(values), clock)

    private fun TestScope.flow(mode: PinMode) = PinFlow(appLock, this, mode, hasFingerprint = true)

    private fun TestScope.type(flow: PinFlow, pin: String) {
        pin.forEach(flow::digit)
        advanceUntilIdle()
    }

    /** Hashing runs on a real thread. */
    private fun TestScope.await(isDone: () -> Boolean) {
        val end = System.currentTimeMillis() + 5_000
        while (!isDone() && System.currentTimeMillis() < end) {
            Thread.sleep(10)
            advanceUntilIdle()
        }
        isDone() shouldBe true
    }

    @Test
    fun `a new PIN is typed twice, and a different second one starts over`() = runTest {
        val flow = flow(PinMode.Create)

        type(flow, "123456")
        flow.state.mode shouldBe PinMode.Repeat
        type(flow, "654321")
        flow.state.mode shouldBe PinMode.Create
        flow.state.isMismatch shouldBe true
        appLock.hasPin shouldBe false

        type(flow, "123456")
        type(flow, "123456")
        await { flow.result != null }

        flow.result shouldBe PinResult.Saved(isChange = false)
        appLock.isEnabled shouldBe true
    }

    @Test
    fun `a wrong PIN stays locked and offers the way out for a forgotten one`() = runTest {
        appLock.setPin("123456")
        val flow = flow(PinMode.Unlock)

        type(flow, "111111")
        await { flow.state.isWrong }
        flow.result shouldBe null
        flow.state.hasForgot shouldBe true
        flow.state.filled shouldBe 0

        type(flow, "123456")
        await { flow.result != null }
        flow.result shouldBe PinResult.Unlocked
    }

    @Test
    fun `back on the lock never unlocks an app that has a PIN`() = runTest {
        appLock.setPin("123456")
        appLock.enable()
        val flow = flow(PinMode.Unlock)

        flow.back() shouldBe false
        flow.phoneLockPassed()
        flow.state.mode shouldBe PinMode.Create
        flow.back() shouldBe true

        flow.state.mode shouldBe PinMode.Unlock
        flow.result shouldBe null
        appLock.isEnabled shouldBe true
    }

    @Test
    fun `back from the first PIN after 2_0 turns the app lock off`() = runTest {
        values[SharedPrefs.APP_LOCK_ENABLED] = true
        val flow = flow(PinMode.Upgrade)
        flow.phoneLockPassed()

        flow.back() shouldBe true

        flow.result shouldBe PinResult.Unlocked
        appLock.isEnabled shouldBe false
    }

    @Test
    fun `turning off needs the right PIN or finger`() = runTest {
        appLock.setPin("123456")
        appLock.enable()
        val flow = flow(PinMode.TurnOff)

        type(flow, "000000")
        await { flow.state.isWrong }
        appLock.isEnabled shouldBe true

        flow.fingerprintPassed()

        flow.result shouldBe PinResult.TurnedOff
        appLock.isEnabled shouldBe false
    }
}
