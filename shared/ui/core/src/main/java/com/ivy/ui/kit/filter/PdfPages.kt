package com.ivy.ui.kit.filter

import androidx.compose.runtime.Immutable

// A4 in points, as in 9.3 of the report: sides 48, content from 44 down to 794
internal const val PageWidth = 595
internal const val PageHeight = 842
private const val Left = 48f
private const val Right = 547f
private const val Top = 44f
private const val Bottom = 794f

private const val NameX = 100f
private const val CategoryX = 267f
private const val AccountX = 371f
private const val NameWidth = 159f
private const val CategoryWidth = 96f
private const val AccountWidth = 84f
private const val NoteWidth = 355f

private const val Text = 10f
private const val TextLine = 14f
private const val Small = 9f
private const val SmallLine = 13f
private const val Big = 22f
private const val BigLine = 28f
private const val Total = 13f
private const val TotalLine = 18f

private const val HeadHeight = 42f
private const val HeadGap = 22f
private const val BeforeLabel = 24f
private const val RowPadding = 4f
private const val EndGap = 8f
private const val DashHeight = 1f
private const val EndRow = 20f
private const val LastRow = 24f
private const val FooterBottom = 30f

/** Where the baseline of Inter lies below the middle of its line, per point of size. */
private const val BelowMiddle = .3633f

/** How wide the text is on the page, in points. */
typealias PdfTextWidth = (text: String, size: Float, isStrong: Boolean) -> Float

/** One run of text: [x] is its left end, or its right end when [isRight]. */
@Immutable
class PdfText(
    val text: String,
    val x: Float,
    val baseline: Float,
    val size: Float,
    val isStrong: Boolean,
    val isQuiet: Boolean,
    val isRight: Boolean,
)

/** [dashY] = the top of the dashed line before the totals, when they are on this page. */
@Immutable
class PdfPage(val texts: List<PdfText>, val dashY: Float?)

/**
 * The report on as many pages as it needs. A row or the block of totals that would pass the bottom moves to the next
 * page whole. [pageNumber] writes "1 / 2".
 */
fun pdfPages(report: PdfReport, textWidth: PdfTextWidth, pageNumber: (Int, Int) -> String): List<PdfPage> {
    val sheet = Sheet(textWidth)
    sheet.head(report)
    report.rows.forEach(sheet::row)
    sheet.totals(report.end)
    return sheet.pages(pageNumber)
}

private class Sheet(private val textWidth: PdfTextWidth) {
    private val done = mutableListOf<List<PdfText>>()
    private var texts = mutableListOf<PdfText>()
    private var y = Top
    private var dashY: Float? = null

    /** The day of the row above on this page. */
    private var day: String? = null

    fun head(report: PdfReport) {
        val bottom = Top + HeadHeight
        val labelTop = bottom - TextLine
        add(report.amount, Right, Top, BigLine, Big, isStrong = true, isRight = true)
        add(report.label, Right, labelTop, TextLine, Text, isQuiet = true, isRight = true)
        val periodRoom = Right - Left - BeforeLabel - textWidth(report.amount, Big, true)
        val periodTop = if (report.filter.isEmpty()) bottom - BigLine else Top
        add(cut(report.period, periodRoom, Big, true), Left, periodTop, BigLine, Big, isStrong = true)
        if (report.filter.isNotEmpty()) {
            val room = Right - Left - BeforeLabel - textWidth(report.label, Text, false)
            add(cut(report.filter, room, Text, false), Left, labelTop, TextLine, Text, isQuiet = true)
        }
        y = bottom + HeadGap
    }

    fun row(row: PdfRow) {
        val name = wrap(row.name, NameWidth, Text)
        val note = row.note?.let { wrap(it, NoteWidth, Small) }.orEmpty()
        val below = if (row.baseAmount == null) 0f else SmallLine
        val height = maxOf(name.size * TextLine + note.size * SmallLine, TextLine + below) + 2 * RowPadding
        if (y + height > Bottom) turn()

        val top = y + RowPadding
        if (row.day != day) add(row.day, Left, top, TextLine, Text, isQuiet = true)
        day = row.day
        name.forEachIndexed { i, line -> add(line, NameX, top + i * TextLine, TextLine, Text) }
        note.forEachIndexed { i, line ->
            val noteTop = top + name.size * TextLine + i * SmallLine
            add(line, NameX, noteTop, SmallLine, Small, isQuiet = true)
        }
        val category = cut(row.category, CategoryWidth, Text, false)
        add(category, CategoryX, top, TextLine, Text, isQuiet = true)
        add(cut(row.account, AccountWidth, Text, false), AccountX, top, TextLine, Text, isQuiet = true)
        add(row.amount, Right, top, TextLine, Text, isRight = true)
        row.baseAmount?.let {
            add(it, Right, top + TextLine, SmallLine, Small, isQuiet = true, isRight = true)
        }
        y += height
    }

