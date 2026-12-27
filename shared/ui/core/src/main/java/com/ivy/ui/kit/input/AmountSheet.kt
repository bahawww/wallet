package com.ivy.ui.kit.input

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.res.stringResource
import com.ivy.ui.R
import com.ivy.ui.kit.frame.KitLayer
import com.ivy.ui.kit.frame.KitLayerKind
import com.ivy.ui.kit.model.KitEntry

/** A pill below the number, "2.500": [onClick] saves at once. */
@Immutable
class AmountShortcut(val label: String, val onClick: () -> Unit)

/**
 * [entry] = `rememberKitEntry(value, currency, decimals, replaces = true)`. [onSave] gets the value; nothing typed = the old one, unrounded.
 * [action] stands left of ± and the calculator: "Ambil", the trash of a rate. [above] = below the title (Segmented of a transaction),
 * [below] = below the number (free money of a goal, "Sisa GoPay"): with it the 18 below the number is gone, it brings its own space.
 * The sheet never closes itself: the page stops composing it after [onSave], or keeps it when the amount is too much. [isMissing] = title "Isi angkanya dulu", for a snapshot.
 */
@Composable
fun AmountSheet(
    title: String,
    entry: KitEntry,
    onSave: (Double) -> Unit,
    onDismiss: () -> Unit,
    ok: String = stringResource(R.string.k3_common_save),
    allowsZero: Boolean = false,
    allowsMinus: Boolean = false,
    shortcuts: List<AmountShortcut> = emptyList(),
    isMissing: Boolean = false,
    action: @Composable RowScope.() -> Unit = {},
    above: @Composable ColumnScope.() -> Unit = {},
    below: @Composable ColumnScope.() -> Unit = {},
) {
    KitLayer(KitLayerKind.Sheet, onDismiss) { TODO("04 AmountSheet") }
}
