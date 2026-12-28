package com.ivy.wallet

import com.ivy.base.legacy.SharedPrefs
import com.ivy.wallet.ui.applocked.AppLock
import com.ivy.wallet.ui.applocked.LockClock
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.Test

class AppLockTest {
    private val values = mutableMapOf<String, Any?>()
    private val prefs = fakePrefs(values)
    private var now = 1_000L
    private var boot = 1
    private val clock = mockk<LockClock> {
        every { this@mockk.now() } answers { this@AppLockTest.now }
        every { this@mockk.boot() } answers { this@AppLockTest.boot }
    }
    private val appLock = AppLock(prefs, clock)

    private fun wrongTries(times: Int) = runBlocking { repeat(times) { appLock.check("000000") } }

    @Test
    fun `the PIN is stored as a salted hash only`(): Unit = runBlocking {
        appLock.setPin("123456")
        val first = values.getValue(SharedPrefs.APP_LOCK_PIN) as String
        appLock.setPin("123456")

        first shouldNotContain "123456"
        (values.getValue(SharedPrefs.APP_LOCK_PIN) == first) shouldBe false
        appLock.check("123456") shouldBe true
        appLock.check("123457") shouldBe false
    }

    @Test
    fun `every fifth wrong try waits twice as long, at most 480 seconds`(): Unit = runBlocking {
        appLock.setPin("123456")

        listOf(30, 60, 120, 240, 480, 480).forEach { wait ->
            wrongTries(4)
            appLock.waitSeconds() shouldBe 0
            wrongTries(1)
            appLock.waitSeconds() shouldBe wait
            appLock.check("123456") shouldBe false
            now += wait * 1000L
        }

        appLock.check("123456") shouldBe true
        appLock.wrongCount shouldBe 0
    }

    @Test
    fun `the wait goes on after the app is closed and starts over after a restart of the phone`(): Unit =
        runBlocking {
            appLock.setPin("123456")
            wrongTries(5)
            now += 10_000

            AppLock(prefs, clock).waitSeconds() shouldBe 20

            boot = 2
            now = 500
            AppLock(prefs, clock).waitSeconds() shouldBe 30
        }

    @Test
    fun `turning the lock off removes the PIN`(): Unit = runBlocking {
        appLock.setPin("123456")
        appLock.enable()

        appLock.disable()

        appLock.isEnabled shouldBe false
        appLock.hasPin shouldBe false
    }
}

internal fun fakePrefs(values: MutableMap<String, Any?>): SharedPrefs = mockk {
    every { getBoolean(any(), any()) } answers { values[firstArg()] as Boolean? ?: secondArg() }
    every { getInt(any(), any()) } answers { values[firstArg()] as Int? ?: secondArg() }
    every { getLong(any(), any()) } answers { values[firstArg()] as Long? ?: secondArg() }
    every { getString(any<String>(), any()) } answers { values[firstArg()] as String? ?: secondArg() }
    every { putBoolean(any(), any()) } answers { values[firstArg()] = secondArg<Boolean>() }
    every { putInt(any(), any()) } answers { values[firstArg()] = secondArg<Int>() }
    every { putLong(any(), any()) } answers { values[firstArg()] = secondArg<Long>() }
    every { putString(any(), any()) } answers { values[firstArg()] = secondArg<String?>() }
    every { remove(any()) } answers { values.remove(firstArg<String>()).let {} }
}
