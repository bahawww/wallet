package com.ivy.ui.kit.filter

import androidx.compose.runtime.Composable
import com.ivy.ui.kit.frame.KitLayer
import com.ivy.ui.kit.frame.KitLayerKind
import com.ivy.ui.kit.model.FileJob

/** Export and backup. [onCancel] = the left button, back and a tap beside it, in every state. The worker of Filter dan export fills it. */
@Composable
fun FilePopup(job: FileJob, onCancel: () -> Unit, onShare: () -> Unit, onRetry: () -> Unit) {
    KitLayer(KitLayerKind.Popup, onCancel) { TODO("filter-export FilePopup") }
}
