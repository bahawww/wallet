package com.ivy.accounts

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.res.stringResource
import com.ivy.ui.R
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalKitOverlay

/** "Belum kesimpan" with "Coba lagi", once for what [failed]. */
@Suppress("ParameterNaming") // it is told after the toast
@Composable
internal fun <T : Any> FailureToast(failed: T?, onShown: () -> Unit, onRetry: (T) -> Unit) {
    val shown by rememberUpdatedState(onShown)
    val tryAgain by rememberUpdatedState(onRetry)
    val overlay = LocalKitOverlay.current
    val message = stringResource(R.string.k3_common_not_saved)
    val retry = stringResource(R.string.k3_common_retry)
    if (failed != null) {
        LaunchedEffect(failed) {
            overlay.show(KitToast(message, retry, isError = true) { tryAgain(failed) })
            shown()
        }
    }
}
