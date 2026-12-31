package com.ivy.ui.kit.benda

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.paint
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.familyFor
import com.ivy.ui.kit.interLine
import kotlin.math.*

/**
 * One account as the card shows it. With [logo] the name is only read aloud; without it: [icon] and name.
 * [color], [brand] = kitCardColor(name, saved). [logo] = kitBankOf(name)?.takeIf { it.showsLogo(name) }.
 */
@Immutable
class AccountFace(
    val key: String, val name: String, val amount: String?, val color: Color,
    val brand: Boolean = false, // always white ink
    val logo: Painter? = null, val logoHeight: Dp = 0.dp, val logoAspect: Float = 1f,
    val icon: Painter? = null, val converted: String? = null, // rupiah under a foreign balance, only in Akun
    val editIcon: Painter? = null, // pencil before the balance, only in the intro
)

/** Wallet = in the wallet, Stack = Akun, Front = the first (nearest) card in Akun, Page = account page, Popup = delete dialog. */
enum class CardKind { Wallet, Stack, Front, Page, Popup }

@Immutable
class CardStat(val label: String, val amount: String, val spoken: String, val onClick: () -> Unit)

/** All card sizes. [k] = font size of the phone, [screen] = window width, [short] = window height under 850 dp. */
@Immutable
data class CardMetrics(val screen: Dp, val k: Float, val short: Boolean, val compact: Boolean = false) {
    val kb = 1 + (k - 1) * .3f
    /** Large font on a narrow screen: name, then the balance below it. */
    val stacked = screen.value / k < 276
    val k2 = if (stacked) min(k, 2f) else k
    val head = if (stacked) (18 + 40 * k2).dp else (28 + 20 * k).dp
    // wallet
    val step = if (stacked) head - 1.dp else if (short) (20 + 18 * k).dp else (26 + 20 * k).dp
    val walletHead = if (short) step + 2.dp else head
    val cardTop = if (short) 9.dp else 13.dp
    val pocketHeight = if (short) 90.dp else 118.dp
    fun walletHeight(n: Int) = step * n + if (short) 94.dp else 126.dp
    // Akun and account page
    val full = ((if (compact) 70 else 172) + 28 * k).dp
    val front = min(full, (122 + 28 * k).dp)
    val gap = if (compact) max((30 + 24 * k).dp, if (stacked) head + 4.dp else head) else if (stacked) head + 4.dp else (46 + 26 * k).dp
    fun stackHeight(n: Int) = if (n == 0) 0.dp else gap * (n - 1) + front
    fun dp(px: Float) = (px * k).dp
}

@Composable
fun rememberCardMetrics(screenWidth: Dp, screenHeight: Dp, compact: Boolean = false): CardMetrics {
    val d = LocalDensity.current
    return remember(d, screenWidth, screenHeight, compact) { CardMetrics(screenWidth, d.fontScale, screenHeight < 850.dp, compact) }
}

/** Only for colors the user picks: white when it reaches 4.5:1 on the card, else near black. Brand cards are always white. */
fun cardInk(card: Color): Color = if (1.05f / (card.luminance() + .05f) < 4.5f) Color(0xFF151516) else Color.White

