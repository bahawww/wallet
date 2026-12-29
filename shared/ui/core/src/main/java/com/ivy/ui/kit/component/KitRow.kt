package com.ivy.ui.kit.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight // kit-ok: for sizes made with Kit.type.style
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.offset
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitDark
import com.ivy.ui.kit.KitLight
import com.ivy.ui.kit.KitShadow
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.css
import com.ivy.ui.kit.frame.HiddenDots
import com.ivy.ui.kit.frame.HoldAction
import com.ivy.ui.kit.frame.HoldMenu
import com.ivy.ui.kit.frame.holdActions
import com.ivy.ui.kit.frame.sharedFly
import com.ivy.ui.kit.frame.spokenMoney
import com.ivy.ui.kit.kitDrops
import com.ivy.ui.kit.kitTween
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

private val RowPadding = 9.dp

/** In a form (one line) the value of a DetailRow is tighter, as drawn. */
private val FormSpacing = (-.023f).em
private val ArrowGap = 8.dp
private val DetailHeight = 54.dp
private val SwitchHeight = 56.dp
private const val DisabledAlpha = .4f
private const val SwitchSlide = 280

/**
 * Rows of settings: minHeight 56. Amounts come as text from `money(...)`. [isValueQuiet] = value in on2 w500 (settings), [isQuiet] = also the title in on2 w500.
 * [end] = after the value and before the arrow of [opens], inside the row: gray block while loading, check, handle, round button, x. [actions] = HoldMenu. [selected] = the row whose
 * page is open beside it (tablet), or the chosen category. [enabled] false: alpha .4 for all of it. [isDimmed] = title and value on3 (Jam).
 * [isValueStrong] = value w600 on: "Gagal", "Over". [flyKey] goes to the tile.
 */
@Composable
fun KitRow(
    title: String,
    modifier: Modifier = Modifier,
    tile: (@Composable () -> Unit)? = null,
    subtitle: String? = null,
    value: String? = null,
    subvalue: String? = null,
    opens: KitOpens = KitOpens.Nothing,
    minHeight: Dp = KitSize.Row,
    isQuiet: Boolean = false,
    isValueQuiet: Boolean = isQuiet,
    isValueStrong: Boolean = false,
    isDimmed: Boolean = false,
    enabled: Boolean = true,
    selected: Boolean = false,
    flyKey: String? = null,
    actions: List<HoldAction> = emptyList(),
    end: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    PlainRow(
        title, subtitle?.let(::AnnotatedString), modifier, tile, value, subvalue, opens, minHeight, isQuiet,
        isValueQuiet, isValueStrong, isDimmed, enabled, selected, flyKey, actions, end, onClick,
    )
}

/** The same row with a [subtitle] in two colors: "28.000" on w500, ", GoPay" on2. */
@Composable
fun KitRow(
    title: String,
    subtitle: AnnotatedString,
    modifier: Modifier = Modifier,
    tile: (@Composable () -> Unit)? = null,
    value: String? = null,
    subvalue: String? = null,
    opens: KitOpens = KitOpens.Nothing,
    minHeight: Dp = KitSize.Row,
    isQuiet: Boolean = false,
    isValueQuiet: Boolean = isQuiet,
    isValueStrong: Boolean = false,
    isDimmed: Boolean = false,
    enabled: Boolean = true,
    selected: Boolean = false,
    flyKey: String? = null,
    actions: List<HoldAction> = emptyList(),
    end: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    PlainRow(
        title, subtitle, modifier, tile, value, subvalue, opens, minHeight, isQuiet,
        isValueQuiet, isValueStrong, isDimmed, enabled, selected, flyKey, actions, end, onClick,
    )
}

