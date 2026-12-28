package com.ivy.wallet.ui.applocked

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.ivy.navigation.AppLockScreen
import com.ivy.navigation.AppLockStep
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalKitOverlay
import com.ivy.ui.kit.pin.AppLockEvent
import com.ivy.ui.kit.pin.AppLockPage
import com.ivy.ui.kit.pin.PinEvent
import com.ivy.ui.kit.pin.PinPage

@Composable
@Suppress("FunctionNaming")
fun AppLockScreenImpl(screen: AppLockScreen) {
    val model: AppLockViewModel = screenScopedViewModel()
    if (screen.step == AppLockStep.Settings) Settings(model) else PinStep(screen.step, model)
}

@Composable
private fun Settings(model: AppLockViewModel) {
    val nav = navigation()
    val context = LocalContext.current
    // Also after a visit to the settings of the phone
    LifecycleResumeEffect(Unit) {
        model.refresh(context.finger())
        onPauseOrDispose {}
    }
    AppLockPage(
        state = model.state,
        onEvent = { event ->
            when (event) {
                AppLockEvent.Back -> nav.back()
                is AppLockEvent.Turn -> nav.navigateTo(
                    AppLockScreen(if (event.isOn) AppLockStep.NewPin else AppLockStep.TurnOff)
                )

                is AppLockEvent.Fingerprint ->
                    if (model.state.hasEnrolled) {
                        model.setFingerprint(event.isOn)
                    } else {
                        context.openSecuritySettings()
                    }

                is AppLockEvent.After -> model.setAfter(event.seconds)
                AppLockEvent.ChangePin -> nav.navigateTo(AppLockScreen(AppLockStep.OldPin))
                AppLockEvent.LockNow -> model.lockNow()
            }
        },
    )
}

@Composable
private fun PinStep(step: AppLockStep, model: AppLockViewModel) {
    val nav = navigation()
    val context = LocalContext.current
    val overlay = LocalKitOverlay.current
    val flow = remember(model) { model.flow(step, context.finger() == Finger.Ready) }
    val auth = rememberDeviceAuth(
        onFingerprint = flow::fingerprintPassed,
        onPhoneLock = flow::phoneLockPassed,
    )
    val title = stringResource(R.string.k3_lock_turn_off)
    val changed = stringResource(R.string.k3_lock_pin_changed)
    LaunchedEffect(flow.result) {
        val result = flow.result ?: return@LaunchedEffect
        if (result is PinResult.Saved && result.isChange) overlay.show(KitToast(changed))
        nav.back()
    }
    PinPage(
        state = flow.state,
        onEvent = { event ->
            if (event == PinEvent.Back) {
                nav.back()
            } else {
                handlePin(event, flow, auth, context, title)
            }
        },
    )
}
