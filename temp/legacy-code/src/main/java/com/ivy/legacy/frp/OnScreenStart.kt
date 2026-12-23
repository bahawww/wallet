package com.ivy.legacy.frp

import android.annotation.SuppressLint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import com.ivy.ui.motion.isScreenCurrent

@Deprecated("Legacy code. Don't use it, please.")
@SuppressLint("ComposableNaming")
@Composable
fun onScreenStart(
    cleanUp: () -> Unit = {},
    start: () -> Unit
) {
    val latestStart by rememberUpdatedState(start)
    val latestCleanup by rememberUpdatedState(cleanUp)
    // The screen can come back before it is gone, when another one used the same view model
    val current = isScreenCurrent()
    DisposableEffect(current) {
        if (current) latestStart()
        onDispose { if (current) latestCleanup() }
    }
}
