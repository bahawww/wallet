package com.ivy.ui.kit.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight // kit-ok: for sizes made with Kit.type.style
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitSign
import com.ivy.ui.kit.frame.HiddenDots
import com.ivy.ui.kit.frame.LocalAmountsHidden
import com.ivy.ui.kit.frame.LocalBaseCurrency
import com.ivy.ui.kit.frame.LocalIncomeHidden
import com.ivy.ui.kit.frame.Skeleton
import com.ivy.ui.kit.frame.SkeletonBox
import com.ivy.ui.kit.frame.heroEdge
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.sharedFly
import com.ivy.ui.kit.frame.spokenMoney
import com.ivy.ui.kit.kitAmount
import com.ivy.ui.kit.kitFade
import com.ivy.ui.kit.kitSymbol
import com.ivy.ui.kit.kitTween
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Padding above and below the number, the table of 03. [Form] = below the Segmented of a form, [FormTop] = a form without one. */
enum class BigPlace { Page, UnderSegment, Form, FormTop, Sheet }

/** Code = "Rp" or "USD". Symbol = "$" where there is one: forms, sheets, one transaction, Kurs. None = a count, "352 baris". */
enum class BigUnit { Code, Symbol, None }

/** What a tap opens: the arrow beside a label or at the end of a row. */
enum class KitOpens { Nothing, Page, Sheet }

private const val Smallest = .34f
private const val NewDigit = 220
private const val Recenter = 260
private const val HalfBlink = 550L

// All in em of the text they stand beside
private const val UnitDown = .22f
private const val UnitGap = .22f
private const val DotsUp = .21f
private const val DigitFrom = .22f

/**
 * [value] null = still loading: the block of "Skeleton" in 02, as wide as [loadingText] ("12.450.000"); [isLabelLoading] = also a block in the place of the label. [isFailed] = a short line in the place of the number. [typed] = `entry.text`, takes the place of the value, with a cursor while
 * [hasCursor] (never drawn in a snapshot). [isStrong] = label in on w600: MissingField, "Sisa GoPay". [flyKey] = `hd-...`.
 * [end] stands at the right edge in the middle of the number: the pencil of one transaction.
 * The number carries [heroEdge], except in a sheet: KitBar(mini) waits for it.
 * Under Hide saldo the number is dots; a typed one is not.
 * [rises] = another value comes from below, from the first digit that is not the same (Nabung).
 */
@Suppress("CyclomaticComplexMethod")
@Composable
fun BigNumber(
    value: Double?,
    label: String,
    modifier: Modifier = Modifier,
    currency: String = LocalBaseCurrency.current,
    unit: BigUnit = BigUnit.Code,
    sign: KitSign = KitSign.Minus,
    isIncome: Boolean = false,
    onClick: (() -> Unit)? = null,
    opens: KitOpens = KitOpens.Nothing,
    place: BigPlace = BigPlace.Page,
    top: Dp = place.top(),
    bottom: Dp = place.bottom(),
    typed: String? = null,
    hasCursor: Boolean = typed != null,
    isStrong: Boolean = false,
    isFailed: Boolean = false,
    loadingText: String? = null,
    isLabelLoading: Boolean = false,
    rises: Boolean = false,
    flyKey: String? = null,
    end: (@Composable () -> Unit)? = null,
    loadingWaits: Boolean = true,
) {
    val isHidden = typed == null && (LocalAmountsHidden.current || isIncome && LocalIncomeHidden.current)
    val symbol = when (unit) {
        BigUnit.Code -> if (currency == "IDR") kitSymbol(currency) else currency
        BigUnit.Symbol -> kitSymbol(currency)
        BigUnit.None -> null
    }
    val amount = when {
        typed != null -> typed.ifEmpty { "0" }
        value == null -> null
        isHidden -> HiddenDots
        else -> kitAmount(value, currency, kitLocale(), sign)
    }
    val said = listOfNotNull(
        symbol.takeUnless { isFailed || amount == null },
        if (isFailed) null else amount?.let { spokenMoney(it) } ?: stringResource(R.string.k3_common_loading),
    ).joinToString(" ")
    val description = if (said.isEmpty()) label else stringResource(R.string.k3_common_pair, label, said)

    val density = LocalDensity.current
    val hero = Kit.type.hero
    // The line of the number, 1.06 of its size, to the nearest pixel: a measured line is rounded up and pushes the label
    val boxHeight = with(density) { (hero.fontSize.toPx() * hero.lineHeight.value).roundToInt().toDp() }
    val interaction = remember { MutableInteractionSource() }

    Box(modifier.fillMaxWidth().padding(top = top, bottom = bottom)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (onClick != null) {
                        Modifier
                            .kitPressScale(interaction)
                            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
                    } else {
                        Modifier
                    },
                )
                .clearAndSetSemantics { contentDescription = description },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            when {
                isFailed -> FailedLine(boxHeight)
                amount == null -> LoadingBlock(loadingText, boxHeight, loadingWaits)
                else -> Number(
                    text = amount,
                    symbol = symbol,
                    boxHeight = boxHeight,
                    isEmpty = typed?.isEmpty() == true,
                    isTyped = typed != null,
                    rises = rises && !isHidden,
                    isRaised = isHidden,
                    hasCursor = hasCursor,
                    isInSheet = place == BigPlace.Sheet,
                    modifier = Modifier.sharedFly(flyKey),
                    numberModifier = if (place == BigPlace.Sheet) Modifier else Modifier.heroEdge(),
                )
            }
            Spacer(Modifier.height(6.dp))
            Label(
                text = label,
                isStrong = isStrong,
                isLoading = isLabelLoading,
                arrow = when {
                    opens == KitOpens.Sheet -> KitOpens.Sheet
                    opens == KitOpens.Page || onClick != null -> KitOpens.Page
                    else -> KitOpens.Nothing
                },
                crossfade = rises,
            )
        }
        if (end != null) {
            Box(Modifier.align(Alignment.TopEnd).height(boxHeight), contentAlignment = Alignment.CenterEnd) { end() }
        }
    }
}

