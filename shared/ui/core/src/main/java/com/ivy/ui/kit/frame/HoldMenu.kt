package com.ivy.ui.kit.frame

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier

/** [isApart] = below the line: Hapus. */
@Immutable
class HoldAction(val label: String, @DrawableRes val icon: Int, val isApart: Boolean = false, val onClick: () -> Unit)

/**
 * A [row] that opens a menu when it is held. [title] = what is held, KitShot(held = title) opens it for a snapshot.
 * TxRow and KitRow have it inside: give them `actions`. No actions = only the row.
 */
@Composable
fun HoldMenu(title: String, actions: List<HoldAction>, modifier: Modifier = Modifier, row: @Composable () -> Unit) {
    TODO("02 HoldMenu")
}

/** Edit, Copy, Jadiin template, Hapus: the menu of every TxRow. A page takes the finished one, `rememberTxMenu()` of legacy.ui.kit; this one is for snapshots. */
@Composable
fun txActions(onEdit: () -> Unit, onCopy: () -> Unit, onTemplate: () -> Unit, onDelete: () -> Unit): List<HoldAction> =
    TODO("02 HoldMenu")
