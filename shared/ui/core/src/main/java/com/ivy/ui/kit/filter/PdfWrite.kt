package com.ivy.ui.kit.filter

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.res.ResourcesCompat
import com.ivy.ui.R
import java.io.IOException

private const val Ink = 0xFF111112.toInt()
private const val Quiet = 0xFF68686E.toInt()
private const val Dash = 0xFFB4B4BA.toInt()
private const val White = 0xFFFFFFFF.toInt()
private const val DashOn = 3f
private const val DashOff = 2f
private const val DashLeft = 48f
private const val DashRight = 547f

private const val BigSize = 22f
private const val BigSpacing = -.03f
private const val SmallestOptical = 14f

/** Inter 500 and 600 with digits of one width, as the page writes and measures them. */
class PdfFonts(context: Context) {
    private val inter: Typeface? = ResourcesCompat.getFont(context, R.font.inter_variable)
    private val paints = mutableMapOf<Pair<Float, Boolean>, Paint>()

    fun paint(size: Float, isStrong: Boolean): Paint = paints.getOrPut(size to isStrong) {
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG).also {
            it.typeface = inter
            it.fontVariationSettings =
                "'wght' ${if (isStrong) 600 else 500}, 'opsz' ${maxOf(size, SmallestOptical).toInt()}"
            it.fontFeatureSettings = "'tnum'"
            it.textSize = size
            it.letterSpacing = if (size >= BigSize) BigSpacing else 0f
        }
    }

    fun width(text: String, size: Float, isStrong: Boolean): Float = paint(size, isStrong).measureText(text)
}

/** One page on white, one unit of the canvas is one point. */
fun drawPdfPage(canvas: Canvas, page: PdfPage, fonts: PdfFonts) {
    canvas.drawRect(0f, 0f, PageWidth.toFloat(), PageHeight.toFloat(), Paint().apply { color = White })
    page.texts.forEach {
        val paint = fonts.paint(it.size, it.isStrong)
        paint.color = if (it.isQuiet) Quiet else Ink
        paint.textAlign = if (it.isRight) Paint.Align.RIGHT else Paint.Align.LEFT
        canvas.drawText(it.text, it.x, it.baseline, paint)
    }
    page.dashY?.let { top ->
        val line = Paint().apply {
            color = Dash
            style = Paint.Style.STROKE
            strokeWidth = 1f
            pathEffect = DashPathEffect(floatArrayOf(DashOn, DashOff), 0f)
        }
        canvas.drawLine(DashLeft, top + line.strokeWidth / 2, DashRight, top + line.strokeWidth / 2, line)
    }
}

/** On IO. Throws what the phone throws. */
fun writePdf(context: Context, report: PdfReport, uri: Uri) {
    val fonts = PdfFonts(context)
    val pages = pdfPages(report, fonts::width) { page, count ->
        context.getString(R.string.k3_export_page, page, count)
    }
    val document = PdfDocument()
    try {
        pages.forEachIndexed { i, content ->
            val page = document.startPage(PdfDocument.PageInfo.Builder(PageWidth, PageHeight, i + 1).create())
            drawPdfPage(page.canvas, content, fonts)
            document.finishPage(page)
        }
        val out = context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("No stream for $uri")
        out.use(document::writeTo)
    } finally {
        document.close()
    }
}
