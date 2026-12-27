package com.ivy.ui.kit.frame

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import com.ivy.ui.kit.model.OptionUi

/** Moves an item while a finger holds it for 300 ms (cards, envelopes, tickets) or pulls its handle (sheets). */
@Stable
interface KitReorder {
    /** Index of the item under the finger, -1 = none. */
    val moving: Int

    /** On every item, of a list or of a grid: it measures its own place, the nearest center is the target. [name] is read as "GoPay, urutan 2 dari 4". */
    fun Modifier.reorderItem(index: Int, count: Int, name: String): Modifier

    /** On the handle: the pull starts at once, a tap opens Naikin / Turunin. */
    fun Modifier.reorderHandle(index: Int): Modifier
}

/** [onMove] is called for each place that the item passes, [onDrop] once at the end. A canceled gesture moves it back. */
@Composable
fun rememberKitReorder(
    scroll: LazyListState?,
    onMove: (from: Int, to: Int) -> Unit,
    onDrop: () -> Unit = {}
): KitReorder =
    TODO("02 Reorder")

/** [title] null = the only group. */
class SortGroup(val title: String?, val rows: List<OptionUi>)

/** "Urutkan": tile, name, handle. Each move is saved at once. [done] null = no button (Akun). */
@Composable
fun SortSheet(
    title: String,
    groups: List<SortGroup>,
    onMove: (group: Int, from: Int, to: Int) -> Unit,
    onDismiss: () -> Unit,
    done: String? = null,
    action: @Composable () -> Unit = {},
) {
    KitLayer(KitLayerKind.Sheet, onDismiss) { TODO("02 Reorder") }
}