@Suppress("LongParameterList")
@Composable
private fun PlainRow(
    title: String,
    subtitle: AnnotatedString?,
    modifier: Modifier,
    tile: (@Composable () -> Unit)?,
    value: String?,
    subvalue: String?,
    opens: KitOpens,
    minHeight: Dp,
    isQuiet: Boolean,
    isValueQuiet: Boolean,
    isValueStrong: Boolean,
    isDimmed: Boolean,
    enabled: Boolean,
    selected: Boolean,
    flyKey: String?,
    actions: List<HoldAction>,
    end: (@Composable () -> Unit)?,
    onClick: (() -> Unit)?,
) {
    val colors = Kit.colors
    val valueStyle = Kit.type.amount.copy(
        color = when {
            isDimmed -> colors.on3
            isValueStrong -> colors.on
            isValueQuiet -> colors.on2
            else -> colors.on
        },
    )
    val words = RowWords(
        title = AnnotatedString(title),
        subtitle = subtitle,
        value = value?.let(::AnnotatedString),
        subvalue = subvalue?.let(::AnnotatedString),
        titleStyle = rowTitle(isQuiet, isDimmed),
        valueStyle = valueStyle.copy(
            fontWeight = if (isValueStrong) FontWeight.SemiBold else valueStyle.fontWeight, // kit-ok: w600 of 03
        ),
    )
    Holdable(title, actions, modifier) { outer ->
        RowFrame(
            words = words,
            modifier = outer.rowTouch(onClick, enabled, selected).holdActions(),
            tile = tile?.flying(flyKey),
            opens = opens,
            minHeight = minHeight,
            end = end,
        )
    }
}

