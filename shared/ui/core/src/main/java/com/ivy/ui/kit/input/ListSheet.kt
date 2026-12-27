package com.ivy.ui.kit.input

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import com.ivy.ui.kit.frame.KitLayer
import com.ivy.ui.kit.frame.KitLayerKind
import com.ivy.ui.kit.model.OptionUi

/** A tap calls [onPick]; the page then stops composing the sheet. [selected] -1 = none. [hasChecks] false = the options are actions (Lainnya). [below] = after the options. */
@Composable
fun ListSheet(
    title: String,
    options: List<OptionUi>,
    selected: Int,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
    hasChecks: Boolean = true,
    action: @Composable RowScope.() -> Unit = {},
    below: (@Composable ColumnScope.() -> Unit)? = null,
) {
    KitLayer(KitLayerKind.Sheet, onDismiss) { TODO("04 ListSheet") }
}

/** ListSheet of actions with tiles and no check. */
@Composable
fun PickSheet(title: String, options: List<OptionUi>, onPick: (Int) -> Unit, onDismiss: () -> Unit) =
    ListSheet(title, options, selected = -1, onPick = onPick, onDismiss = onDismiss, hasChecks = false)
