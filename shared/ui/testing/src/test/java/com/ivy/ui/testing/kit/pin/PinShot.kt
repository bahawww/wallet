package com.ivy.ui.testing.kit.pin

import androidx.compose.runtime.Composable
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.ui.kit.pin.AppLockPage
import com.ivy.ui.kit.pin.AppLockState
import com.ivy.ui.kit.pin.PinMode
import com.ivy.ui.kit.pin.PinPage
import com.ivy.ui.kit.pin.PinPopup
import com.ivy.ui.kit.pin.PinState
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitShot
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(TestParameterInjector::class)
class PinShot : KitShot() {
    private val unlock = PinState(
        mode = PinMode.Unlock,
        filled = 3,
        isWrong = false,
        isMismatch = false,
        waitSeconds = 0,
        hasForgot = false,
        hasFingerprint = true,
        shake = 0,
        popup = PinPopup.None,
    )
    private val empty = unlock.copy(filled = 0)
    private val wrong = empty.copy(isWrong = true, hasForgot = true)
    private val waiting = empty.copy(waitSeconds = 24, hasForgot = true)

    private fun pin(picture: String, frame: KitFrame, state: PinState): Unit =
        shot(picture, frame) { PinPage(state, onEvent = {}) }

    private val lock = AppLockState(
        isOn = true,
        hasSensor = true,
        isFingerprintOn = true,
        hasEnrolled = true,
        afterSeconds = 60,
    )

    private fun applock(picture: String, frame: KitFrame, state: AppLockState, isPicking: Boolean = false): Unit =
        shot(picture, frame) { Page(state, isPicking) }

    @Composable
    private fun Page(state: AppLockState, isPicking: Boolean): Unit =
        AppLockPage(state, onEvent = {}, isPicking = isPicking)

    @Test
    fun kunci(@TestParameter("L", "D", "K") frame: KitFrame): Unit = pin("kunci", frame, unlock)

    @Test
    fun emptyPin(): Unit = pin("kunci-kosong", KitFrame.L, empty)

    @Test
    fun wrongPin(@TestParameter("L", "D") frame: KitFrame): Unit = pin("kunci-salah", frame, wrong)

    @Test
    fun waits(@TestParameter("L", "D") frame: KitFrame): Unit = pin("kunci-tunggu", frame, waiting)

    @Test
    fun forgot(): Unit =
        pin("kunci-lupa", KitFrame.L, empty.copy(hasForgot = true, popup = PinPopup.Forgot))

    @Test
    fun noFingerprint(): Unit =
        pin("kunci-tanpa-fingerprint", KitFrame.L, unlock.copy(filled = 4, hasFingerprint = false))

    @Test
    fun create(): Unit =
        pin("kunci-buat", KitFrame.L, empty.copy(mode = PinMode.Create, filled = 2, hasFingerprint = false))

    @Test
    fun repeat(): Unit =
        pin("kunci-ulangi", KitFrame.L, empty.copy(mode = PinMode.Repeat, hasFingerprint = false))

    @Test
    fun mismatch(): Unit = pin(
        "kunci-beda",
        KitFrame.L,
        empty.copy(mode = PinMode.Create, isMismatch = true, hasFingerprint = false),
    )

    @Test
    fun old(): Unit = pin("kunci-lama", KitFrame.L, empty.copy(mode = PinMode.Old, hasFingerprint = false))

    @Test
    fun upgrade(): Unit = pin("kunci-naik", KitFrame.L, empty.copy(mode = PinMode.Upgrade))

    @Test
    fun applock(@TestParameter("L", "D", "K") frame: KitFrame): Unit = applock("applock", frame, lock)

    @Test
    fun applockOff(): Unit = applock("applock-mati", KitFrame.L, lock.copy(isOn = false))

    @Test
    fun applockAfter(): Unit = applock("applock-lama", KitFrame.L, lock, isPicking = true)
}
