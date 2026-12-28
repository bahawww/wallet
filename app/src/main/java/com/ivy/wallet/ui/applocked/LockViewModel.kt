package com.ivy.wallet.ui.applocked

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ivy.ui.kit.pin.PinMode
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** The PIN page of the lock. Each lock starts its own. */
@HiltViewModel
class LockViewModel @Inject constructor(
    private val appLock: AppLock,
) : ViewModel() {
    var flow: PinFlow? by mutableStateOf(null)
        private set

    /** The finger or the phone lock is asked for by itself only once per lock. */
    var isOffered = false

    private var session: Int? = null

    fun begin(session: Int, hasFinger: Boolean, hasPhoneLock: Boolean) {
        if (session == this.session) return
        this.session = session
        isOffered = false
        val hasPin = appLock.hasPin
        val mode = if (hasPin) PinMode.Unlock else PinMode.Upgrade
        val created = PinFlow(appLock, viewModelScope, mode, hasFinger && appLock.usesFingerprint)
        // An app lock of 2.0 on a phone without any lock: straight to the new PIN
        if (!hasPin && !hasPhoneLock) created.phoneLockPassed()
        flow = created
    }

    fun refreshFinger(hasFinger: Boolean) {
        flow?.setFingerprint(hasFinger && appLock.usesFingerprint)
    }
}
