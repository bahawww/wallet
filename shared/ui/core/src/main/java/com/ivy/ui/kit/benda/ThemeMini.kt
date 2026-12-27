package com.ivy.ui.kit.benda

import androidx.compose.animation.core.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.*

/** The two small phones in Setting. [screen] draws Beranda (still, no blur, no top gestures) in the given theme. */
@Composable
fun ThemeMinis(
    dark: Boolean, lightLabel: String, darkLabel: String, font: FontFamily, k: Float,
    onPick: (dark: Boolean) -> Unit, modifier: Modifier = Modifier, screen: @Composable (dark: Boolean) -> Unit,
) = Row(modifier.fillMaxWidth().padding(top = 18.dp, bottom = 14.dp).selectableGroup(), Arrangement.spacedBy(36.dp, Alignment.CenterHorizontally)) {
    for (d in listOf(false, true)) ThemeMini(
        dark, d == dark, if (d) darkLabel else lightLabel, font, k, { onPick(d) },
        Modifier.weight(1f, fill = false).widthIn(max = 146.dp),
    ) { screen(d) }
}

/** One phone. [dark] = theme of the page it stands on, not of the picture. */
@Composable
fun ThemeMini(
    dark: Boolean, selected: Boolean, label: String, font: FontFamily, k: Float, onClick: () -> Unit,
    modifier: Modifier = Modifier, content: @Composable () -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    val down by src.collectIsPressedAsState()
    val press by animateFloatAsState(if (down) .98f else 1f, tween(240, easing = CubicBezierEasing(.23f, 1f, .32f, 1f)))
    val ring by animateFloatAsState(if (selected) 1f else 0f, tween(200))
    val on = if (dark) Color(0xFFF4F4F5) else Color(0xFF111112)
    val on2 = if (dark) Color(0xFFA0A0A7) else Color(0xFF68686E)
    Column(modifier.selectable(selected, src, null, role = Role.RadioButton, onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().aspectRatio(412f / 892).graphicsLayer { scaleX = press; scaleY = press }.miniFrame(dark, on) { ring }) {
            BoxWithConstraints(Modifier.fillMaxSize().clearAndSetSemantics { }.graphicsLayer {
                shape = MiniShape; clip = true
                compositingStrategy = CompositingStrategy.Offscreen // one picture: pressing and scrolling do not redraw Beranda
            }) {
                val z = maxWidth / 412.dp
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density * z, 1f)) {
                    Box(Modifier.requiredSize(412.dp, 892.dp).clipToBounds()) { content() }
                }
            }
        }
        BasicText(label, Modifier.padding(top = 20.dp, bottom = 8.dp), kitText(font, (15 * k).dp, if (selected) 600 else 500, if (selected) on else on2, -.015f))
    }
}

/** Corner 46 dp of a 412 dp wide phone, scaled with it. */
private val MiniShape = object : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) =
        Outline.Rounded(RoundRect(Rect(Offset.Zero, size), CornerRadius(size.width * .112f)))
}

private fun Modifier.miniFrame(dark: Boolean, on: Color, ring: () -> Float) = drawWithCache {
    val u = density
    val r = size.width * .112f
    val shade = if (dark) null else shadowImage(size, 60 * u, listOf(Shade(Path().apply {
        addRoundRect(RoundRect(8 * u, 8 * u, size.width - 8 * u, size.height - 8 * u, CornerRadius(r - 8 * u)))
    }, 0f, 18 * u, 15 * u, Color(20, 20, 24, 66))))
    val edge = if (dark) Color.White.copy(.18f) else Color(21, 23, 25, 31)
    fun around(o: Float) = Rect(-o, -o, size.width + o, size.height + o)
    val e = around(.5f * u); val c = around(5.25f * u)
    onDrawBehind {
        shade?.draw(this)
        drawRoundRect(edge, e.topLeft, e.size, CornerRadius(r + .5f * u), Stroke(u))
        drawRoundRect(on, c.topLeft, c.size, CornerRadius(20.75f * u), Stroke(2.5f * u), alpha = ring())
    }
}
