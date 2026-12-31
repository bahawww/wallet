package com.ivy.wallet.ui.applocked

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ivy.ui.kit.pin.PinLength
import com.ivy.ui.kit.pin.PinMode
import com.ivy.ui.kit.pin.PinPopup
import com.ivy.ui.kit.pin.PinState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How a PIN page ended. [Saved.isChange]: a PIN there was before is replaced. */
sealed interface PinResult {
    data object Unlocked : PinResult
    data object TurnedOff : PinResult
    data class Saved(val isChange: Boolean) : PinResult
}

/** The full dots are seen this long before the PIN is checked. */
private const val SecondMillis = 1_000L
private const val SeenMillis = 260L

/**
 * One PIN page, from [start] to its [result]. The digits stay in the memory of this object: the state has only
 * their number.
 */
@Suppress("TooManyFunctions")
class PinFlow(
    private val appLock: AppLock,
    private val scope: CoroutineScope,
    private val start: PinMode,
    hasFingerprint: Boolean,
) {
    var state by mutableStateOf(initial(start, hasFingerprint))
        private set

    var result: PinResult? by mutableStateOf(null)
        private set

    private var digits = ""
    private var first = ""
    private var isChange = start == PinMode.Old
    private var isChecking = false
    private var countdown: Job? = null
    private var fingerprint = hasFingerprint

    init {
        if (checksPin(start)) startCountdown()
    }

    private fun checksPin(mode: PinMode): Boolean =
        mode == PinMode.Unlock || mode == PinMode.TurnOff || mode == PinMode.Old

    private fun initial(mode: PinMode, hasFingerprint: Boolean): PinState = PinState(
        mode = mode,
        filled = 0,
        isWrong = false,
        isMismatch = false,
        waitSeconds = if (checksPin(mode)) appLock.waitSeconds() else 0,
        hasForgot = checksPin(mode) && appLock.wrongCount > 0,
        hasFingerprint = hasFingerprint && (mode == PinMode.Unlock || mode == PinMode.TurnOff),
        shake = 0,
        popup = PinPopup.None,
    )

    private val isTyping: Boolean
        get() = !isChecking && result == null && state.waitSeconds == 0 && state.mode != PinMode.Upgrade

    fun digit(digit: Char) {
        if (!isTyping || digits.length == PinLength) return
        digits += digit
        state = state.copy(filled = digits.length, isWrong = false, isMismatch = false)
        if (digits.length == PinLength) {
            isChecking = true
            scope.launch {
                try {
                    delay(SeenMillis)
                    submit()
                } finally {
                    isChecking = false
                }
            }
        }
    }

    fun erase() {
        if (!isTyping || digits.isEmpty()) return
        digits = digits.dropLast(1)
        state = state.copy(filled = digits.length)
    }

    private suspend fun submit() {
        val pin = digits
        when (state.mode) {
            PinMode.Unlock, PinMode.TurnOff, PinMode.Old -> verify(pin)
            PinMode.Create -> {
                first = pin
                move(PinMode.Repeat)
            }

            PinMode.Repeat -> repeated(pin)
            PinMode.Upgrade -> Unit
        }
    }

    private suspend fun verify(pin: String) {
        if (appLock.check(pin)) {
            pass()
        } else {
            digits = ""
            state = state.copy(filled = 0, isWrong = true, hasForgot = true, shake = state.shake + 1)
            startCountdown()
        }
    }

    /** The right PIN or the right finger. */
    private fun pass() {
        when (state.mode) {
            PinMode.Unlock -> result = PinResult.Unlocked
            PinMode.TurnOff -> {
                appLock.disable()
                result = PinResult.TurnedOff
            }

            PinMode.Old -> move(PinMode.Create)
            else -> Unit
        }
    }

    private suspend fun repeated(pin: String) {
        if (pin == first) {
            appLock.setPin(pin)
            appLock.enable()
            result = PinResult.Saved(isChange)
        } else {
            move(PinMode.Create)
            state = state.copy(isMismatch = true, shake = state.shake + 1)
        }
    }

    private fun move(mode: PinMode) {
        digits = ""
        countdown?.cancel()
        state = initial(mode, fingerprint).copy(shake = state.shake)
        if (checksPin(mode)) startCountdown()
    }

    private fun startCountdown() {
        countdown?.cancel()
        countdown = scope.launch {
            var left = appLock.waitSeconds()
            while (left > 0) {
                state = state.copy(filled = 0, waitSeconds = left, hasForgot = true)
                delay(SecondMillis)
                left = appLock.waitSeconds()
            }
            state = state.copy(waitSeconds = 0)
        }
    }

    fun setFingerprint(isReady: Boolean) {
        fingerprint = isReady
        val canUse = state.mode == PinMode.Unlock || state.mode == PinMode.TurnOff
        state = state.copy(hasFingerprint = isReady && canUse)
    }

    fun fingerprintPassed() {
        if (result != null || !state.hasFingerprint) return
        appLock.clearWrong()
        pass()
    }

    fun forgot(hasPhoneLock: Boolean) {
        state = state.copy(popup = if (hasPhoneLock) PinPopup.Forgot else PinPopup.NoPhoneLock)
    }

    fun dismissPopup() {
        state = state.copy(popup = PinPopup.None)
    }

    /** The phone lock was right: a new PIN. The old one stays until the new one is saved. */
    fun phoneLockPassed() {
        if (result != null) return
        isChange = start != PinMode.Upgrade
        move(PinMode.Create)
    }

    /**
     * Back on the lock: from the new PIN to the PIN page again. Without any PIN (from 2.0) it turns the app
     * lock off. False = there is nothing to step back to.
     */
    fun back(): Boolean {
        val isNewPin = state.mode == PinMode.Create || state.mode == PinMode.Repeat
        if (!isNewPin || (start != PinMode.Unlock && start != PinMode.Upgrade)) return false
        if (appLock.hasPin) {
            isChange = false
            move(PinMode.Unlock)
        } else {
            appLock.disable()
            result = PinResult.Unlocked
        }
        return true
    }
}