/** A fact of a form or of one item: 54 high, label on2, value at the right, no arrow. [value] null = [empty] in on2. [isStrong] = MissingField. */
@Composable
fun DetailRow(
    label: String,
    value: String?,
    modifier: Modifier = Modifier,
    empty: String = defaultEmpty(),
    isValueQuiet: Boolean = value == null,
    isStrong: Boolean = false,
    isOneLine: Boolean = false,
    minHeight: Dp = DetailHeight,
    onClick: (() -> Unit)? = null,
) {
    val colors = Kit.colors
    val text = value ?: empty
    val labelStyle = Kit.type.body.copy(color = colors.on2)
    val body = Kit.type.body
    val valueStyle = body.copy(
        fontFeatureSettings = "calt,tnum", // digits as in the pictures
        letterSpacing = if (isOneLine) FormSpacing else body.letterSpacing,
        color = if (isValueQuiet && !isStrong) colors.on2 else colors.on,
        textAlign = TextAlign.End,
    ).let { if (isStrong) it.copy(fontWeight = FontWeight.SemiBold) else it } // kit-ok: MissingField is w600
    val lines = if (isOneLine) 1 else Int.MAX_VALUE
    val touch = modifier
        .fillMaxWidth()
        .rowTouch(onClick, enabled = true, selected = false)
        .heightIn(min = minHeight)
        .padding(vertical = RowPadding)
    if (Kit.window.besar) {
        Column(touch, verticalArrangement = Arrangement.Center) {
            BasicText(label, style = labelStyle)
            BasicText(
                text,
                Modifier.fillMaxWidth().spoken(text),
                valueStyle,
                maxLines = lines,
                overflow = TextOverflow.Ellipsis,
            )
        }
    } else {
        Row(touch, verticalAlignment = Alignment.CenterVertically) {
            BasicText(label, style = labelStyle)
            Spacer(Modifier.width(KitSize.RowGap))
            BasicText(
                text,
                Modifier.weight(1f).spoken(text),
                valueStyle,
                maxLines = lines,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** "Tambah". */
@Composable
private fun defaultEmpty(): String = stringResource(R.string.k3_common_add)

/** The whole row switches. [isQuiet] = title in on2 w500, in a form. [enabled] false: alpha .4 for all of it, also the switch. [isDimmed] = title on3 and the switch off, no alpha (App lock). */
@Composable
fun SwitchRow(
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    tile: (@Composable () -> Unit)? = null,
    subtitle: String? = null,
    minHeight: Dp = SwitchHeight,
    isQuiet: Boolean = false,
    isDimmed: Boolean = false,
    enabled: Boolean = true,
) {
    val isOn = checked && !isDimmed
    val interaction = remember { MutableInteractionSource() }
    val words = RowWords(
        title = AnnotatedString(title),
        subtitle = subtitle?.let(::AnnotatedString),
        titleStyle = rowTitle(isQuiet, isDimmed),
        valueStyle = Kit.type.amount,
    )
    RowFrame(
        words = words,
        modifier = modifier
            .fillMaxWidth()
            .then(if (enabled) Modifier else Modifier.alpha(DisabledAlpha))
            .kitPressRow(interaction)
            .toggleable(isOn, interaction, indication = null, enabled, Role.Switch, onChange),
        tile = tile,
        opens = KitOpens.Nothing,
        minHeight = minHeight,
        end = { Switch(isOn) },
    )
}

/** 50x30, the knob of 24 slides 20. */
@Composable
private fun Switch(isOn: Boolean) {
    val colors = Kit.colors
    val track by animateColorAsState(if (isOn) colors.pri else colors.on4, kitTween(SwitchSlide), label = "track")
    val x by animateDpAsState(if (isOn) 23.dp else 3.dp, kitTween(SwitchSlide), label = "knob")
    Box(Modifier.size(50.dp, 30.dp).background(track, CircleShape)) {
        Box(
            Modifier
                .offset(x = x, y = 3.dp)
                .size(24.dp)
                .kitDrops(KnobShadow, CircleShape)
                .background(if (isOn) colors.onpri else KitLight.bg, CircleShape),
        )
    }
}

private val KnobShadow = KitShadow(listOf(css(1, 3, 0, KitDark.bg, .2f)))

/** What stands in a row. [dot] = the color of the account before [subvalue] (Label akun berwarna). */
internal class RowWords(
    val title: AnnotatedString,
    val titleStyle: TextStyle,
    val valueStyle: TextStyle,
    val subtitle: AnnotatedString? = null,
    val value: AnnotatedString? = null,
    val subvalue: AnnotatedString? = null,
    val dot: Color? = null,
)

/** The title of a row: 16 w600 on, quiet on2 w500. */
@Composable
internal fun rowTitle(isQuiet: Boolean = false, isDimmed: Boolean = false): TextStyle {
    val colors = Kit.colors
    val style = Kit.type.row.copy(
        color = when {
            isDimmed -> colors.on3
            isQuiet -> colors.on2
            else -> colors.on
        },
    )
    return if (isQuiet) style.copy(fontWeight = FontWeight.Medium) else style // kit-ok: w500 of 03
}

/** Press, click and what TalkBack takes as one thing. */
@Suppress("ModifierComposable")
@Composable
internal fun Modifier.rowTouch(onClick: (() -> Unit)?, enabled: Boolean, selected: Boolean): Modifier {
    val interaction = remember { MutableInteractionSource() }
    return then(if (enabled) Modifier else Modifier.alpha(DisabledAlpha))
        .kitPressRow(interaction, selected)
        .then(
            if (onClick != null) {
                Modifier.clickable(
                    interactionSource = interaction,
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick,
                )
            } else {
                Modifier.semantics(mergeDescendants = true) { }
            },
        )
        .then(if (selected) Modifier.semantics { this.selected = true } else Modifier)
}

/** [row] with its menu when it has [actions]. */
@Composable
internal fun Holdable(
    title: String,
    actions: List<HoldAction>,
    modifier: Modifier,
    row: @Composable (Modifier) -> Unit,
) {
    if (actions.isEmpty()) {
        row(modifier.fillMaxWidth())
    } else {
        HoldMenu(title, actions, modifier) { row(Modifier.fillMaxWidth()) }
    }
}

internal fun (@Composable () -> Unit).flying(key: String?): @Composable () -> Unit = {
    Box(Modifier.sharedFly(key)) { this@flying() }
}

/**
 * The layout of a row. With a large font (k >= 1.5) the value goes to its own line below the name, its second line
 * stands at the right of it, and the name may take three lines. The opens arrow stays centered on the right.
 * [end] stays centered too, unless that value line is shown: then [end] sits on the name line.
 */
@Composable
internal fun RowFrame(
    words: RowWords,
    modifier: Modifier,
    tile: (@Composable () -> Unit)?,
    opens: KitOpens,
    minHeight: Dp,
    end: (@Composable () -> Unit)?,
) {
    val isLarge = Kit.window.besar
    val hasValueLine = words.value != null || words.subvalue != null
    val endOnName = isLarge && end != null && hasValueLine
    Row(
        modifier = modifier.heightIn(min = minHeight).bothSides(RowPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isLarge) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Lead(tile)
                    Names(words, lines = 3, Modifier.weight(1f))
                    if (endOnName) {
                        Spacer(Modifier.width(KitSize.RowGap))
                        end()
                    }
                }
                if (hasValueLine) {
                    val start = if (tile != null) KitSize.Tile + KitSize.RowGap else 0.dp
                    // Rounded down, because the names above are already rounded
                    val top = with(LocalDensity.current) { floor(NamesGap.toPx()).toDp() }
                    Row(Modifier.fillMaxWidth().padding(start = start, top = top)) {
                        words.value?.let { Value(it, words.valueStyle, Modifier.alignByBaseline()) }
                        Spacer(Modifier.weight(1f))
                        words.subvalue?.let { Subvalue(it, words.dot, Modifier.alignByBaseline()) }
                    }
                }
            }
        } else {
            Lead(tile)
            Names(words, lines = 2, Modifier.weight(1f))
            if (hasValueLine) {
                Spacer(Modifier.width(KitSize.RowGap))
                Column(horizontalAlignment = Alignment.End) {
                    words.value?.let { Value(it, words.valueStyle) }
                    words.subvalue?.let { Subvalue(it, words.dot) }
                }
            }
        }
        if (end != null && !endOnName) {
            Spacer(Modifier.width(KitSize.RowGap))
            end()
        }
        if (opens != KitOpens.Nothing) {
            Spacer(Modifier.width(ArrowGap))
            Image(
                painter = painterResource(if (opens == KitOpens.Page) R.drawable.kit_right else R.drawable.kit_down),
                contentDescription = null,
                modifier = Modifier.size(KitSize.IconGo),
                colorFilter = ColorFilter.tint(Kit.colors.on4),
            )
        }
    }
}

/** Padding above and below, rounded to pixels as one length and not once for each side. */
private fun Modifier.bothSides(side: Dp): Modifier = layout { measurable, constraints ->
    val both = (side * 2).roundToPx()
    val placeable = measurable.measure(constraints.offset(vertical = -both))
    layout(placeable.width, constraints.constrainHeight(placeable.height + both)) {
        placeable.place(0, both / 2)
    }
}

@Composable
private fun Lead(tile: (@Composable () -> Unit)?) {
    if (tile != null) {
        tile()
        Spacer(Modifier.width(KitSize.RowGap))
    }
}

private val NamesGap = 1.dp

/** What [height] would be if its lines were not rounded up. */
private fun Density.exactHeight(height: Int, style: TextStyle): Float {
    val line = style.fontSize.toPx() * style.lineHeight.value
    return height / ceil(line) * line
}

@Composable
private fun Names(words: RowWords, lines: Int, modifier: Modifier) {
    val sub = Kit.type.sub
    Layout(
        modifier = modifier,
        content = {
            BasicText(
                text = words.title,
                modifier = Modifier.spoken(words.title.text),
                style = words.titleStyle,
                maxLines = lines,
                overflow = TextOverflow.Ellipsis,
            )
            words.subtitle?.let {
                BasicText(
                    text = it,
                    modifier = Modifier.spoken(it.text),
                    style = sub.copy(color = Kit.colors.on2, lineBreak = LineBreak.Heading),
                    maxLines = lines,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
    ) { measurables, constraints ->
        val texts = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        val title = texts.first()
        val subtitle = texts.getOrNull(1)
        // Every line is rounded up to a pixel. Rounded once for both texts, a list is as long as in the design
        val second = exactHeight(title.height, words.titleStyle) + NamesGap.toPx()
        val height = if (subtitle == null) title.height else (second + exactHeight(subtitle.height, sub)).roundToInt()
        val width = texts.maxOf { it.width }.coerceIn(constraints.minWidth, constraints.maxWidth)
        layout(width, height.coerceAtLeast(constraints.minHeight)) {
            title.placeRelative(0, 0)
            subtitle?.placeRelative(0, second.roundToInt())
        }
    }
}

@Composable
private fun Value(text: AnnotatedString, style: TextStyle, modifier: Modifier = Modifier) {
    BasicText(text, modifier.spoken(text.text).advanceWidth(text.text, style), style, maxLines = 1, softWrap = false)
}

@Composable
private fun Subvalue(text: AnnotatedString, dot: Color?, modifier: Modifier = Modifier) {
    val style = Kit.type.sub.copy(color = Kit.colors.on2)
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (dot != null) {
            Box(
                Modifier
                    .size(9.dp)
                    .background(dot, CircleShape)
                    .border(.5.dp, KitDark.bg.copy(alpha = .25f), CircleShape),
            )
            Spacer(Modifier.width(6.dp))
        }
        BasicText(
            text = text,
            modifier = Modifier.spoken(text.text).advanceWidth(text.text, style),
            style = style,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** Under Hide saldo TalkBack says "disembunyikan" and not the dots. */
@Suppress("ModifierComposable")
@Composable
private fun Modifier.spoken(text: String): Modifier {
    if (HiddenDots !in text) return this
    val said = spokenMoney(text)
    return clearAndSetSemantics { contentDescription = said }
}
