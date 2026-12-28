package com.ivy.transaction

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.paint
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight // kit-ok: for sizes made with Kit.type.style
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitShadow
import com.ivy.ui.kit.benda.AccountFace
import com.ivy.ui.kit.benda.CardMetrics
import com.ivy.ui.kit.benda.cardInk
import com.ivy.ui.kit.benda.rememberCardMetrics
import com.ivy.ui.kit.css
import com.ivy.ui.kit.kitDrops
import com.ivy.ui.kit.kitInners

private val CardShape = RoundedCornerShape(15.dp)
private val ShadowInk = Color(0xFF141418) // kit-ok: shadow of the card, transaksi-baru.md
private val CardShadow = KitShadow(
    drops = listOf(css(1, 2, 0, ShadowInk, .12f), css(8, 16, -6, ShadowInk, .24f)),
    inners = listOf(
        css(1, 0, 0, Color.White, .35f), // kit-ok: light on the card
        Shadow(radius = 0.dp, color = Color.Black.copy(alpha = .12f), spread = .5.dp), // kit-ok: its edge
    ),
)

private const val PressedCard = .98f
private const val Glare = .12f
private const val GlareEnd = .4f
private const val LeadAlpha = .82f
private const val IconPerText = 1.36f
private val Arrow = 18.dp
private val Side = 18.dp
private val ShortSide = 15.dp
private val ArrowSide = 14.dp
private val ShortArrowSide = 11.dp

// 11 from ink to ink: the word has its own side space
private val LeadGap = 9.dp
private val NarrowScreen = 380.dp
private const val StackedLogo = 1.3f
private const val SmallLogo = 1.1f
private const val SelectedRadius = 20
private const val SelectedGap = 3
private val SelectedLine = 2.dp

@Composable
internal fun rememberEntryCardMetrics(): CardMetrics {
    val size = Kit.window.size
    return rememberCardMetrics(size.width, size.height)
}

/** The height of the card on the form: 28 + 20k, or that of the name above the balance. */
internal val CardMetrics.entryHeight: Dp get() = if (stacked) head else (28 + 20 * k).dp

/** How the card of an account is read and what it shows besides the account. */
internal data class CardLook(
    /** "Dari" or "Ke" in front of the name. */
    val lead: String?,
    val height: Dp,
    /** Opens a sheet: an arrow down. */
    val opens: Boolean,
    val isSelected: Boolean,
    val description: String,
)

/** One account in one line, in its own colors. A large font on a narrow screen: the balance below. */
@Composable
internal fun EntryAccountCard(
    face: AccountFace,
    look: CardLook,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val m = rememberEntryCardMetrics()
    val ink = if (face.brand) Color.White else cardInk(face.color) // kit-ok: ink of a brand card
    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    val isShort = Kit.window.pendek
    val gap = if (isShort) 6.dp else 8.dp
    // 18 on both sides in the sheet, where no arrow stands at the right
    val start = if (isShort) ShortSide else Side
    val end = when {
        !look.opens -> Side
        isShort -> ShortArrowSide
        else -> ArrowSide
    }
    val selection = Kit.colors.on
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(look.height)
            .graphicsLayer {
                val scale = if (isPressed) PressedCard else 1f
                scaleX = scale
                scaleY = scale
            }
            .drawBehind { if (look.isSelected) selectionLine(selection) }
            .kitDrops(CardShadow, CardShape)
            .background(face.color, CardShape)
            .background(
                Brush.verticalGradient(
                    0f to Color.White.copy(alpha = Glare), // kit-ok: glare of the card
                    GlareEnd to Color.White.copy(alpha = 0f), // kit-ok: glare of the card
                ),
                CardShape
            )
            .kitInners(CardShadow, CardShape)
            .clickable(interaction, indication = null, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = look.description
                role = Role.Button
                if (look.isSelected) selected = true
                onClick {
                    onClick()
                    true
                }
            }
            .padding(start = start, end = end),
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val style = balanceStyle(m).copy(color = ink)
        if (look.lead != null) {
            BasicText(
                text = look.lead,
                modifier = Modifier.padding(end = LeadGap - gap),
                style = leadStyle().copy(color = ink.copy(alpha = LeadAlpha))
            )
        }
        if (m.stacked) {
            Column(Modifier.weight(1f)) {
                CardName(face, m, ink)
                face.amount?.let { BasicText(it, style = style, maxLines = 1) }
            }
        } else {
            CardName(face, m, ink, Modifier.weight(1f))
            face.amount?.let { BasicText(it, style = style, maxLines = 1) }
        }
        if (look.opens) {
            Box(Modifier.size(Arrow).tinted(painterResource(R.drawable.kit_down), ink))
        }
    }
}

