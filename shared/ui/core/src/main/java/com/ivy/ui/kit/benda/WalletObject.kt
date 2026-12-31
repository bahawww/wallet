package com.ivy.ui.kit.benda

import androidx.compose.animation.core.CubicBezierEasing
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
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import com.ivy.ui.kit.frame.LocalKitPane
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlin.math.*
import kotlin.random.Random

/** Text in the front pocket. With only one [onClick] the whole pocket is one button. */
@Immutable
class PocketText(val label: String, val amount: String, val onClick: (() -> Unit)? = null)

/** Draws an amount. Pass HideAmounts here so hidden balances keep their layout. */
typealias AmountText = @Composable (text: String, style: TextStyle) -> Unit

val PlainAmount: AmountText = { t, s -> BasicText(t, style = s, maxLines = 1, softWrap = false) }

/**
 * Black wallet with cards. [cards] back to front (largest account last, see walletCards).
 * [pocketOut] 0 = in place, 1 = pocket has dropped 150 dp and faded (transition to and from Akun).
 * [cardModifier] is where SharedFly attaches (key "cd-<key>").
 * [slots] > 0 (intro): the height stays that of so many cards, also when empty. [cards] holds every candidate,
 * those not [shown] wait above the wallet; more cards than slots share the height. Moves by itself.
 */
@Composable
fun WalletObject(
    cards: List<AccountFace>, left: PocketText?, right: PocketText?, m: CardMetrics, dark: Boolean, font: FontFamily,
    onCard: ((AccountFace) -> Unit)?, modifier: Modifier = Modifier,
    addLabel: String? = null, addIcon: Painter? = null, onAdd: () -> Unit = {},
    amount: AmountText = PlainAmount, pocketOut: () -> Float = { 0f }, cardModifier: @Composable (AccountFace) -> Modifier = { Modifier },
    slots: Int = 0, shown: (AccountFace) -> Boolean = { true },
) {
    val n = if (slots > 0) slots else cards.size + if (addLabel != null) 1 else 0
    val inside = if (slots > 0) cards.filter(shown) else cards
    val frontFace = if (slots == 0) cards.lastOrNull() else null
    val frontAt = if (frontFace != null) inside.indexOf(frontFace) else -1
    val frontClick: (() -> Unit)? =
        if (frontFace != null && onCard != null && frontAt >= 0) ({ onCard(frontFace) }) else null
    val frontInteraction = remember(frontFace?.key) { MutableInteractionSource() }
    Box(modifier.fillMaxWidth().height(m.walletHeight(n)).walletBack(dark, m.short)) {
        if (addLabel != null) AddSlot(addLabel, addIcon, m, font, onAdd)
        cards.forEachIndexed { j, face ->
            key(face.key) {
                val at = inside.indexOf(face)
                val isFront = slots == 0 && j == cards.lastIndex
                val place = if (slots > 0) Modifier.introSlot(at, inside.size, slots, m) else Modifier.offset(y = m.cardTop + m.step * (j + n - cards.size))
                AccountCard(
                    face, m, CardKind.Wallet, dark, font, amount = amount,
                    onClick = if (onCard != null && at >= 0) ({ onCard(face) }) else null,
                    crowded = if (inside.size > slots && slots > 0) m.step * slots / inside.size + 4.dp else null,
                    modifier = Modifier.padding(horizontal = 9.dp).then(place).then(cardModifier(face)),
                    interactionSource = if (isFront) frontInteraction else null,
                )
            }
        }
        Pocket(
            left = left,
            right = right,
            m = m,
            dark = dark,
            font = font,
            amount = amount,
            frontClick = frontClick,
            frontInteraction = frontInteraction,
            modifier = Modifier.align(Alignment.BottomCenter).graphicsLayer { translationY = 150.dp.toPx() * pocketOut(); alpha = 1f - pocketOut() },
        )
    }
}

@Composable
private fun Modifier.introSlot(at: Int, count: Int, slots: Int, m: CardMetrics): Modifier {
    val all = max(slots, count)
    val y by animateFloatAsState(if (at < 0) -170f else m.step.value * (all - count + at) * slots / all, tween(450, easing = Ez))
    val a by animateFloatAsState(if (at < 0) 0f else 1f, if (at < 0) tween(200, 160) else tween(160))
    return offset(y = m.cardTop).graphicsLayer { translationY = y.dp.toPx(); alpha = a }
        .then(if (at < 0) Modifier.clearAndSetSemantics {} else Modifier)
}