    fun totals(rows: List<Pair<String, String>>) {
        if (rows.isEmpty()) return
        val height = EndGap + DashHeight + EndGap + EndRow * (rows.size - 1) + LastRow
        if (y + height > Bottom) turn()
        dashY = y + EndGap
        y += EndGap + DashHeight + EndGap
        rows.dropLast(1).forEach { (label, amount) ->
            val top = y + (EndRow - TextLine) / 2
            add(label, Left, top, TextLine, Text, isQuiet = true)
            add(amount, Right, top, TextLine, Text, isQuiet = true, isRight = true)
            y += EndRow
        }
        val (label, amount) = rows.last()
        val top = y + (LastRow - TotalLine) / 2
        add(label, Left, top, TotalLine, Total, isStrong = true)
        add(amount, Right, top, TotalLine, Total, isStrong = true, isRight = true)
        y += LastRow
    }

    fun pages(pageNumber: (Int, Int) -> String): List<PdfPage> {
        val all = done + listOf(texts)
        return all.mapIndexed { i, page ->
            val footer = PdfText(
                text = pageNumber(i + 1, all.size),
                x = Right,
                baseline = baseline(PageHeight - FooterBottom - SmallLine, SmallLine, Small),
                size = Small,
                isStrong = false,
                isQuiet = true,
                isRight = true,
            )
            PdfPage(page + footer, dashY.takeIf { i == all.lastIndex })
        }
    }

    private fun turn() {
        done.add(texts)
        texts = mutableListOf()
        y = Top
        day = null
    }

    private fun add(
        text: String,
        x: Float,
        top: Float,
        line: Float,
        size: Float,
        isStrong: Boolean = false,
        isQuiet: Boolean = false,
        isRight: Boolean = false,
    ) {
        if (text.isEmpty()) return
        texts.add(PdfText(text, x, baseline(top, line, size), size, isStrong, isQuiet, isRight))
    }

    private fun baseline(top: Float, line: Float, size: Float): Float = top + line / 2 + size * BelowMiddle

    /** One line, "…" where it does not fit. */
    private fun cut(text: String, room: Float, size: Float, isStrong: Boolean): String {
        if (textWidth(text, size, isStrong) <= room) return text
        var kept = text.length - 1
        while (kept > 0 && textWidth(text.take(kept).trimEnd() + Ellipsis, size, isStrong) > room) kept--
        return text.take(kept).trimEnd() + Ellipsis
    }

    /** As many lines as the words need; a word wider than the line is broken. */
    private fun wrap(text: String, room: Float, size: Float): List<String> {
        val lines = mutableListOf<String>()
        var line = ""
        text.split(' ', '\n').filter { it.isNotEmpty() }.forEach { word ->
            val longer = if (line.isEmpty()) word else "$line $word"
            if (textWidth(longer, size, false) <= room) {
                line = longer
            } else {
                if (line.isNotEmpty()) lines.add(line)
                val parts = broken(word, room, size)
                lines.addAll(parts.dropLast(1))
                line = parts.last()
            }
        }
        if (line.isNotEmpty()) lines.add(line)
        return lines
    }

    /** A word in pieces that each fit a line. */
    private fun broken(word: String, room: Float, size: Float): List<String> {
        val pieces = mutableListOf<String>()
        var rest = word
        while (rest.length > 1 && textWidth(rest, size, false) > room) {
            var kept = rest.length - 1
            while (kept > 1 && textWidth(rest.take(kept), size, false) > room) kept--
            pieces.add(rest.take(kept))
            rest = rest.drop(kept)
        }
        return pieces + rest
    }
}

private const val Ellipsis = "…"