@Composable
fun AccountCard(
    face: AccountFace, m: CardMetrics, kind: CardKind, dark: Boolean, font: FontFamily, modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null, stats: List<CardStat> = emptyList(), amount: AmountText = PlainAmount,
    crowded: Dp? = null, // height of the visible strip when many cards share the wallet
    interactionSource: MutableInteractionSource? = null,
) {
    val ink = remember(face.color, face.brand) { if (face.brand) Color.White else cardInk(face.color) }
    val src = interactionSource ?: remember { MutableInteractionSource() }
    val down by src.collectIsPressedAsState()
    val lift by animateFloatAsState(if (down) 1f else 0f, tween(320, easing = Ez))
    val inWallet = kind == CardKind.Wallet
    val h = when (kind) { CardKind.Wallet -> m.step + 60.dp; CardKind.Front -> m.front; CardKind.Popup -> 104.dp; else -> m.full }
    Box(
        modifier.then(if (kind == CardKind.Popup) Modifier.width(168.dp) else Modifier.fillMaxWidth()).height(h)
            .graphicsLayer { translationY = -(if (inWallet) 6 else 7).dp.toPx() * lift }
            .cardSurface(face.color, kind, dark)
            .then(if (onClick != null) Modifier.clickable(src, null, role = Role.Button, onClick = onClick) else Modifier),
    ) {
        CardHead(face, m, kind, ink, font, amount, crowded)
        if (face.converted != null && !inWallet) Box(Modifier.align(Alignment.TopEnd).padding(end = 18.dp, top = 23.dp + m.dp(16f))) {
            amount(face.converted, kitText(font, m.dp(13f), 500, ink, -.01f, tnum = true))
        }
        if (stats.isNotEmpty()) Row(
            Modifier.align(Alignment.BottomStart).padding(start = 18.dp, bottom = 16.dp),
            Arrangement.spacedBy(max(18.dp, (68 - 40 * m.k).dp)),
        ) {
            stats.forEach { s ->
                Column(Modifier.clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = s.onClick)
                    .semantics { contentDescription = s.spoken }) {
                    BasicText(s.label, style = kitText(font, min(m.dp(13.5f), m.screen * .05f), 500, ink, -.0178f), maxLines = 1)
                    amount(s.amount, kitText(font, min(19.dp * m.kb, m.screen * .06f), 600, ink, -.03f, tnum = true))
                }
            }
        }
    }
}