@Composable
private fun AddSlot(label: String, icon: Painter?, m: CardMetrics, font: FontFamily, onAdd: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val down by src.collectIsPressedAsState()
    val ink = Color(0xFFD9D9DE)
    Row(
        Modifier.padding(horizontal = 9.dp).offset(y = m.cardTop).fillMaxWidth().height(m.step + 60.dp)
            .clickable(src, null, role = Role.Button, onClick = onAdd)
            .drawWithCache {
                val s = 1.dp.toPx()
                val st = Stroke(s, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3 * s, 2 * s)))
                onDrawBehind {
                    if (down) drawRoundRect(Color.White.copy(.08f), cornerRadius = CornerRadius(15.dp.toPx()))
                    drawRoundRect(Color.White.copy(.34f), Offset(s / 2, s / 2), Size(size.width - s, size.height - s), CornerRadius(15.dp.toPx() - s / 2), st)
                }
            }.padding(bottom = if (m.short) 60.dp else 58.dp),
        Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
    ) {
        if (icon != null) Tinted(icon, ink, Modifier.size(20.dp))
        BasicText(label, style = kitText(font, m.dp(16f), 600, ink, -.015f))
    }
}

private val PocketEdgePad = 24.dp
private val PocketMarginX = 12.dp
private val PocketMarginY = 6.dp
private val PocketMinHeight = 48.dp

@Composable
private fun Pocket(
    left: PocketText?,
    right: PocketText?,
    m: CardMetrics,
    dark: Boolean,
    font: FontFamily,
    amount: AmountText,
    frontClick: (() -> Unit)?,
    frontInteraction: MutableInteractionSource,
    modifier: Modifier,
) {
    val two = left?.onClick != null && right?.onClick != null
    val whole = if (two) null else left?.onClick ?: right?.onClick
    val wholeSrc = remember { MutableInteractionSource() }
    val leftSrc = remember { MutableInteractionSource() }
    val rightSrc = remember { MutableInteractionSource() }
    val leftClick = if (two) left?.onClick else whole
    val rightClick = if (two) right?.onClick else whole
    val leftInteraction = if (two) leftSrc else wholeSrc
    val rightInteraction = if (two) rightSrc else wholeSrc
    val floor = pocketFloor(m.short)

    Box(modifier.fillMaxWidth().height(m.pocketHeight).walletPocket(dark, m.short)) {
        Layout(
            content = {
                // Visual text sits inside its own clickable button so TalkBack keeps merged name, role, and tight bounds
                PocketButton(
                    text = left,
                    at = Alignment.BottomStart,
                    click = leftClick,
                    interaction = leftInteraction,
                    m = m,
                    font = font,
                    amount = amount,
                )
                PocketButton(
                    text = right,
                    at = Alignment.BottomEnd,
                    click = rightClick,
                    interaction = rightInteraction,
                    m = m,
                    font = font,
                    amount = amount,
                )
                // Upper pocket + notch belong to the front card (hidden from TalkBack so no duplicate node)
                Box(
                    if (frontClick != null) {
                        Modifier
                            .clearAndSetSemantics {}
                            .clickable(frontInteraction, null, onClick = frontClick)
                    } else {
                        Modifier
                    }
                )
            },
            modifier = Modifier.fillMaxSize(),
        ) { measurables, constraints ->
            val width = constraints.maxWidth
            val height = constraints.maxHeight
            val edgePx = PocketEdgePad.roundToPx()
            val floorPx = floor.roundToPx()
            val marginXPx = PocketMarginX.roundToPx()
            val marginYPx = PocketMarginY.roundToPx()
            val minHeightPx = PocketMinHeight.roundToPx()
            val halfMaxW = ((width / 2) - edgePx * 2).coerceAtLeast(0)
            val fullMaxW = (width - edgePx * 2).coerceAtLeast(0)
            val sideMaxW = if (left != null && right != null) halfMaxW else fullMaxW
            val textConstraints = Constraints(
                maxWidth = (sideMaxW + marginXPx * 2).coerceAtMost(width),
                maxHeight = height,
            )

            val leftP = measurables[0].measure(textConstraints)
            val rightP = measurables[1].measure(textConstraints)
            val leftTextW = (leftP.width - marginXPx * 2).coerceAtLeast(0)
            val leftTextH = (leftP.height - marginYPx * 2).coerceAtLeast(0)
            val rightTextW = (rightP.width - marginXPx * 2).coerceAtLeast(0)
            val rightTextH = (rightP.height - marginYPx * 2).coerceAtLeast(0)
            val zones = computePocketHitZones(
                pocketWidthPx = width,
                pocketHeightPx = height,
                edgePadPx = edgePx,
                floorPx = floorPx,
                marginXPx = marginXPx,
                marginYPx = marginYPx,
                minHeightPx = minHeightPx,
                leftContent = if (left != null) IntSize(leftTextW, leftTextH) else null,
                rightContent = if (right != null) IntSize(rightTextW, rightTextH) else null,
            )
            val frontHitP = measurables[2].measure(Constraints.fixed(width, zones.frontBottomPx))

            layout(width, height) {
                zones.leftRect?.let { leftP.placeRelative(it.left, it.bottom - leftP.height) }
                zones.rightRect?.let { rightP.placeRelative(it.right - rightP.width, it.bottom - rightP.height) }
                if (zones.frontBottomPx > 0) frontHitP.placeRelative(0, 0)
            }
        }
    }
}

