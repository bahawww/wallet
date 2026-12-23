package com.ivy.wallet.ui.theme.components

import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.ivy.ui.R
import com.ivy.ui.component.GroupedListArrangement
import com.ivy.wallet.domain.data.Reorderable
import com.ivy.wallet.ui.theme.modal.IvyModal
import com.ivy.wallet.ui.theme.modal.ModalSave
import com.ivy.wallet.ui.theme.modal.ModalTitle

/** Passes the items to [onReordered] in the new order, each with its place as the order number. */
@Suppress("ParameterNaming", "UNCHECKED_CAST")
@Composable
fun <T : Reorderable> BoxScope.ReorderModalSingleType(
    visible: Boolean,
    initialItems: List<T>,
    dismiss: () -> Unit,
    onReordered: (List<T>) -> Unit,
    ItemContent: @Composable (Int, T) -> Unit
) {
    // Keyed by the place before the change: the items have no common id
    var items by remember(visible) { mutableStateOf(initialItems.withIndex().toList()) }

    IvyModal(
        visible = visible,
        scrollState = null,
        dismiss = dismiss,
        PrimaryAction = {
            ModalSave(
                modifier = Modifier.testTag("reorder_done"),
                enabled = visible
            ) {
                onReordered(
                    items.mapIndexed { index, (_, item) ->
                        item.withNewOrderNum(index.toDouble()) as T
                    }
                )
                dismiss()
            }
        }
    ) {
        ModalTitle(text = stringResource(R.string.reorder))
        ReorderList(
            modifier = Modifier.weight(1f, fill = false),
            items = items,
            onMove = { from, to -> items = items.move(from, to) },
            ItemContent = ItemContent
        )
    }
}

internal fun <T> List<T>.move(from: Int, to: Int): List<T> =
    toMutableList().apply { add(to, removeAt(from)) }

@Suppress("ParameterNaming")
@Composable
internal fun <T> ReorderList(
    items: List<IndexedValue<T>>,
    onMove: (from: Int, to: Int) -> Unit,
    modifier: Modifier = Modifier,
    ItemContent: @Composable (Int, T) -> Unit
) {
    val listState = rememberLazyListState()
    val drag = remember(listState) { DragState(listState) }
    drag.keys = items.map { it.index }
    drag.onMove = onMove

    val scrollStep = with(LocalDensity.current) { 6.dp.toPx() }
    LaunchedEffect(drag.key) {
        while (drag.key != null) {
            withFrameNanos { }
            drag.scrollAtEdge(scrollStep)
        }
    }

    LazyColumn(
        modifier = modifier,
        state = listState,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = GroupedListArrangement
    ) {
        itemsIndexed(items, key = { _, it -> it.index }) { index, (key, item) ->
            val dragged = drag.key == key
            ReorderRow(
                modifier = if (dragged) {
                    Modifier
                        .zIndex(1f)
                        .graphicsLayer { translationY = drag.offset }
                } else {
                    Modifier.animateItem()
                },
                index = index,
                count = items.size,
                dragged = dragged,
                onMove = onMove,
                handleModifier = Modifier.pointerInput(key) {
                    detectVerticalDragGestures(
                        onDragStart = { drag.start(key) },
                        onDragEnd = drag::stop,
                        onDragCancel = drag::stop,
                        onVerticalDrag = { change, amount ->
                            change.consume()
                            drag.dragBy(amount)
                        }
                    )
                }
            ) {
                ItemContent(index, item)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ReorderRow(
    index: Int,
    count: Int,
    dragged: Boolean,
    onMove: (from: Int, to: Int) -> Unit,
    modifier: Modifier = Modifier,
    handleModifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val moveUp = stringResource(R.string.move_up)
    val moveDown = stringResource(R.string.move_down)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                customActions = buildList {
                    if (index > 0) {
                        add(CustomAccessibilityAction(moveUp) { onMove(index, index - 1); true })
                    }
                    if (index < count - 1) {
                        add(CustomAccessibilityAction(moveDown) { onMove(index, index + 1); true })
                    }
                }
            },
        shape = if (dragged) {
            MaterialTheme.shapes.large
        } else {
            ListItemDefaults.segmentedShapes(index = index, count = count).shape
        },
        color = if (dragged) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        shadowElevation = if (dragged) 6.dp else 0.dp
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 64.dp)
                .padding(start = 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                content()
            }
            Box(
                modifier = handleModifier
                    .size(48.dp)
                    .testTag("reorder_drag_handle"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_drag_handle),
                    contentDescription = stringResource(R.string.reorder),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private class DragState(private val listState: LazyListState) {
    var keys: List<Int> = emptyList()
    var onMove: (from: Int, to: Int) -> Unit = { _, _ -> }

    var key by mutableStateOf<Int?>(null)
        private set
    var offset by mutableFloatStateOf(0f)
        private set

    fun start(key: Int) {
        this.key = key
        offset = 0f
    }

    fun stop() {
        key = null
        offset = 0f
    }

    fun dragBy(amount: Float) {
        offset += amount
        swapIfNeeded()
    }

    suspend fun scrollAtEdge(step: Float) {
        val layout = listState.layoutInfo
        val item = layout.visibleItemsInfo.find { it.key == key } ?: return
        val top = item.offset + offset
        val scroll = when {
            offset < 0 && top < layout.viewportStartOffset -> -step
            offset > 0 && top + item.size > layout.viewportEndOffset -> step
            else -> return
        }
        offset += listState.scrollBy(scroll)
        swapIfNeeded()
    }

    private fun swapIfNeeded() {
        val visible = listState.layoutInfo.visibleItemsInfo
        val item = visible.find { it.key == key } ?: return
        // The list was not measured since the last swap
        if (keys.getOrNull(item.index) != key) return

        val middle = item.offset + offset + item.size / 2f
        val target = visible.find {
            it.key != key && middle >= it.offset && middle <= it.offset + it.size
        } ?: return
        val newTop = if (target.index > item.index) {
            target.offset + target.size - item.size
        } else {
            target.offset
        }
        if (item.index == listState.firstVisibleItemIndex ||
            target.index == listState.firstVisibleItemIndex
        ) {
            // Otherwise the list follows the key of its first row
            listState.requestScrollToItem(
                listState.firstVisibleItemIndex,
                listState.firstVisibleItemScrollOffset
            )
        }
        onMove(item.index, target.index)
        offset += item.offset - newTop
    }
}
