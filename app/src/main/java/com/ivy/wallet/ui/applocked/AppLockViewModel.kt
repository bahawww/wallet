package com.ivy.wallet.ui.applocked

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ivy.navigation.AppLockStep
import com.ivy.ui.kit.pin.AppLockState
import com.ivy.ui.kit.pin.PinMode
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** The page "App lock" and the PIN pages that are opened from it. */
@HiltViewModel
class AppLockViewModel @Inject constructor(
    private val appLock: AppLock,
) : ViewModel() {
    var state: AppLockState by mutableStateOf(read(Finger.None))
        private set

    private var pin: PinFlow? = null

    fun refresh(finger: Finger) {
        state = read(finger)
    }

    private fun read(finger: Finger): AppLockState = AppLockState(
        isOn = appLock.isEnabled,
        hasSensor = finger != Finger.None,
        isFingerprintOn = appLock.usesFingerprint,
        hasEnrolled = finger == Finger.Ready,
        afterSeconds = appLock.afterSeconds,
    )

    fun setFingerprint(isOn: Boolean) {
        appLock.usesFingerprint = isOn
        state = state.copy(isFingerprintOn = isOn)
    }

    fun setAfter(seconds: Int) {
        appLock.afterSeconds = seconds
        state = state.copy(afterSeconds = seconds)
    }

    fun lockNow() {
        appLock.lockNow()
    }

    fun flow(step: AppLockStep, hasFinger: Boolean): PinFlow = pin ?: PinFlow(
        appLock = appLock,
        scope = viewModelScope,
        start = when (step) {
            AppLockStep.TurnOff -> PinMode.TurnOff
            AppLockStep.OldPin -> PinMode.Old
            else -> PinMode.Create
        },
        hasFingerprint = hasFinger && appLock.usesFingerprint,
    ).also { pin = it }
}
