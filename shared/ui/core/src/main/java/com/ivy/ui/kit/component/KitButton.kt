package com.ivy.ui.kit.component

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight // kit-ok: for sizes made with Kit.type.style
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.ui.kit.frame.kitNarrowsButtons
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitRadius
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.kitFade
import kotlin.math.roundToInt

/** Main = pri, Alt = sf, Popup = the gray one of a popup or a pair in a sheet (on 7%), Plain = only text (Batal below HoldConfirm). */
enum class KitButtonKind { Main, Alt, Popup, Plain }

private val PairHeight = 52.dp
private val PairGap = 8.dp
private const val ColorFade = 180

@Composable
fun KitButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: KitButtonKind = KitButtonKind.Main,
    height: Dp = KitSize.Button,
    enabled: Boolean = true,
) {
    KitButtonBox(
        onClick = onClick,
        modifier = modifier,
        kind = kind,
        height = height,
        enabled = enabled,
    ) { ink ->
        BasicText(
            text = text,
            style = Kit.type.button.copy(color = ink, textAlign = TextAlign.Center),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Shell of [KitButton] for a single button whose label changes in place. */
@Composable
fun KitButtonBox(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: KitButtonKind = KitButtonKind.Main,
    height: Dp = KitSize.Button,
    enabled: Boolean = true,
    content: @Composable (ink: Color) -> Unit,
) {
    val colors = Kit.colors
    val fill = when {
        kind == KitButtonKind.Plain -> Color.Transparent
        !enabled -> colors.sf
        kind == KitButtonKind.Main -> colors.pri
        kind == KitButtonKind.Popup -> colors.press(strong = true)
        else -> colors.sf
    }
    val ink = when {
        !enabled -> colors.on3
        kind == KitButtonKind.Main -> colors.onpri
        else -> colors.on
    }
    val interaction = remember { MutableInteractionSource() }
    // On a wide window at most 360, in the middle
    val narrowed = if (kitNarrowsButtons()) {
        modifier.fillMaxWidth().wrapContentWidth().widthIn(max = KitSize.MaxButton)
    } else {
        modifier
    }
    Box(
        modifier = narrowed
            .fillMaxWidth()
            .kitPressScale(interaction)
            .heightIn(min = height)
            .background(fill, KitRadius.Button)
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) { content(ink) }
}

/** Two of the same width, gap 8, the main one at the right. */
@Composable
fun KitButtonPair(
    left: String,
    onLeft: () -> Unit,
    right: String,
    onRight: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(PairGap)) {
        KitButton(left, onLeft, Modifier.weight(1f), KitButtonKind.Popup, PairHeight)
        KitButton(right, onRight, Modifier.weight(1f), KitButtonKind.Main, PairHeight, enabled)
    }
}

/** Small = 36 on a page. Big = 44, 15 sp: names, shortcuts, tags. Choice = 44, side 17, 14,5 sp: Filter, Awal bulan. */
enum class KitPillSize { Small, Big, Choice }

private class PillShape(val height: Dp, val side: Dp, val text: TextStyle)

@Composable
private fun KitPillSize.shape(): PillShape {
    val type = Kit.type
    return when (this) {
        KitPillSize.Small -> PillShape(KitSize.Pill, 16.dp, type.pill)
        // kit-ok: w600 of 03
        KitPillSize.Big -> PillShape(44.dp, 16.dp, type.label.copy(fontWeight = FontWeight.SemiBold)) // kit-ok
        KitPillSize.Choice ->
            PillShape(44.dp, 17.dp, type.style(14.5f, type.k, 1.3f, FontWeight.SemiBold, -.016f)) // kit-ok: 14,5 of 03
    }
}

/** [icon] before the text, [endIcon] after it (x of a filter, arrow). [isToggle]: read as a checkbox. [color] other than sf: `sel` on paper. [name] = other text for TalkBack.
 * [side] = other padding at both sides: 11 on the paper of Tren. [others] = the other texts this pill can show (sort of Langganan): it is always as wide as
 * the longest one, the text at the start, [endIcon] at the end. */
@Suppress("CyclomaticComplexMethod")
@Composable
fun KitPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: KitPillSize = KitPillSize.Small,
    @DrawableRes icon: Int? = null,
    @DrawableRes endIcon: Int? = null,
    color: Color? = null,
    minWidth: Dp = Dp.Unspecified,
    selected: Boolean = false,
    isToggle: Boolean = false,
    enabled: Boolean = true,
    name: String? = null,
    side: Dp = Dp.Unspecified,
    others: List<String> = emptyList(),
) {
    val colors = Kit.colors
    val shape = size.shape()
    val fill by animateColorAsState(
        targetValue = if (selected) colors.pri else color ?: colors.sf,
        animationSpec = kitFade(ColorFade),
        label = "pill",
    )
    val ink by animateColorAsState(
        when {
            !enabled -> colors.on3
            selected -> colors.onpri
            else -> colors.on
        },
        kitFade(ColorFade),
        label = "pillText",
    )
    val iconColor = if (selected || !enabled) ink else colors.on2
    // Beside an icon 14 at the side of the text and 10 at the side of the icon
    val start = when {
        side != Dp.Unspecified -> side
        icon != null -> 10.dp
        endIcon != null -> 14.dp
        else -> shape.side
    }
    val end = when {
        side != Dp.Unspecified -> side
        endIcon != null -> 10.dp
        icon != null -> 14.dp
        else -> shape.side
    }
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .kitPressScale(interaction)
            .heightIn(min = shape.height)
            .widthIn(min = minWidth)
            .background(fill, RoundedCornerShape(percent = 50))
            .clickable(
                interaction,
                indication = null,
                enabled = enabled,
                role = if (isToggle) Role.Checkbox else Role.Button,
                onClick = onClick,
            )
            .semantics {
                if (name != null) contentDescription = name
                if (isToggle) {
                    toggleableState = if (selected) ToggleableState.On else ToggleableState.Off
                } else if (selected) {
                    this.selected = true
                }
            }
            .padding(start = start, top = 4.dp, end = end, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val style = shape.text.copy(color = ink)
        if (icon != null) PillIcon(icon, iconColor)
        Box(if (name != null) Modifier.clearAndSetSemantics { } else Modifier) {
            // Not drawn: they only give the width
            others.forEach {
                BasicText(
                    text = it,
                    modifier = Modifier.clearAndSetSemantics { }.advanceWidth(it, style),
                    style = style.copy(color = Color.Transparent),
                    maxLines = 1,
                )
            }
            BasicText(text, Modifier.advanceWidth(text, style), style, maxLines = 1)
        }
        if (endIcon != null) PillIcon(endIcon, iconColor)
    }
}

/** As wide as the letters advance, as in the design: the width of a text is rounded up, and a row of pills adds that up. */
@Suppress("ModifierComposable")
@Composable
internal fun Modifier.advanceWidth(text: String, style: TextStyle): Modifier {
    val measurer = rememberTextMeasurer()
    val advance = remember(measurer, text, style) { measurer.measure(text, style, maxLines = 1).getLineRight(0) }
    return layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        val width = minOf(placeable.width, advance.roundToInt()).coerceIn(constraints.minWidth, constraints.maxWidth)
        layout(width, placeable.height) { placeable.place(0, 0) }
    }
}

@Composable
private fun PillIcon(@DrawableRes res: Int, color: Color) {
    Image(
        painter = painterResource(res),
        contentDescription = null,
        modifier = Modifier.size(KitSize.IconSmall),
        colorFilter = ColorFilter.tint(color),
    )
}