@Composable
private fun PocketButton(
    text: PocketText?,
    at: Alignment,
    click: (() -> Unit)?,
    interaction: MutableInteractionSource,
    m: CardMetrics,
    font: FontFamily,
    amount: AmountText,
) {
    if (text == null) {
        Box(Modifier)
        return
    }
    val down by interaction.collectIsPressedAsState()
    val a by animateFloatAsState(if (down) .6f else 1f, tween(200))
    val isEnd = at == Alignment.BottomEnd
    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = PocketMinHeight)
            .then(
                if (click != null) {
                    Modifier.clickable(interaction, null, role = Role.Button, onClick = click)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = PocketMarginX, vertical = PocketMarginY),
        contentAlignment = if (isEnd) Alignment.BottomEnd else Alignment.BottomStart,
    ) {
        Column(
            Modifier.graphicsLayer { alpha = a },
            horizontalAlignment = if (isEnd) Alignment.End else Alignment.Start,
        ) {
            val lh = if (m.short) 1.2f else 1.3f
            BasicText(
                text.label,
                style = kitText(font, min(m.dp(13.5f), m.screen * .05f), 500, Color(0xFFA9A9B0), -.0178f, lh),
                maxLines = 1,
                softWrap = false,
            )
            // The space after the last letter is negative and counts for the width, as in the design
            val last = if (isEnd) 19.dp * m.kb * .03f else 0.dp
            Box(Modifier.offset(x = last)) {
                amount(text.amount, kitText(font, 19.dp * m.kb, 600, Color.White, -.03f, lh, tnum = true))
            }
        }
    }
}

/** Pocket text on a pane sits this far lower than the phone, as the tablet pictures show. */
private val PanePocketDrop = 3.dp

@Composable
private fun pocketFloor(short: Boolean): Dp {
    val floor = if (short) 15.dp else 20.dp
    return if (LocalKitPane.current == null) floor else floor - PanePocketDrop
}

// ---------------------------------------------------------------- drawing, each picture is made once per size and theme

/** Leather tones: --w1 --w2 --w3 --stitch. */
internal class Leather(dark: Boolean) {
    val a = if (dark) Color(0xFF3A3A3E) else Color(0xFF2B2B2E)
    val b = if (dark) Color(0xFF232326) else Color(0xFF141415)
    val c = if (dark) Color(0xFF1A1A1C) else Color(0xFF0B0B0C)
    val stitch = Color.White.copy(if (dark) .22f else .2f)
}

