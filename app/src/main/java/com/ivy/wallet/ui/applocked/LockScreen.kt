package com.ivy.wallet.ui.applocked

import android.content.Context
import android.view.Window
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog // kit-ok: lock above every window
import androidx.compose.ui.window.DialogProperties // kit-ok: lock above every window
import androidx.compose.ui.window.DialogWindowProvider // kit-ok: lock above every window
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitCurve
import com.ivy.ui.kit.benda.WalletIconBlack
import com.ivy.ui.kit.frame.KitDock
import com.ivy.ui.kit.frame.KitFloating
import com.ivy.ui.kit.frame.KitWindow
import com.ivy.ui.kit.pin.PinEvent
import com.ivy.ui.kit.pin.PinMode
import com.ivy.ui.kit.pin.PinPage
import com.ivy.wallet.RootViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

private const val PromptDelay = 560L
private const val FadeMillis = 160
private const val CoverScale = 1.47f

/**
 * The lock above everything else: a window of its own, so that no sheet or dialog of the app can stay above it
 * and back never reaches the pages below.
 */
// The lock needs the one model of the activity
@Suppress("ViewModelForwarding")
@Composable
fun LockLayer(
    root: RootViewModel,
    isLocked: Boolean,
    onLeave: () -> Unit,
    onReady: () -> Unit = {},
    revealAlpha: () -> Float = { 1f },
    model: LockViewModel = viewModel(),
) {
    val context = LocalContext.current
    LockLayerSurface(
        root = root,
        isLocked = isLocked,
        onLeave = onLeave,
        onReady = onReady,
        model = model,
        hasFinger = { context.finger() == Finger.Ready },
        hasPhoneLock = { context.hasPhoneLock() },
    ) { flow, fade, onDismiss ->
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
                dismissOnClickOutside = false,
                securePolicy = SecureFlagPolicy.SecureOn,
            ),
        ) {
            FullWindow()
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = fade() * revealAlpha() }) {
                LockPage(root, model, flow, isLocked, onLeave)
                if (root.isCovered) Cover()
            }
        }
    }
}

/** Drives [LockLayer]'s lock lifecycle and fade animation independently of the Android Dialog shell. */
@Suppress("LongParameterList", "ViewModelForwarding")
@Composable
internal fun LockLayerSurface(
    root: RootViewModel,
    isLocked: Boolean,
    onLeave: () -> Unit,
    onReady: () -> Unit,
    model: LockViewModel,
    hasFinger: () -> Boolean,
    hasPhoneLock: () -> Boolean,
    content: @Composable (flow: PinFlow, fade: () -> Float, onDismiss: () -> Unit) -> Unit,
) {
    val session = root.lockSession
    val fingerReady by rememberUpdatedState(hasFinger)
    val phoneLockReady by rememberUpdatedState(hasPhoneLock)
    val fade = remember { Animatable(1f) }
    var isShown by remember { mutableStateOf(false) }
    LaunchedEffect(isLocked, session) {
        if (isLocked) {
            model.begin(session, fingerReady(), phoneLockReady())
            fade.snapTo(1f)
            // Wait a frame only when another app window may already be open below
            if (root.wasUnlocked) withFrameNanos {}
            isShown = true
        } else if (isShown) {
            fade.animateTo(0f, tween(FadeMillis, easing = KitCurve.Out)) // kit-ok: app-lock.md
            isShown = false
        }
    }
    val flow = model.flow
    if (isShown && flow != null) {
        SideEffect { onReady() }
        content(flow, { fade.value }) {
            if (isLocked && flow.result == null && !flow.back()) onLeave()
        }
    }
}

/** The window of the dialog: the whole screen, no dim, no animation, icons for the theme. */
@Composable
private fun FullWindow() {
    val view = LocalView.current
    val window: Window = (view.parent as? DialogWindowProvider)?.window ?: return
    val isLight = !Kit.colors.isDark
    SideEffect {
        window.setDimAmount(0f)
        window.setWindowAnimations(0)
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = isLight
            isAppearanceLightNavigationBars = isLight
        }
    }
}

@Composable
private fun LockPage(
    root: RootViewModel,
    model: LockViewModel,
    flow: PinFlow,
    isLocked: Boolean,
    onLeave: () -> Unit,
) {
    val context = LocalContext.current
    val auth = rememberDeviceAuth(
        onFingerprint = { model.flow?.fingerprintPassed() },
        onPhoneLock = { model.flow?.phoneLockPassed() },
    )
    val title = stringResource(R.string.k3_lock_unlock)
    LifecycleResumeEffect(flow) {
        model.refreshFinger(context.finger() == Finger.Ready)
        onPauseOrDispose {}
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(flow) {
        lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.RESUMED) }
        delay(PromptDelay)
        val state = flow.state
        if (model.isOffered || state.filled > 0) return@LaunchedEffect
        when {
            state.mode == PinMode.Unlock && state.hasFingerprint -> {
                model.isOffered = true
                auth.fingerprint(title)
            }

            state.mode == PinMode.Upgrade -> {
                model.isOffered = true
                auth.phoneLock()
            }
        }
    }
    LaunchedEffect(flow.result) {
        flow.result?.takeIf { root.isAppLocked() }?.let(root::lockDone)
    }
    KitWindow(floating = KitFloating(KitDock.None, tab = null)) {
        PinPage(
            state = flow.state,
            onEvent = { event ->
                if (!isLocked || flow.result != null) return@PinPage
                when (event) {
                    PinEvent.Back -> if (!flow.back()) onLeave()
                    PinEvent.Open -> if (context.hasPhoneLock()) auth.phoneLock() else flow.phoneLockPassed()
                    else -> handlePin(event, flow, auth, context, title)
                }
            },
        )
    }
}

/** What the PIN page does the same on the lock and on the pages of App lock. */
internal fun handlePin(
    event: PinEvent,
    flow: PinFlow,
    auth: DeviceAuth,
    context: Context,
    fingerprintTitle: String,
) {
    when (event) {
        is PinEvent.Digit -> flow.digit(event.digit)
        PinEvent.Erase -> flow.erase()
        PinEvent.Fingerprint -> auth.fingerprint(fingerprintTitle)
        PinEvent.Forgot -> flow.forgot(context.hasPhoneLock())
        PinEvent.ForgotDismiss -> flow.dismissPopup()
        PinEvent.ForgotConfirm -> {
            flow.dismissPopup()
            if (context.hasPhoneLock()) auth.phoneLock() else context.openSecuritySettings()
        }

        PinEvent.Back, PinEvent.Open -> Unit
    }
}

/** What the recent apps show: the closed wallet, nothing of the app. */
@Composable
fun Cover(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().background(Kit.colors.bg), Alignment.Center) {
        WalletIconBlack(
            Kit.colors.isDark,
            Modifier.graphicsLayer {
                scaleX = CoverScale
                scaleY = CoverScale
            },
        )
    }
}
