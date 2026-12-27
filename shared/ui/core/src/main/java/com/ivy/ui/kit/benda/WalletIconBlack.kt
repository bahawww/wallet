package com.ivy.ui.kit.benda

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/** Closed black wallet, 132 x 104 dp: PIN screen, App lock, covered app in Recents. Decorative, no description. */
@Composable
fun WalletIconBlack(dark: Boolean, modifier: Modifier = Modifier) = Spacer(modifier.size(132.dp, 104.dp).drawWithCache {
    val u = density
    fun p(d: String) = svgPath(d, u, u)
    val fill = p("M0 23Q0 12 11 12H44C51 12 52 26 66 26S81 12 88 12H121Q132 12 132 23V82Q132 104 110 104H22Q0 104 0 82Z")
    val rim = p("M3.5 24V18Q3.5 1.5 20 1.5H112Q128.5 1.5 128.5 18V24")
    val back = Path().apply { addRoundRect(RoundRect(3 * u, u, 129 * u, 91 * u, CornerRadius(17 * u))) }
    val shade = if (dark) null else shadowImage(size, 44 * u, listOf(Shade(union(back, fill), 0f, 12 * u, 14 * u, Color(20, 20, 24, 51))))
    val front = pocketImage(
        dark, fill, p("M.5 23Q.5 12.5 11 12.5H44C51 12.5 52 26.5 66 26.5S81 12.5 88 12.5H121Q131.5 12.5 131.5 23"),
        p("M6 24Q6 18 12 18H41C49 18 51 32 66 32S83 18 91 18H120Q126 18 126 24V81Q126 98 109 98H23Q6 98 6 81Z"),
        1.1f * u, floatArrayOf(4 * u, 2.8f * u), 12 * u, 0f,
    )
    val inside = Brush.verticalGradient(0f to Color(0xFF2A2A2D), .45f to Color(0xFF0C0C0D), startY = u, endY = 91 * u)
    onDrawBehind {
        shade?.draw(this)
        drawPath(back, inside)
        drawPath(rim, Color.White.copy(if (dark) .28f else .2f), style = Stroke(u))
        drawImage(front)
    }
})