/** The logo of a bank stands for its name. */
@Composable
private fun CardName(face: AccountFace, m: CardMetrics, ink: Color, modifier: Modifier = Modifier) {
    val logo = face.logo
    if (logo != null) {
        val isNarrow = m.screen <= NarrowScreen
        val scale = when {
            m.stacked -> if (isNarrow) SmallLogo else StackedLogo
            isNarrow -> minOf(m.k, SmallLogo)
            else -> m.k
        }
        Box(modifier) {
            Box(
                Modifier
                    .size(face.logoHeight * face.logoAspect * scale, face.logoHeight * scale)
                    .tinted(logo, ink)
            )
        }
    } else {
        Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // As large as the balance
            val style = balanceStyle(m).copy(color = ink)
            face.icon?.let { icon ->
                val size = with(LocalDensity.current) { style.fontSize.toDp() } * IconPerText
                Box(Modifier.size(size).tinted(icon, ink))
            }
            BasicText(face.name, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun Modifier.tinted(painter: Painter, color: Color): Modifier =
    paint(painter, contentScale = ContentScale.FillBounds, colorFilter = ColorFilter.tint(color))

@Composable
private fun balanceStyle(m: CardMetrics): TextStyle = Kit.type.style(
    size = 16,
    scale = m.k2,
    lineHeight = 1.3f, // kit-ok: size of transaksi-baru.md
    weight = FontWeight.SemiBold, // kit-ok: balance of transaksi-baru.md
    spacing = -.02f,
    cap = if (m.stacked) 0f else .048f,
    tabular = true
)

@Composable
private fun leadStyle(): TextStyle = Kit.type.style(
    size = 16,
    scale = Kit.type.k,
    lineHeight = 1.3f, // kit-ok: size of transaksi-baru.md
    weight = FontWeight.Medium, // kit-ok: "Dari" of transaksi-baru.md
    spacing = -.015f,
    cap = .048f
)

private fun DrawScope.selectionLine(color: Color) {
    val line = SelectedLine.toPx()
    val out = SelectedGap.dp.toPx() + line / 2
    drawRoundRect(
        color = color,
        topLeft = Offset(-out, -out),
        size = Size(size.width + 2 * out, size.height + 2 * out),
        cornerRadius = CornerRadius(SelectedRadius.dp.toPx()),
        style = Stroke(line)
    )
}

/** The place of an account that does not exist yet. */
@Composable
internal fun NewAccountCard(
    height: Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = Kit.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .drawBehind {
                val line = 1.5.dp.toPx()
                val dash = 4.dp.toPx()
                drawRoundRect(
                    color = colors.on4,
                    topLeft = Offset(line / 2, line / 2),
                    size = Size(size.width - line, size.height - line),
                    cornerRadius = CornerRadius(15.dp.toPx()),
                    style = Stroke(line, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash)))
                )
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(R.drawable.kit_plus),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            colorFilter = ColorFilter.tint(colors.on)
        )
        Spacer(Modifier.width(8.dp))
        BasicText(
            text = stringResource(R.string.k3_common_new_account),
            style = Kit.type.button.copy(color = colors.on)
        )
    }
}
