package com.ivy.legacy.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ivy.base.legacy.Theme
import com.ivy.design.system.active
import com.ivy.design.system.divider
import com.ivy.design.system.hero
import com.ivy.design.system.heroAccent
import com.ivy.design.system.heroDots
import com.ivy.design.system.iconCircle
import com.ivy.design.system.ivyColorScheme
import com.ivy.design.system.onActive
import com.ivy.design.system.onHeroScheme
import com.ivy.design.system.partOfTotal
import com.ivy.design.system.rowValue
import com.ivy.design.system.track
import com.ivy.ui.R

/**
 * Light or dark, each shown as a small picture of the home tab in its real colors.
 * [amoledDark] makes the dark picture pure black.
 */
@Composable
fun ThemePicker(
    theme: Theme,
    amoledDark: Boolean,
    onSelect: (Theme) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selected = theme.inEffect(systemDark = isSystemInDarkTheme())
    Row(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ThemeChoice(
            label = R.string.light_mode,
            colors = remember { ivyColorScheme(dark = false, isTrueBlack = false) },
            selected = selected == Theme.LIGHT,
            onClick = { onSelect(Theme.LIGHT) },
            modifier = Modifier.weight(1f),
        )
        ThemeChoice(
            label = R.string.dark_mode,
            colors = remember(amoledDark) { ivyColorScheme(dark = true, isTrueBlack = amoledDark) },
            selected = selected == Theme.DARK,
            onClick = { onSelect(Theme.DARK) },
            modifier = Modifier.weight(1f),
        )
    }
}

/** Who never picked a theme follows the system, and sees the choice that is in effect. */
internal fun Theme.inEffect(systemDark: Boolean): Theme = when (this) {
    Theme.AUTO -> if (systemDark) Theme.DARK else Theme.LIGHT
    else -> this
}

@Composable
private fun ThemeChoice(
    label: Int,
    colors: ColorScheme,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    val edge = MaterialTheme.colorScheme.track
    Column(
        modifier = modifier
            // Around the picture and outside of it, so it is drawn before the clip
            .drawBehind {
                val width = if (selected) SelectedOutline.toPx() else 1.dp.toPx()
                val gap = if (selected) SelectedOutlineGap.toPx() else 0f
                val out = gap + width / 2
                drawRoundRect(
                    color = if (selected) primary else edge,
                    topLeft = Offset(-out, -out),
                    size = Size(size.width + 2 * out, size.width / PreviewRatio + 2 * out),
                    cornerRadius = CornerRadius(PreviewRadius.toPx() + out),
                    style = Stroke(width)
                )
            }
            .clip(RoundedCornerShape(topStart = PreviewRadius, topEnd = PreviewRadius))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .aspectRatio(PreviewRatio)
                .clip(RoundedCornerShape(PreviewRadius))
        ) {
            homePreview(colors)
        }
        Box(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .padding(top = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(label),
                style = MaterialTheme.typography.rowValue.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (selected) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                textAlign = TextAlign.Center
            )
        }
    }
}

/** The home tab as shapes, on a page that is [PageWidth] units wide. Bars stand for text. */
private fun DrawScope.homePreview(colors: ColorScheme) {
    drawRect(colors.surface)
    val unit = size.width / PageWidth
    scale(scale = unit, pivot = Offset.Zero) {
        panel(colors)
        header(colors.onHeroScheme())
        transactions(colors)
        dock(colors)
    }
}

/** The blue panel with what is spent this month and what is usual. */
private fun DrawScope.panel(colors: ColorScheme) {
    drawRoundRect(
        color = colors.hero,
        // The corners at the top are out of sight
        topLeft = Offset(0f, -PanelRadius),
        size = Size(PageWidth, PanelHeight + PanelRadius),
        cornerRadius = CornerRadius(PanelRadius)
    )
    val usual = Path().apply {
        moveTo(0f, 309f)
        cubicTo(80f, 285f, 160f, 258f, 260f, 242f)
        cubicTo(320f, 234f, 370f, 231f, PageWidth, 227f)
    }
    drawPath(
        path = usual,
        color = colors.heroDots,
        style = Stroke(
            width = 3f,
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.1f, 9f))
        )
    )
    val spent = Path().apply {
        moveTo(0f, 326f)
        cubicTo(60f, 316f, 110f, 304f, 160f, 285f)
        cubicTo(210f, 266f, 260f, 252f, 318f, 245f)
    }
    drawPath(spent, colors.heroAccent, style = Stroke(width = 5f, cap = StrokeCap.Round))
}