private const val FILL = "M0 14Q0 0 14 0H138C149 0 149 20 186 20S223 0 234 0H358Q372 0 372 14V86Q372 118 340 118H32Q0 118 0 86Z"
private const val EDGE = "M.5 15Q.5 .5 14 .5H138C149 .5 149 20.5 186 20.5S223 .5 234 .5H358Q371.5 .5 371.5 15"
private const val SEAM = "M8 16Q8 8 16 8H134C146 8 147 28 186 28S226 8 238 8H356Q364 8 364 16V84Q364 110 338 110H34Q8 110 8 84Z"
private const val FILL_S = "M0 14Q0 0 14 0H138C149 0 149 17 186 17S223 0 234 0H358Q372 0 372 14V62Q372 90 344 90H28Q0 90 0 62Z"
private const val EDGE_S = "M.5 15Q.5 .5 14 .5H138C149 .5 149 17.5 186 17.5S223 .5 234 .5H358Q371.5 .5 371.5 15"
private const val SEAM_S = "M7 15Q7 7 15 7H134C146 7 147 24 186 24S226 7 238 7H357Q365 7 365 15V62Q365 83 344 83H28Q7 83 7 62Z"

/** Path data to px. x and y scale apart, like the mockup: a wider wallet stretches the notch, stroke widths stay. */
internal fun svgPath(d: String, sx: Float, sy: Float): Path =
    PathParser().parsePathString(d).toPath().apply { transform(Matrix().apply { scale(sx, sy) }) }

private fun Modifier.walletBack(dark: Boolean, short: Boolean) = drawWithCache {
    val u = density
    val box = RoundRect(0f, 0f, size.width, size.height - 40 * u, CornerRadius(22 * u), CornerRadius(22 * u), CornerRadius(30 * u), CornerRadius(30 * u))
    val body = Path().apply { addRoundRect(box) }
    val pocketH = if (short) 90 * u else 118 * u
    // The shadow belongs to the whole outline (back and pocket together). On pure black it cannot be seen, so dark skips it.
    val shade = if (dark) null else shadowImage(size, 66 * u, listOf(Shade(union(body, Path().apply {
        addPath(svgPath(if (short) FILL_S else FILL, size.width / 372f, u), Offset(0f, size.height - pocketH))
    }), 0f, 18 * u, 22 * u, Color(20, 20, 24, 51))))
    val light = topLight(body, u)
    val fill = Brush.verticalGradient(listOf(Color(0xFF2A2A2D), Color(0xFF0C0C0D)), 0f, 60 * u)
    onDrawBehind {
        shade?.draw(this)
        if (dark) drawPath(body, Color.White.copy(.12f), style = Stroke(2 * u))
        drawPath(body, fill)
        drawPath(light, Color.White.copy(if (dark) .28f else .2f))
    }
}

private fun Modifier.walletPocket(dark: Boolean, short: Boolean) = drawWithCache {
    val sx = size.width / 372f
    fun p(d: String) = svgPath(d, sx, density)
    val img = pocketImage(
        dark, p(if (short) FILL_S else FILL), p(if (short) EDGE_S else EDGE), p(if (short) SEAM_S else SEAM),
        1.2.dp.toPx(), floatArrayOf(5.dp.toPx(), 3.4.dp.toPx()), 0f, 0f,
    )
    onDrawBehind { drawImage(img) }
}

/** The leather front: gradient, light edge, seam, grain. Also used by WalletIconBlack. [top] = where the leather starts. */
internal fun CacheDrawScope.pocketImage(
    dark: Boolean, fill: Path, edge: Path, seam: Path, seamWidth: Float, dash: FloatArray, top: Float, inset: Float,
): ImageBitmap = picture(size) {
    val u = density
    val c = Leather(dark)
    // the svg gradient spans the box of the path
    val box = fill.getBounds()
    drawPath(fill, Brush.verticalGradient(0f to c.a, .5f to c.b, 1f to c.c, startY = box.top, endY = box.bottom))
    drawPath(edge, Color.White.copy(.24f), style = Stroke(u))
    drawPath(seam, c.stitch, style = Stroke(seamWidth, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(dash)))
    clipPath(fill) {
        val area = Rect(inset, top, size.width - inset, size.height)
        drawContext.canvas.saveLayer(area, Paint())
        translate(area.left, area.top) { drawRect(grain(u), size = area.size, alpha = .5f) }
        val tint = Array(13) { i -> val t = i / 12f; t to softLit(if (t < .5f) lerp(c.a, c.b, t * 2) else lerp(c.b, c.c, t * 2 - 1)) }
        drawRect(Brush.verticalGradient(*tint, startY = box.top, endY = box.bottom), blendMode = BlendMode.SrcIn)
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black), area.top + 20 * u, area.top + 34 * u), blendMode = BlendMode.DstIn)
        drawContext.canvas.restore()
    }
}