private fun TextStyle.times(f: Float, density: Density): TextStyle =
    if (f == 1f) this else with(density) { copy(fontSize = (fontSize.toDp() * f).toSp()) } // kit-ok: fit, 03

private fun TextUnit.em(): Float = if (isEm) value else 0f

private fun TextStyle.lastSpace(density: Density): Float =
    with(density) { fontSize.toPx() } * letterSpacing.em()

/** The currency and the number. All letters get smaller together when the number is too wide, the box keeps its height. */
@Suppress("ModifierNotUsedAtRoot")
@Composable
private fun Number(
    text: String,
    symbol: String?,
    boxHeight: Dp,
    isEmpty: Boolean,
    isTyped: Boolean,
    rises: Boolean,
    isRaised: Boolean,
    hasCursor: Boolean,
    isInSheet: Boolean,
    modifier: Modifier,
    numberModifier: Modifier,
) {
    val colors = Kit.colors
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val hero = Kit.type.hero
    val heroUnit = Kit.type.heroUnit
    BoxWithConstraints(Modifier.fillMaxWidth().height(boxHeight), contentAlignment = Alignment.Center) {
        // The design counts the (negative) space after the last letter, Android does not
        val numberWidth = measurer.measure(text, hero, softWrap = false, maxLines = 1).size.width +
            hero.lastSpace(density)
        val unitWidth = symbol?.let {
            measurer.measure(it, heroUnit, softWrap = false, maxLines = 1).size.width + heroUnit.lastSpace(density) +
                with(density) { heroUnit.fontSize.toPx() } * UnitGap
        } ?: 0f
        val free = constraints.maxWidth - with(density) { (if (isTyped || hasCursor) 14.dp else 2.dp).toPx() }
        val f = (free / (unitWidth + numberWidth)).coerceIn(Smallest, 1f)
        val number = hero.times(f, density).copy(color = if (isEmpty) colors.on4 else colors.on)
        val currency = heroUnit.times(f, density).copy(color = if (isEmpty) colors.on4 else colors.on2)
        val em = with(density) { number.fontSize.toDp() }
        val unitEm = with(density) { currency.fontSize.toDp() }
        // While it is typed the row moves to its new middle
        val width = (unitWidth + numberWidth) * f
        val shown by animateFloatAsState(
            targetValue = width,
            animationSpec = if (isTyped) kitTween<Float>(Recenter) else snap(),
            label = "width",
        )
        // As in the pictures the spacing also follows the last digit, which puts the ink half a spacing to the right
        val trail = if (number.letterSpacing.isEm) -number.letterSpacing.value / 2 else 0f
        Row(
            modifier.graphicsLayer { translationX = (width - shown) / 2 + number.fontSize.toPx() * trail },
        ) {
            if (symbol != null) {
                BasicText(
                    text = symbol,
                    // In a sheet it stays where it is while the number gets smaller
                    modifier = Modifier.offset(y = if (isInSheet) -boxHeight * (1f - f) / 2 else 0.dp).padding(
                        top = unitEm * UnitDown,
                        end = unitEm * (UnitGap + heroUnit.letterSpacing.em()),
                    ),
                    style = currency,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            Digits(
                text = text,
                style = number,
                isTyped = isTyped,
                rises = rises,
                hasCursor = hasCursor,
                modifier = numberModifier.offset(y = if (isRaised) -em * DotsUp else 0.dp),
            )
        }
    }
}

/** A sign between two numbers stands as high as they do, one before a bracket stays low: so does the font of the design. */
private fun raisedSigns(text: String): AnnotatedString = buildAnnotatedString {
    append(text)
    if (' ' !in text) return@buildAnnotatedString
    text.forEachIndexed { index, char ->
        val next = text.drop(index + 1).trimStart().firstOrNull()
        val isRaised = char in Signs && (next == null || next.isDigit())
        if (isRaised) addStyle(SpanStyle(fontFeatureSettings = "calt,tnum,case"), index, index + 1)
    }
}

private const val Signs = "÷×−+"

/** A new digit comes from below. The cursor blinks at the right and takes no room. */
@Composable
private fun Digits(
    text: String,
    style: TextStyle,
    isTyped: Boolean,
    rises: Boolean,
    hasCursor: Boolean,
    modifier: Modifier,
) {
    val colors = Kit.colors
    val isCalm = Kit.calm
    val entry = remember { Animatable(1f) }
    val previous = remember { arrayOf(text) }
    var from by remember { mutableIntStateOf(0) }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    LaunchedEffect(text) {
        val old = previous[0]
        val isNew = !isCalm && text != old && (rises || isTyped && text.length > old.length)
        from = if (rises) text.commonPrefixWith(old).length.coerceAtMost(text.lastIndex) else text.lastIndex
        previous[0] = text
        if (isNew) {
            entry.snapTo(0f)
            entry.animateTo(1f, kitTween(NewDigit))
        } else {
            entry.snapTo(1f)
        }
    }
    var isCursorOn by remember { mutableStateOf(true) }
    val hasBlink = hasCursor && !LocalInspectionMode.current
    if (hasBlink) {
        LaunchedEffect(text) {
            isCursorOn = true
            while (true) {
                delay(HalfBlink)
                isCursorOn = !isCursorOn
            }
        }
    }
    BasicText(
        text = remember(text) { raisedSigns(text) },
        modifier = modifier
            .drawBehind {
                if (!hasBlink || !isCursorOn) return@drawBehind
                val height = style.fontSize.toPx() * .8f
                drawRoundRect(
                    color = colors.on,
                    topLeft = Offset(size.width + 6.5.dp.toPx(), (size.height - height) / 2),
                    size = Size(2.5.dp.toPx(), height),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                )
            }
            .drawWithContent {
                val last = layout
                    ?.takeIf { entry.value < 1f && it.layoutInput.text.text == text }
                    ?.getBoundingBox(from.coerceIn(text.indices))
                if (last == null) {
                    drawContent()
                    return@drawWithContent
                }
                clipRect(right = last.left) { this@drawWithContent.drawContent() }
                translate(top = style.fontSize.toPx() * DigitFrom * (1f - entry.value)) {
                    val area = Rect(last.left, 0f, size.width, size.height)
                    drawIntoCanvas { it.saveLayer(area, Paint().apply { alpha = entry.value }) }
                    clipRect(left = last.left) { this@drawWithContent.drawContent() }
                    drawIntoCanvas { it.restore() }
                }
            },
        style = style,
        maxLines = 1,
        softWrap = false,
        onTextLayout = { layout = it },
    )
}

@Composable
private fun FailedLine(boxHeight: Dp) {
    val em = with(LocalDensity.current) { Kit.type.hero.fontSize.toDp() }
    val color = Kit.colors.on3
    Box(Modifier.height(boxHeight), contentAlignment = Alignment.Center) {
        Box(Modifier.size(em * .52f, em * .075f).background(color, RoundedCornerShape(percent = 50)))
    }
}

@Composable
private fun LoadingBlock(loadingText: String?, boxHeight: Dp, loadingWaits: Boolean) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val hero = Kit.type.hero
    val em = with(density) { hero.fontSize.toDp() }
    Box(Modifier.height(boxHeight), contentAlignment = Alignment.TopCenter) {
        Skeleton(wait = loadingWaits) {
            if (loadingText != null) {
                val width = with(density) { measurer.measure(loadingText, hero, maxLines = 1).size.width.toDp() }
                SkeletonBox(width, boxHeight, radius = 14.dp)
            } else {
                SkeletonBox(em * 5.2f, em * .72f, Modifier.padding(top = em * .17f), radius = em * .18f)
            }
        }
    }
}

/** One line, 19,5 high at font size 1. The arrow stands after it and does not move it from the middle. */
@Composable
private fun Label(
    text: String,
    isStrong: Boolean,
    isLoading: Boolean,
    arrow: KitOpens,
    crossfade: Boolean = false,
) {
    val colors = Kit.colors
    val type = Kit.type
    val density = LocalDensity.current
    val height = with(density) { type.label.fontSize.toDp() * 1.3f }
    val style = if (isStrong) {
        type.style(15, type.k, 1.3f, FontWeight.SemiBold, -.016f, cap = .048f) // kit-ok: isStrong of 03
            .copy(color = colors.on)
    } else {
        type.label.copy(color = colors.on2)
    }
    Box(Modifier.height(height), contentAlignment = Alignment.Center) {
        if (isLoading) {
            val measurer = rememberTextMeasurer()
            val width = with(density) { measurer.measure(text, style, maxLines = 1).size.width.toDp() }
            Skeleton { SkeletonBox(width, 15.dp, radius = 8.dp) }
        } else if (crossfade && !Kit.calm) {
            LabelCrossfade(text, style, arrow)
        } else {
            val color = style.color
            BasicText(
                text = text,
                modifier = if (arrow == KitOpens.Nothing) Modifier else Modifier.arrow(color, arrow == KitOpens.Sheet),
                style = style,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private const val LabelFadeMillis = 260
private const val LabelOutEnd = .45f

@Composable
private fun LabelCrossfade(text: String, style: TextStyle, arrow: KitOpens) {
    val transition = updateTransition(targetState = text, label = "bigNumberLabel")
    val items = remember { mutableStateListOf<String>() }
    if (text !in items) items.add(text)
    val current = transition.currentState
    val next = transition.targetState
    LaunchedEffect(current, next) {
        if (current == next) items.removeAll { it != next }
    }
    Box(contentAlignment = Alignment.Center) {
        items.toList().forEach { label ->
            key(label) {
                val raw = transition.animateFloat(
                    transitionSpec = { kitFade(LabelFadeMillis) },
                    label = "labelAlpha",
                ) { shown -> if (shown == label) 1f else 0f }
                val isTarget = label == next
                BasicText(
                    text = label,
                    modifier = Modifier
                        .graphicsLayer {
                            val r = raw.value
                            this.alpha = if (isTarget) {
                                ((r - LabelOutEnd) / (1f - LabelOutEnd)).coerceIn(0f, 1f)
                            } else {
                                ((r - (1f - LabelOutEnd)) / LabelOutEnd).coerceIn(0f, 1f)
                            }
                        }
                        .then(if (isTarget) Modifier else Modifier.clearAndSetSemantics {})
                        .then(
                            if (arrow == KitOpens.Nothing) {
                                Modifier
                            } else {
                                Modifier.arrow(style.color, arrow == KitOpens.Sheet)
                            }
                        ),
                    style = style,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** The two sides of a square of 6 turned by 45 degrees, 5 after the text: it points to the right or down. */
private fun Modifier.arrow(color: Color, isDown: Boolean): Modifier = drawBehind {
    val long = 4.2.dp.toPx()
    val short = 2.1.dp.toPx()
    val center = Offset(size.width + 9.7.dp.toPx(), size.height / 2)
    val path = Path().apply {
        if (isDown) {
            moveTo(center.x - long, center.y - short)
            lineTo(center.x, center.y + short)
            lineTo(center.x + long, center.y - short)
        } else {
            moveTo(center.x - short, center.y - long)
            lineTo(center.x + short, center.y)
            lineTo(center.x - short, center.y + long)
        }
    }
    drawPath(path, color, style = Stroke(1.6.dp.toPx()))
}

@Composable
fun BigPlace.top(): Dp = when (this) {
    BigPlace.Page, BigPlace.FormTop -> 14.dp
    BigPlace.UnderSegment -> 26.dp
    BigPlace.Form -> if (Kit.window.pendek) 14.dp else 26.dp
    BigPlace.Sheet -> 6.dp
}

@Composable
fun BigPlace.bottom(): Dp = when (this) {
    BigPlace.Page, BigPlace.UnderSegment -> 28.dp
    BigPlace.FormTop -> 26.dp
    BigPlace.Form -> if (Kit.window.pendek) 12.dp else 26.dp
    BigPlace.Sheet -> 18.dp
}