/** The month, the actions, the balance and the parts of it. */
private fun DrawScope.header(colors: ColorScheme) {
    bar(colors.onSurface, x = 26f, centerY = 40f, width = 72f, height = 12f)
    listOf(328f, 374f).forEach {
        drawCircle(colors.onSurface, radius = 8f, center = Offset(it, 40f), style = Stroke(3f))
    }
    bar(colors.onSurfaceVariant, x = 24f, centerY = 102f, width = 76f, height = 10f)
    bar(colors.onSurface, x = 24f, centerY = 141f, width = 250f, height = 36f)

    val room = PageWidth - 2 * 24f - PartGap * (PreviewParts.size - 1)
    var x = 24f
    PreviewParts.forEachIndexed { index, share ->
        val width = room * share
        bar(colors.partOfTotal(index), x = x, centerY = 191f, width = width, height = 12f)
        x += width + PartGap
    }
}

private fun DrawScope.transactions(colors: ColorScheme) {
    bar(colors.onSurface, x = 24f, centerY = 362f, width = 56f, height = 11f)
    val card = Path().apply {
        addRoundRect(
            RoundRect(16f, 382f, 396f, 518f, CornerRadius(24f))
        )
    }
    drawPath(card, colors.surfaceContainerLow)
    drawPath(card, colors.divider, style = Stroke(1.5f))
    clipPath(card) {
        drawRect(colors.divider, topLeft = Offset(16f, 449.5f), size = Size(380f, 1.5f))
    }
    listOf(416f to 96f, 484f to 46f).forEach { (y, nameWidth) ->
        drawCircle(colors.iconCircle, radius = 22f, center = Offset(52f, y))
        drawCircle(colors.onSurfaceVariant, radius = 7f, center = Offset(52f, y))
        bar(colors.onSurface, x = 88f, centerY = y, width = nameWidth, height = 11f)
        bar(colors.onSurface, x = 316f, centerY = y, width = 64f, height = 11f)
    }
}

private fun DrawScope.dock(colors: ColorScheme) {
    bar(colors.surfaceContainer, x = 60f, centerY = 554f, width = 224f, height = 60f)
    drawRoundRect(
        color = colors.divider,
        topLeft = Offset(60f, 524f),
        size = Size(224f, 60f),
        cornerRadius = CornerRadius(30f),
        style = Stroke(1.5f)
    )
    bar(colors.active, x = 66f, centerY = 554f, width = 84f, height = 48f)
    drawCircle(colors.onActive, radius = 9f, center = Offset(108f, 554f))
    listOf(192f, 246f).forEach {
        drawCircle(colors.onSurfaceVariant, radius = 9f, center = Offset(it, 554f))
    }
    drawCircle(colors.primary, radius = 30f, center = Offset(322f, 554f))
    bar(colors.onPrimary, x = 312f, centerY = 554f, width = 20f, height = 3f)
    drawRoundRect(
        color = colors.onPrimary,
        topLeft = Offset(320.5f, 544f),
        size = Size(3f, 20f),
        cornerRadius = CornerRadius(1.5f)
    )
}

private fun DrawScope.bar(color: Color, x: Float, centerY: Float, width: Float, height: Float) {
    drawRoundRect(
        color = color,
        topLeft = Offset(x, centerY - height / 2),
        size = Size(width, height),
        cornerRadius = CornerRadius(height / 2)
    )
}

private const val PageWidth = 412f
private const val PanelHeight = 334f
private const val PanelRadius = 32f
private const val PreviewRatio = PageWidth / 600f
private val PreviewRadius = 20.dp
private val SelectedOutline = 2.5.dp
private val SelectedOutlineGap = 3.dp
private const val PartGap = 3f

/** The shares of four accounts. */
private val PreviewParts = listOf(0.68f, 0.16f, 0.1f, 0.06f)
