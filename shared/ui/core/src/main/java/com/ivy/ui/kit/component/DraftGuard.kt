package com.ivy.ui.kit.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.res.stringResource
import com.ivy.ui.R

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
): DraftGuard = TODO("03 DraftGuard")
