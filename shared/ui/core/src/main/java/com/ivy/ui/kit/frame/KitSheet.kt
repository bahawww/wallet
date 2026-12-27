package com.ivy.ui.kit.frame

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Content = as high as what is in it. Tall = window - 60, for a sheet with a search field. */
enum class KitSheetHeight { Content, Tall }

/**
 * [onBack] = an inner part (Jumlah in Filter, Tanggal in the periods): the back icon stands before the title. [action] = right
 * of the title: SheetLink or BarIcon. [button] stays below the scrolling [content]. A sheet that needs its own list
 * (LazyColumn, grid) sets [scrolls] to false. Everything that closes it calls [onDismiss] once.
 */
@Composable
fun KitSheet(
    title: String,
    onDismiss: () -> Unit,
    height: KitSheetHeight = KitSheetHeight.Content,
    scrolls: Boolean = true,
    onBack: (() -> Unit)? = null,
    action: @Composable RowScope.() -> Unit = {},
    button: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    KitLayer(KitLayerKind.Sheet, onDismiss) { TODO("02 KitSheet") }
}

/** Text at the right of a sheet title: 44 high, 12 at the sides, w600 on2 ([isStrong] = on: "Selesai"). 15 sp, [isSmall] 14,5 ("Hapus semua", "Pakai saldo"). */
@Composable
fun SheetLink(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isSmall: Boolean = false,
    isStrong: Boolean = false
) {
    TODO("02 KitSheet")
}
