package com.ivy.importdata.csvimport

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitRadius
import com.ivy.ui.kit.kitDrops
import kotlinx.collections.immutable.ImmutableList
import kotlin.math.roundToInt

private val CellSide = 12.dp
private val CellTop = 6.dp
private const val CellHeight = 24
private const val CellHeightGrows = 15
private const val CellMaxWidth = 134
private val FadeWidth = 40.dp

/** Where each column starts and how wide it is, in px. */
private class Columns(val starts: IntArray, val widths: IntArray)

/**
 * The first rows of the file on a paper, which scrolls sideways. An empty [header] has no header row.
 * The column [marked] has the fill of a chosen one and is scrolled to the middle.
 */
@Composable
internal fun PaperTable(
    header: ImmutableList<String>,
    rows: ImmutableList<ImmutableList<String>>,
    rightAligned: ImmutableList<Boolean>,
    marked: Int?,
    modifier: Modifier = Modifier,
) {
    val scroll = rememberScrollState()
    val columns = remember { mutableStateOf<Columns?>(null) }
    val paper = Kit.colors.paper
    val description = stringResource(R.string.k3_import_a11y_preview)
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .kitDrops(Kit.shadow.lift, KitRadius.Item)
            .clip(KitRadius.Item)
            .background(paper)
            .semantics { contentDescription = description }
            .drawWithContent {
                drawContent()
                // A side with more to see fades away
                val fade = FadeWidth.toPx()
                val after = minOf(fade, (scroll.maxValue - scroll.value).toFloat())
                val before = minOf(fade, scroll.value.toFloat())
                if (after > 0f) {
                    drawRect(
                        Brush.horizontalGradient(listOf(Color.Transparent, paper), size.width - after, size.width),
                        Offset(size.width - after, 0f),
                        Size(after, size.height),
                    )
                }
                if (before > 0f) {
                    drawRect(
                        Brush.horizontalGradient(listOf(paper, Color.Transparent), 0f, before),
                        size = Size(before, size.height),
                    )
                }
            }
    ) {
        val viewport = constraints.maxWidth
        LaunchedEffect(marked, columns.value) {
            val at = columns.value
            if (at != null && marked != null && marked < at.widths.size) {
                scroll.animateScrollTo(at.starts[marked] - (viewport - at.widths[marked]) / 2)
            }
        }
        Box(Modifier.horizontalScroll(scroll)) {
            Cells(header, rows, rightAligned, marked, viewport) { columns.value = it }
        }
    }
}

@Composable
private fun Cells(
    header: ImmutableList<String>,
    rows: ImmutableList<ImmutableList<String>>,
    rightAligned: ImmutableList<Boolean>,
    marked: Int?,
    minWidth: Int,
    onColumns: (Columns) -> Unit,
) {
    val lines = if (header.isEmpty()) rows else listOf(header) + rows
    val width = lines.firstOrNull()?.size ?: return
    val minHeight = CellHeight + CellHeightGrows * Kit.type.k
    val maxWidth = CellMaxWidth * Kit.type.k
    Layout(
        content = {
            lines.forEachIndexed { row, cells ->
                cells.forEachIndexed { column, text ->
                    Cell(
                        text = text,
                        isHeader = row == 0 && header.isNotEmpty(),
                        isMarked = column == marked,
                        isRight = rightAligned.getOrElse(column) { false },
                        hasLineBelow = row < lines.lastIndex,
                        hasLineRight = column < width - 1,
                    )
                }
            }
        }
    ) { measurables, _ ->
        val cells = measurables.chunked(width)
        val widths = IntArray(width) { column ->
            minOf(
                maxWidth.dp.roundToPx(),
                cells.maxOf { it[column].maxIntrinsicWidth(Constraints.Infinity) },
            )
        }
        val rest = minWidth - widths.sum()
        if (rest > 0) {
            val total = widths.sum().coerceAtLeast(1)
            var given = 0
            widths.indices.forEach { column ->
                val share = if (column == width - 1) rest - given else rest * widths[column] / total
                widths[column] += share
                given += share
            }
        }
        // Summed before rounding: a row of 39 dp is not a whole number of pixels
        var bottom = 0f
        val edges = cells.map { row ->
            bottom += maxOf(minHeight.dp.toPx(), row.indices.maxOf { row[it].minIntrinsicHeight(widths[it]) }.toFloat())
            bottom.roundToInt()
        }
        val heights = List(edges.size) { edges[it] - if (it == 0) 0 else edges[it - 1] }
        val placed = cells.mapIndexed { row, items ->
            items.mapIndexed { column, cell -> cell.measure(Constraints.fixed(widths[column], heights[row])) }
        }
        val starts = IntArray(width)
        for (column in 1 until width) starts[column] = starts[column - 1] + widths[column - 1]
        onColumns(Columns(starts, widths))
        layout(widths.sum(), heights.sum()) {
            var y = 0
            placed.forEachIndexed { row, items ->
                items.forEachIndexed { column, cell -> cell.place(starts[column], y) }
                y += heights[row]
            }
        }
    }
}

@Composable
private fun Cell(
    text: String,
    isHeader: Boolean,
    isMarked: Boolean,
    isRight: Boolean,
    hasLineBelow: Boolean,
    hasLineRight: Boolean,
) {
    val colors = Kit.colors
    val style = if (isHeader) Kit.type.caption else Kit.type.meta
    val fill = when {
        isMarked -> colors.sel
        isHeader -> colors.paper2
        else -> colors.paper
    }
    Box(
        Modifier
            .background(fill)
            .drawBehind {
                val line = 1.dp.toPx()
                if (hasLineBelow) drawRect(colors.ln, Offset(0f, size.height - line), Size(size.width, line))
                if (hasLineRight) drawRect(colors.ln, Offset(size.width - line, 0f), Size(line, size.height))
            }
            .padding(horizontal = CellSide, vertical = CellTop),
        contentAlignment = if (isRight) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        BasicText(
            text = text,
            style = style.copy(
                color = if (isHeader) colors.on2 else colors.on,
                textAlign = if (isRight) TextAlign.End else TextAlign.Start,
                lineBreak = LineBreak.Heading,
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
