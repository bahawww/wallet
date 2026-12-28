@file:Suppress("MagicNumber")

package com.ivy.ui.testing.kit.filter

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import com.ivy.ui.R
import com.ivy.ui.kit.filter.PdfFonts
import com.ivy.ui.kit.filter.PdfReport
import com.ivy.ui.kit.filter.drawPdfPage
import com.ivy.ui.kit.filter.pdfPages
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitShot
import org.junit.Test

private const val SecondPage = 611.3f
private const val PageWidth = 595f
private const val GapEnd = 611f
private const val Gap = 0xFF808080.toInt()

/** `export-pdf`: the two pages of December side by side, at the size of the picture. */
class PdfShot : KitShot() {
    @Test
    fun pdf(): Unit = shot("export-pdf", KitFrame.L, floating = null, width = 1206, height = 842) {
        Pages(decemberReport())
    }

    @Test
    fun disaring(): Unit = shot("uji-pdf-disaring", KitFrame.L, floating = null, width = 1206, height = 842) {
        Pages(decemberReport(filter = "Makan, Belanja, Dari 50.000, kopi, Tanpa kantor, #Kuliah, ".repeat(3)))
    }

    @Composable
    private fun Pages(report: PdfReport) {
        val context = LocalContext.current
        val fonts = PdfFonts(context)
        val pages = pdfPages(report, fonts::width) { page, count ->
            context.getString(R.string.k3_export_page, page, count)
        }
        Canvas(Modifier.fillMaxSize()) {
            drawIntoCanvas {
                val canvas = it.nativeCanvas
                val point = density
                canvas.scale(point, point)
                pages.forEachIndexed { i, page ->
                    canvas.save()
                    canvas.translate(i * SecondPage, 0f)
                    drawPdfPage(canvas, page, fonts)
                    canvas.restore()
                }
                // Smooth edges, as the browser drew the picture
                val gap = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = Gap }
                canvas.drawRect(PageWidth, 0f, GapEnd, size.height / point, gap)
            }
        }
    }
}