@Composable
private fun CardHead(face: AccountFace, m: CardMetrics, kind: CardKind, ink: Color, font: FontFamily, amount: AmountText, crowded: Dp?) {
    val popup = kind == CardKind.Popup
    val size = if (popup) 15.dp else if (m.stacked) (16 * m.k2).dp else min(m.dp(16f), m.screen * .055f)
    val lh = if (m.stacked && !popup) 1.25f else 1.3f
    val style = kitText(font, size, 600, ink, -.02f, lh)
    val name: @Composable (Modifier) -> Unit = { mod ->
        Row(mod, Arrangement.spacedBy(if (popup) 7.dp else 8.dp), Alignment.CenterVertically) {
            if (face.logo != null) {
                val f = if (m.stacked) 1.3f else if (m.screen <= 380.dp) min(m.k, 1.1f) else m.k
                val s = if (m.stacked && m.screen <= 380.dp) 1.1f else f
                Tinted(face.logo, ink, Modifier.size(face.logoHeight * face.logoAspect * s, face.logoHeight * s).semantics { contentDescription = face.name })
            } else {
                if (face.icon != null) Tinted(face.icon, ink, Modifier.size(if (popup) 20.dp else size * 1.36f))
                BasicText(face.name, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    val pad = Modifier.fillMaxWidth().padding(horizontal = if (popup) 15.dp else 18.dp)
        .height(if (popup) 46.dp else if (crowded != null) crowded else if (kind == CardKind.Wallet) m.walletHead else m.head)
    val balance: @Composable (String) -> Unit = { text ->
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
            if (face.editIcon != null) Tinted(face.editIcon, ink.copy(alpha = .8f), Modifier.size(16.dp))
            amount(text, style.copy(fontFeatureSettings = TNUM))
        }
    }
    if (m.stacked && !popup) Column(pad, Arrangement.Center) {
        name(Modifier)
        if (face.amount != null) balance(face.amount)
    } else Row(pad, verticalAlignment = Alignment.CenterVertically) {
        name(Modifier.weight(1f))
        if (face.amount != null) { Spacer(Modifier.width(12.dp)); balance(face.amount) }
    }
}

/** Cards of Akun: each one [CardMetrics.gap] lower, the largest account in front. [cards] back to front. */
@Composable
fun AccountStack(
    cards: List<AccountFace>, m: CardMetrics, dark: Boolean, font: FontFamily, onCard: (AccountFace) -> Unit, modifier: Modifier = Modifier,
    amount: AmountText = PlainAmount, cardModifier: @Composable (AccountFace) -> Modifier = { Modifier },
) = Box(modifier.fillMaxWidth().height(m.stackHeight(cards.size))) {
    cards.forEachIndexed { i, f ->
        key(f.key) {
            AccountCard(f, m, if (i == cards.lastIndex) CardKind.Front else CardKind.Stack, dark, font,
                Modifier.offset(y = m.gap * i).then(cardModifier(f)), { onCard(f) }, amount = amount)
        }
    }
}

private fun Modifier.cardSurface(color: Color, kind: CardKind, dark: Boolean) = drawWithCache {
    val u = density
    val wallet = kind == CardKind.Wallet || kind == CardKind.Popup
    val r = when (kind) { CardKind.Wallet -> 15 * u; CardKind.Popup -> 16 * u; else -> 20 * u }
    fun card(inset: Float) = Path().apply { addRoundRect(RoundRect(inset, inset, size.width - inset, size.height - inset, CornerRadius((r - inset).coerceAtLeast(0f)))) }
    val body = card(0f)
    val black = Color.Black
    val shade = if (wallet) shadowImage(size, 20 * u, listOf(Shade(body, 0f, -3 * u, 5 * u, black.copy(.2f))))
    else shadowImage(size, 44 * u, listOf(
        Shade(card(18 * u), 0f, 20 * u, 15 * u, if (dark) black else Color(20, 20, 24, 92)),
        Shade(card(6 * u), 0f, -7 * u, 7 * u, black.copy(if (dark) .4f else .2f)),
    ))
    val glare = if (wallet) Brush.verticalGradient(listOf(Color.White.copy(.12f), Color.White.copy(0f)), 0f, size.height * .4f) else {
        // css linear-gradient(168deg)
        val a = 168 * PI.toFloat() / 180
        val v = Offset(sin(a), -cos(a)) * ((abs(size.width * sin(a)) + abs(size.height * cos(a))) / 2)
        val c = Offset(size.width / 2, size.height / 2)
        Brush.linearGradient(0f to Color.White.copy(.05f), .42f to Color.White.copy(0f), .42001f to black.copy(0f), 1f to black.copy(.07f), start = c - v, end = c + v)
    }
    val light = topLight(body, u)
    val grain = if (wallet) null else grain(u)
    val grainTint = ColorFilter.tint(softLit(color))
    val near = if (wallet) 0f else if (dark) .2f else .07f
    onDrawBehind {
        shade.draw(this)
        // css "0 -1px 1px": too thin for the shared blur, two steps are the same to the eye
        if (near > 0) for (i in 0..1) drawRoundRect(black.copy(near * .5f), Offset(0f, -(.7f + .9f * i) * u), Size(size.width, r * 3), CornerRadius(r))
        drawPath(body, color)
        drawPath(body, glare)
        drawRoundRect(black.copy(if (wallet) .12f else .14f), Offset(u / 4, u / 4), Size(size.width - u / 2, size.height - u / 2), CornerRadius(r - u / 4), Stroke(u / 2))
        drawPath(light, Color.White.copy(if (wallet) .35f else if (dark) .34f else .38f))
        if (grain != null) drawPath(body, grain, alpha = .34f, colorFilter = grainTint)
    }
}

// ---------------------------------------------------------------- small shared pieces

internal const val TNUM = "calt, tnum"

@Composable
internal fun kitText(font: FontFamily, size: Dp, weight: Int, color: Color, spacing: Float, line: Float = 1.3f, tnum: Boolean = false): TextStyle =
    with(LocalDensity.current) {
        TextStyle(
            color = color, fontSize = size.toSp(), fontWeight = FontWeight(weight), fontFamily = if (font == Kit.type.font) familyFor(size.value) else font, letterSpacing = spacing.em,
            lineHeight = line.em, fontFeatureSettings = if (tnum) TNUM else "calt",
            lineHeightStyle = interLine(size.value, line, density),
            textMotion = TextMotion.Animated, // unrounded glyph advances, like the pictures
        )
    }

/** A one-colour picture (icon or logo). */
@Composable
internal fun Tinted(p: Painter, color: Color, modifier: Modifier) =
    Box(modifier.paint(p, contentScale = ContentScale.FillBounds, colorFilter = ColorFilter.tint(color)))
