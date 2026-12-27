package com.ivy.ui.kit.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.frame.HoldAction

/**
 * Rows of settings: minHeight 56. Amounts come as text from `money(...)`. [isValueQuiet] = value in on2 w500 (settings), [isQuiet] = also the title in on2 w500.
 * [end] = after the value and before the arrow of [opens], inside the row: gray block while loading, check, handle, round button, x. [actions] = HoldMenu. [selected] = the row whose
 * page is open beside it (tablet), or the chosen category. [enabled] false: alpha .4 for all of it. [isDimmed] = title and value on3 (Jam).
 * [isValueStrong] = value w600 on: "Gagal", "Over". [flyKey] goes to the tile.
 */
@Composable
fun KitRow(
    title: String,
    modifier: Modifier = Modifier,
    tile: (@Composable () -> Unit)? = null,
    subtitle: String? = null,
    value: String? = null,
    subvalue: String? = null,
    opens: KitOpens = KitOpens.Nothing,
    minHeight: Dp = KitSize.Row,
    isQuiet: Boolean = false,
    isValueQuiet: Boolean = isQuiet,
    isValueStrong: Boolean = false,
    isDimmed: Boolean = false,
    enabled: Boolean = true,
    selected: Boolean = false,
    flyKey: String? = null,
    actions: List<HoldAction> = emptyList(),
    end: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    TODO("03 KitRow")
}

/** The same row with a [subtitle] in two colors: "28.000" on w500, ", GoPay" on2. */
@Composable
fun KitRow(
    title: String,
    subtitle: AnnotatedString,
    modifier: Modifier = Modifier,
    tile: (@Composable () -> Unit)? = null,
    value: String? = null,
    subvalue: String? = null,
    opens: KitOpens = KitOpens.Nothing,
    minHeight: Dp = KitSize.Row,
    isQuiet: Boolean = false,
    isValueQuiet: Boolean = isQuiet,
    isValueStrong: Boolean = false,
    isDimmed: Boolean = false,
    enabled: Boolean = true,
    selected: Boolean = false,
    flyKey: String? = null,
    actions: List<HoldAction> = emptyList(),
    end: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    TODO("03 KitRow")
}

/** A fact of a form or of one item: 54 high, label on2, value at the right, no arrow. [value] null = [empty] in on2. [isStrong] = MissingField. */
@Composable
fun DetailRow(
    label: String,
    value: String?,
    modifier: Modifier = Modifier,
    empty: String = defaultEmpty(),
    isValueQuiet: Boolean = value == null,
    isStrong: Boolean = false,
    isOneLine: Boolean = false,
    minHeight: Dp = 54.dp,
    onClick: (() -> Unit)? = null,
) {
    TODO("03 DetailRow")
}

/** "Tambah". */
@Composable
private fun defaultEmpty(): String = androidx.compose.ui.res.stringResource(com.ivy.ui.R.string.k3_common_add)

/** The whole row switches. [isQuiet] = title in on2 w500, in a form. [enabled] false: alpha .4 for all of it, also the switch. [isDimmed] = title on3 and the switch off, no alpha (App lock). */
@Composable
fun SwitchRow(
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    tile: (@Composable () -> Unit)? = null,
    subtitle: String? = null,
    minHeight: Dp = 56.dp,
    isQuiet: Boolean = false,
    isDimmed: Boolean = false,
    enabled: Boolean = true,
) {
    TODO("03 SwitchRow")
}
