package com.ivy.ui.kit.component

import android.annotation.SuppressLint
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.kit.frame.ConfirmPopup

/** False while another screen is on top, so a form below does not take that screen's back. */
@SuppressLint("ComposeCompositionLocalUsage")
@Suppress("CompositionLocalAllowlist")
val LocalDraftCurrent = compositionLocalOf { true }

/** Every way out of a form goes through [leave]: the back icon, the back gesture (inside), the x of a dialog. */
@Stable
interface DraftGuard {
    fun leave()
}

/** [isChanged] = the fields differ from when the form opened (both in `rememberSaveable`, see 03 DraftGuard). Then a popup asks first. [isAsking] = open at the start, for a snapshot. */
@Composable
fun rememberDraftGuard(
    isChanged: Boolean,
    onLeave: () -> Unit,
    title: String = stringResource(R.string.k3_common_draft_title),
    isAsking: Boolean = false,
): DraftGuard {
    var isOpen by rememberSaveable { mutableStateOf(isAsking) }
    val changed by rememberUpdatedState(isChanged)
    val leaveNow by rememberUpdatedState(onLeave)

    BackHandler(enabled = isChanged && LocalDraftCurrent.current) { isOpen = true }

    if (isOpen) {
        ConfirmPopup(
            title = title,
            confirm = stringResource(R.string.k3_common_draft_discard),
            onConfirm = {
                isOpen = false
                leaveNow()
            },
            onDismiss = { isOpen = false },
            text = stringResource(R.string.k3_common_draft_text),
            cancel = stringResource(R.string.k3_common_draft_keep),
            item = { PlainTile(R.drawable.kit_edit, size = 60.dp) },
        )
    }

    return remember {
        object : DraftGuard {
            override fun leave() {
                if (changed) isOpen = true else leaveNow()
            }
        }
    }
}
