package com.ivy.ui.kit.frame

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.ivy.ui.R

/** [item] = KitTile(size = 60.dp) or AccountCard(kind = Popup); the popup tilts it. [text] only when the result is not clear. */
@Composable
fun ConfirmPopup(
    title: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    text: String? = null,
    cancel: String = stringResource(R.string.k3_common_cancel),
    item: (@Composable () -> Unit)? = null,
) {
    KitLayer(KitLayerKind.Popup, onDismiss) { TODO("02 ConfirmPopup") }
}

/** Runs only after a hold of one second. [spoken] = what TalkBack reads on the button and runs at once: "Hapus akun BCA, nggak bisa dibalikin". [filled] 0..1 = how far the hold is, for a snapshot. */
@Composable
fun HoldConfirm(
    title: String,
    text: String,
    spoken: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirm: String = stringResource(R.string.k3_common_hold_delete),
    filled: Float = 0f,
    item: (@Composable () -> Unit)? = null,
) {
    KitLayer(KitLayerKind.Popup, onDismiss) { TODO("02 HoldConfirm") }
}

/** Can't be closed. [progress] 0..1, null = unknown. */
@Composable
fun WaitSheet(title: String, progress: (() -> Float)? = null) {
    KitLayer(KitLayerKind.Popup, onDismiss = {}) { TODO("02 WaitSheet") }
}
