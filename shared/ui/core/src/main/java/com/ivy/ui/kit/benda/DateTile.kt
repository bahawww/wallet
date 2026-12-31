package com.ivy.ui.kit.benda

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.ivy.ui.kit.linearSp

/** 42 dp tear-off day on Beranda: "24", or a short month name (3 letters). Font does not follow the system scale. */
@Composable
fun DateTile(
    label: String,
    ink: PaperInk,
    text: TextStyle,
    modifier: Modifier = Modifier,
    measurer: TextMeasurer = rememberTextMeasurer(),
    hideChrome: () -> Boolean = { false },
    contentModifier: Modifier = Modifier,
) {
    Box(modifier.size(42.dp)) {
        Spacer(Modifier.fillMaxSize().drawWithCache {
            val base = PaperCache.get("tgl${ink.dark}$density") {
                bake(82f, 82f) { withOrigin(20f, 20f) {
                    val r = rrect(0f, 0f, 42f, 42f, 12f)
                    if (ink.dark) { blurred(r, PaperShade(10f, 26f, -6f, Color.Black.copy(.6f))); ring(0f, 0f, 42f, 42f, 12f, Color.White.copy(.11f)) }
                    else { val c = Color(0xFF151719); blurred(r, PaperShade(8f, 24f, -6f, c.copy(.12f))); blurred(r, PaperShade(1f, 2f, 0f, c.copy(.04f))); ring(0f, 0f, 42f, 42f, 12f, c.copy(.06f)) }
                    drawRoundRect(ink.paper, size = Size(42f, 42f), cornerRadius = CornerRadius(12f))
                    for (x in floatArrayOf(11f, 27f)) {
                        drawRoundRect(Color(0xFF2A2A2D).copy(.82f), Offset(x - 1, 2.5f), Size(6f, 5f), CornerRadius(3f, 2.5f))
                        blurred(rrect(x, -3f, x + 4, 6f, 2f), PaperShade(1f, 1f, 0f, Color.Black.copy(.25f)))
                        drawRoundRect(hGrad(x, x + 4, 0f to Color(0xFF77777C), .46f to Color.White, 1f to Color(0xFF6D6D72)), Offset(x, -3f), Size(4f, 9f), CornerRadius(2f))
                    }
                } }
            }
            onDrawBehind { if (!hideChrome()) drawImage(base, Offset(-20 * density, -20 * density)) }
        })
        Spacer(contentModifier.fillMaxSize().drawWithCache {
            val number = label.all { it.isDigit() }; val px = if (number) 19f else 15f
            val t = measurer.measure(label, text.copy(fontSize = linearSp(px / fontScale), letterSpacing = (if (number) -.04f else -.05f).em, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TNUM, color = ink.on), maxLines = 1, softWrap = false)
            onDrawBehind { textMid(t, 21f, 23.5f) }
        })
    }
}