internal fun union(a: Path, b: Path) = Path().apply { op(a, b, PathOperation.Union) }

/** 1 dp of light along the top edge: the shape minus itself moved down 1 dp (css "inset 0 1px 0"). */
internal fun topLight(shape: Path, u: Float) = Path().apply { op(shape, Path().apply { addPath(shape, Offset(0f, u)) }, PathOperation.Difference) }

/** White at full strength in "soft light" over [c]. Painting this colour normally gives the same pixels on every API. */
internal fun softLit(c: Color): Color {
    fun f(x: Float) = if (x > .25f) sqrt(x) else ((16 * x - 12) * x + 4) * x
    return Color(f(c.red), f(c.green), f(c.blue))
}

/** Leather and card grain: a repeating 80 dp tile, 160 cells wide. Tint it with softLit(base). */
internal fun grain(u: Float): Brush {
    val px = (80 * u).roundToInt()
    grains[px]?.let { return it }
    val n = 160
    val r = Random(7)
    val z = FloatArray(n * n) { (r.nextFloat() + r.nextFloat() + r.nextFloat() - 1.5f) / .5f }
    val levels = Array(12) { ArrayList<Offset>() }
    for (y in 0 until n) for (x in 0 until n) {
        fun at(a: Int, b: Int) = z[(b + n) % n * n + (a + n) % n]
        val v = .175f + .19f * (at(x, y) + .08f * (at(x - 1, y) + at(x + 1, y) + at(x, y - 1) + at(x, y + 1)))
        val l = (v / .7f * 12).toInt()
        if (v > .03f) levels[l.coerceIn(0, 11)] += Offset(x + .5f, y + .5f)
    }
    val raw = ImageBitmap(n, n)
    val c = Canvas(raw)
    val p = Paint().apply { strokeWidth = 1f; isAntiAlias = false; strokeCap = StrokeCap.Square }
    levels.forEachIndexed { i, pts -> p.color = Color.White.copy((i + .5f) / 12 * .7f); c.drawPoints(PointMode.Points, pts, p) }
    val tile = ImageBitmap(px, px)
    Canvas(tile).drawImageRect(raw, dstSize = IntSize(px, px), paint = Paint().apply { filterQuality = FilterQuality.Low })
    return ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated)).also { grains[px] = it }
}
private val grains = java.util.concurrent.ConcurrentHashMap<Int, Brush>()

/** Makes the grain tile (tens of ms on a slow phone). Call once at app start on Dispatchers.Default. */
fun preloadGrain(density: Float) { grain(density) }

/** Draws once into a bitmap. */
internal fun CacheDrawScope.picture(size: Size, block: DrawScope.() -> Unit): ImageBitmap {
    val img = ImageBitmap(ceil(size.width).toInt().coerceAtLeast(1), ceil(size.height).toInt().coerceAtLeast(1))
    CanvasDrawScope().draw(Density(density, fontScale), LayoutDirection.Ltr, Canvas(img), size, block)
    return img
}

internal class Shade(val path: Path, val dx: Float, val dy: Float, val sigma: Float, val color: Color)
internal class ShadeImage(private val img: ImageBitmap, private val pad: Float, private val q: Float) {
    fun draw(s: DrawScope) = s.withTransform({ translate(-pad, -pad); scale(1 / q, 1 / q, Offset.Zero) }) { drawImage(img, filterQuality = FilterQuality.Low) }
}

/** Blurred shadows in a small bitmap (about 3 px of blur is enough), stretched when drawn. css box-shadow: sigma = blur / 2. */
internal fun CacheDrawScope.shadowImage(size: Size, pad: Float, shades: List<Shade>): ShadeImage {
    val q = min(1f, 3f / shades.minOf { it.sigma })
    val img = ImageBitmap(ceil((size.width + 2 * pad) * q).toInt(), ceil((size.height + 2 * pad) * q).toInt())
    val c = Canvas(img)
    c.scale(q, q); c.translate(pad, pad)
    shades.forEach { s ->
        c.save(); c.translate(s.dx, s.dy)
        c.drawPath(s.path, Paint().apply { color = s.color; blurMask(s.sigma) })
        c.restore()
    }
    return ShadeImage(img, pad, q)
}

internal val Ez = CubicBezierEasing(.32f, .72f, 0f, 1f)
