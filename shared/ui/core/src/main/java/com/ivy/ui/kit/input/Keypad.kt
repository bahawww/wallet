package com.ivy.ui.kit.input

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.SideEffect
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.kit.frame.LocalKitPane
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitHaptic
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.component.KitButton
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalCalculatorOrder
import com.ivy.ui.kit.frame.LocalKitOverlay
import com.ivy.ui.kit.frame.kitFlush
import com.ivy.ui.kit.frame.kitInsets
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.kitFade
import com.ivy.ui.kit.kitHaptic
import com.ivy.ui.kit.kitTween
import com.ivy.ui.kit.model.KitEntry
import com.ivy.ui.kit.model.KitKey
import java.text.DecimalFormatSymbols
import kotlin.math.roundToInt

private val KeyGap = 8.dp
private val KeyShape = RoundedCornerShape(18.dp)
private val OperatorShape = RoundedCornerShape(16.dp)
private val PanelShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
private val PanelTop = 12.dp
private val PanelFade = 24.dp
private val PanelCorner = 28.dp
private val CalculatorKey = 44.dp
private val CalculatorKeyLow = 36.dp

/** Calculator and "Pakai" together are as high as the keys and "Simpan": 5 x 44 + 4 = 4 x 54 + 8. */
private val UseGap = 4.dp
private const val Pressed = .09f
private const val OperatorFill = .07f
private const val OperatorFillDark = .13f
private const val PressFade = 350
private const val SwapFade = 200
private const val PanelMove = 360
private const val PanelKeyFade = 200
private const val OperatorSize = 27

/**
 * The keys of [entry]; while it calculates, the calculator in the same place and height with "Pakai" ([onUse]). [hasUse] false = without it (Filter): each result counts at once.
 * [isInSheet] picks the height of a key. [twoColumn] = the right column of a dialog (07). [isCalculatorOrder] = 7 8 9 above.
 */
@Composable
fun Keypad(
    entry: KitEntry,
    modifier: Modifier = Modifier,
    isInSheet: Boolean = false,
    keyHeight: Dp = keyHeight(isInSheet),
    twoColumn: Boolean = false,
    isCalculatorOrder: Boolean = LocalCalculatorOrder.current,
    onUse: () -> Unit = {},
    hasUse: Boolean = true,
) {
    val overlay = LocalKitOverlay.current
    val invalid = stringResource(R.string.k3_input_calc_invalid)
    val empty = stringResource(R.string.k3_input_need_number)
    KeypadBody(
        entry = entry,
        modifier = modifier,
        keyHeight = keyHeight,
        twoColumn = twoColumn,
        isCalculatorOrder = isCalculatorOrder,
        hasUse = hasUse,
        onUse = {
            when (entry.useError(allowsZero = false)) {
                R.string.k3_input_calc_invalid -> overlay.show(KitToast(invalid, isError = true))
                R.string.k3_input_need_number -> overlay.show(KitToast(empty, isError = true))
                else -> if (entry.calculate(false)) onUse()
            }
        },
    )
}

/** What "Pakai" can't use, null = it can. */
@StringRes
internal fun KitEntry.useError(allowsZero: Boolean): Int? {
    val result = value
    return when {
        result == null -> R.string.k3_input_calc_invalid
        result == 0.0 && !allowsZero -> R.string.k3_input_need_number
        else -> null
    }
}

/** The calculator icon of a title or a bar: opens the calculator; closes it with its result, without a valid one with the old number. */
fun KitEntry.toggleCalculator() {
    if (!isCalculating) {
        calculate(true)
    } else if (!calculate(false)) {
        press(KitKey.Clear)
        calculate(false)
    }
}

/** [onUse] decides itself what happens with the result. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun KeypadBody(
    entry: KitEntry,
    keyHeight: Dp,
    isCalculatorOrder: Boolean,
    hasUse: Boolean,
    onUse: () -> Unit,
    modifier: Modifier = Modifier,
    twoColumn: Boolean = false,
) {
    val window = Kit.window
    val calculatorKey = when {
        // The dialog of a tablet sends its own height: five rows in the place of four
        twoColumn -> keyHeight * .8f
        window.rendah -> CalculatorKeyLow
        else -> CalculatorKey
    }
    KitHoldTime {
        Crossfade(entry.isCalculating, modifier, kitFade(SwapFade), label = "keypad") { isCalculating ->
            if (isCalculating) {
                Calculator(entry, calculatorKey, isCalculatorOrder, hasUse, onUse)
            } else {
                Digits(entry, keyHeight, isCalculatorOrder)
            }
        }
    }
}

private fun digitRows(isCalculatorOrder: Boolean): List<List<String>> {
    val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"))
    return if (isCalculatorOrder) rows.reversed() else rows
}

@Composable
private fun decimalMark(): String {
    val locale = kitLocale()
    return remember(locale) { DecimalFormatSymbols.getInstance(locale).decimalSeparator.toString() }
}

@Composable
private fun Digits(entry: KitEntry, height: Dp, isCalculatorOrder: Boolean) {
    val mark = decimalMark()
    Column(Modifier.fillMaxWidth()) {
        digitRows(isCalculatorOrder).forEach { row ->
            KeyRow {
                row.forEach { digit -> DigitKey(entry, digit, height, Modifier.weight(1f)) }
            }
        }
        KeyRow {
            if (entry.hasDecimals) {
                MarkKey(entry, mark, height, Modifier.weight(1f))
            } else {
                Key(
                    onClick = { entry.press(KitKey.Digits("000")) },
                    onHold = { entry.press(KitKey.Decimal) },
                    height = height,
                    modifier = Modifier.weight(1f),
                ) { KeyText("000") }
            }
            DigitKey(entry, "0", height, Modifier.weight(1f))
            BackspaceKey(entry, height, Modifier.weight(1f))
        }
    }
}

/** Digits and delete only: the time of TimeSheet, typed. */
@Composable
internal fun PlainKeys(
    onDigit: (Int) -> Unit,
    onDelete: () -> Unit,
    height: Dp,
    isCalculatorOrder: Boolean = LocalCalculatorOrder.current,
) {
    Column(Modifier.fillMaxWidth()) {
        digitRows(isCalculatorOrder).forEach { row ->
            KeyRow {
                row.forEach { digit ->
                    Key({ onDigit(digit.toInt()) }, height, Modifier.weight(1f)) { KeyText(digit) }
                }
            }
        }
        KeyRow {
            Spacer(Modifier.weight(1f))
            Key({ onDigit(0) }, height, Modifier.weight(1f)) { KeyText("0") }
            Key(onDelete, height, Modifier.weight(1f), name = stringResource(R.string.k3_input_key_delete)) {
                BackspaceIcon()
            }
        }
    }
}

@Composable
private fun BackspaceIcon() {
    Image(
        painter = painterResource(R.drawable.kit_bksp),
        contentDescription = null,
        modifier = Modifier.size(KitSize.IconAdd),
        colorFilter = ColorFilter.tint(Kit.colors.on),
    )
}

@Composable
private fun Calculator(
    entry: KitEntry,
    height: Dp,
    isCalculatorOrder: Boolean,
    hasUse: Boolean,
    onUse: () -> Unit,
) {
    val rows = digitRows(isCalculatorOrder)
    Column(Modifier.fillMaxWidth()) {
        KeyRow {
            Key({ entry.press(KitKey.Clear) }, height, Modifier.weight(1f)) { KeyText("C") }
            SignKey(entry, '(', R.string.k3_input_calc_open, height, Modifier.weight(1f))
            SignKey(entry, ')', R.string.k3_input_calc_close, height, Modifier.weight(1f))
            OperatorKey(entry, '÷', R.string.k3_input_calc_divide, height, Modifier.weight(1f))
        }
        val signs = listOf(
            '×' to R.string.k3_input_calc_multiply,
            '\u2212' to R.string.k3_input_calc_minus,
            '+' to R.string.k3_input_calc_plus,
        )
        rows.zip(signs).forEach { (row, sign) ->
            KeyRow {
                row.forEach { digit -> DigitKey(entry, digit, height, Modifier.weight(1f)) }
                OperatorKey(entry, sign.first, sign.second, height, Modifier.weight(1f))
            }
        }
        KeyRow {
            MarkKey(entry, decimalMark(), height, Modifier.weight(1f))
            DigitKey(entry, "0", height, Modifier.weight(1f))
            BackspaceKey(entry, height, Modifier.weight(1f))
            val equals = stringResource(R.string.k3_input_calc_equals)
            Key({ entry.press(KitKey.Equals) }, height, Modifier.weight(1f), name = equals, isOperator = true) {
                OperatorText("=")
            }
        }
        if (hasUse) {
            Spacer(Modifier.height(UseGap))
            KitButton(stringResource(R.string.k3_common_use), onUse)
        }
    }
}

@Composable
private fun KeyRow(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(KeyGap), content = content)
}

@Composable
private fun DigitKey(entry: KitEntry, digit: String, height: Dp, modifier: Modifier) {
    Key({ entry.press(KitKey.Digits(digit)) }, height, modifier) { KeyText(digit) }
}

@Composable
private fun MarkKey(entry: KitEntry, mark: String, height: Dp, modifier: Modifier) {
    val name = stringResource(R.string.k3_input_key_decimal)
    Key({ entry.press(KitKey.Decimal) }, height, modifier, name = name) { KeyText(mark) }
}

@Composable
private fun BackspaceKey(entry: KitEntry, height: Dp, modifier: Modifier) {
    Key(
        onClick = { entry.press(KitKey.Backspace) },
        onHold = { entry.press(KitKey.Clear) },
        height = height,
        modifier = modifier,
        name = stringResource(R.string.k3_input_key_delete),
    ) { BackspaceIcon() }
}

@Composable
private fun SignKey(entry: KitEntry, sign: Char, @StringRes name: Int, height: Dp, modifier: Modifier) {
    Key({ entry.press(KitKey.Operator(sign)) }, height, modifier, name = stringResource(name)) {
        KeyText(sign.toString())
    }
}

@Composable
private fun OperatorKey(entry: KitEntry, sign: Char, @StringRes name: Int, height: Dp, modifier: Modifier) {
    Key(
        onClick = { entry.press(KitKey.Operator(sign)) },
        height = height,
        modifier = modifier,
        name = stringResource(name),
        isOperator = true,
    ) { OperatorText(sign.toString()) }
}

@Composable
private fun KeyText(text: String) {
    val type = Kit.type
    val style = if (LocalKitPane.current?.isTwoColumn == true) {
        type.style(ColumnKeyText, type.kb, 1.3f, type.key.fontWeight!!, -.03f) // kit-ok: 28sb of 07
    } else {
        type.key
    }
    BasicText(text, style = style.copy(color = Kit.colors.on), maxLines = 1)
}

@Composable
private fun OperatorText(text: String) {
    val type = Kit.type
    val style: TextStyle =
        type.style(OperatorSize, type.kb, 1.1f, FontWeight.Medium, -.03f) // kit-ok: 27sb w500 of 04
    BasicText(text, style = style.copy(color = Kit.colors.on), maxLines = 1)
}

/** No ripple: the gray comes at once and fades. An operator has its own gray behind it. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Key(
    onClick: () -> Unit,
    height: Dp,
    modifier: Modifier = Modifier,
    onHold: (() -> Unit)? = null,
    name: String? = null,
    isOperator: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colors = Kit.colors
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val isPressed by interaction.collectIsPressedAsState()
    val pressed by animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = if (isPressed) snap() else kitFade(PressFade),
        label = "key",
    )
    Box(
        modifier = modifier
            .height(height)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                hapticFeedbackEnabled = false,
                onLongClick = onHold?.let {
                    {
                        view.kitHaptic(KitHaptic.Hold)
                        it()
                    }
                },
                onClick = {
                    view.kitHaptic(KitHaptic.Tick)
                    onClick()
                },
            )
            .semantics { if (name != null) contentDescription = name }
            .padding(vertical = if (isOperator) 2.dp else 1.dp)
            .drawBehind {
                val shape = if (isOperator) OperatorShape else KeyShape
                val outline = shape.createOutline(size, layoutDirection, this)
                if (isOperator) {
                    drawOutline(outline, colors.on.copy(alpha = if (colors.isDark) OperatorFillDark else OperatorFill))
                }
                if (pressed > 0f) drawOutline(outline, colors.on.copy(alpha = Pressed * pressed))
            },
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** The table of 04. The amounts of Filter use the page one. */
@Composable
fun keyHeight(isInSheet: Boolean): Dp {
    val window = Kit.window
    return when {
        isInSheet && window.mepet && !window.lebar -> 34.dp
        isInSheet && window.rendah && window.lebar -> 36.dp
        window.rendah -> 40.dp
        window.rapat -> 44.dp
        window.pendek && !isInSheet -> 48.dp
        else -> 54.dp
    }
}

/** [isUp] false = only the button is left. The page sets it (table in 04), the panel moves. */
@Stable
class KeypadState internal constructor(isUp: Boolean) {
    var isUp: Boolean by mutableStateOf(isUp)
}

/** [isUp] is also false when the form opens again at a scroll > 0. */
@Composable
fun rememberKeypadState(isUp: Boolean = true): KeypadState {
    val saved = rememberSaveable { mutableStateOf(isUp) }
    return androidx.compose.runtime.remember { KeypadState(saved.value) }.also { state ->
        SideEffect { saved.value = state.isUp }
    }
}

/** Keys and button at the bottom of a form, with the fade of 24 above them: `KitPage(bottom = { KeypadPanel(...) })`. [button] null = Kurs, which has none.
 * [hasFade] false: what is behind it stays sharp (the envelope of Budget baru). */
@Composable
fun KeypadPanel(
    entry: KitEntry,
    state: KeypadState,
    button: String?,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    hasFade: Boolean = true,
    isCalculatorOrder: Boolean = LocalCalculatorOrder.current,
) {
    val colors = Kit.colors
    val isUp = state.isUp || entry.isCalculating
    val calm = Kit.calm
    val navigation = kitInsets().nav
    val up by animateFloatAsState(if (isUp) 1f else 0f, if (calm) snap() else kitTween(PanelMove), label = "panel")
    val shown by animateFloatAsState(if (isUp) 1f else 0f, if (calm) snap() else kitFade(PanelKeyFade), label = "keys")
    if (LocalKitPane.current?.isTwoColumn == true) {
        KeypadColumn(entry, state, button, onSave, modifier.kitFlush(), enabled, isCalculatorOrder)
        return
    }
    Column(
        modifier = modifier
            .kitFlush()
            .fillMaxWidth()
            .drawBehind { if (hasFade) panelFade(colors.bg) }
            .background(colors.sf, PanelShape)
            .padding(start = KitSize.Side, top = PanelTop, end = KitSize.Side, bottom = PanelTop + navigation),
    ) {
        val hasButton = button != null && !entry.isCalculating
        if (up > 0f) {
            Column(
                Modifier
                    .shownPart { up }
                    .clipToBounds()
                    .graphicsLayer { alpha = shown }
            ) {
                Keypad(entry, isCalculatorOrder = isCalculatorOrder)
                if (hasButton) Spacer(Modifier.height(KeyGap))
            }
        }
        if (hasButton) KitButton(button.orEmpty(), onSave, enabled = enabled)
    }
}

/** The keys in their own column of a dialog: they are always up, on the ground that the column has. */
@Composable
private fun KeypadColumn(
    entry: KitEntry,
    state: KeypadState,
    button: String?,
    onSave: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    isCalculatorOrder: Boolean,
) {
    SideEffect { state.isUp = true }
    val height = if (Kit.window.size.height < SidewaysWindow) {
        ColumnKeyMin
    } else {
        ((Kit.window.size.height - ColumnTaken) / KeyRowCount).coerceIn(ColumnKeyMin, ColumnKeyMax)
    }
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Keypad(entry, keyHeight = height, twoColumn = true, isCalculatorOrder = isCalculatorOrder)
        if (button != null && !entry.isCalculating) {
            Spacer(Modifier.height(ColumnGap))
            KitButton(button, onSave, Modifier.widthIn(max = KitSize.MaxButton), enabled = enabled)
        }
    }
}

private val ColumnTaken = 200.dp
private val ColumnKeyMin = 40.dp
private val SidewaysWindow = 480.dp
private val ColumnKeyMax = 68.dp
private val ColumnGap = 16.dp
private const val KeyRowCount = 4
private const val ColumnKeyText = 28

/** The content above the panel fades out, also behind its round corners. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.panelFade(background: Color) {
    val fade = PanelFade.toPx()
    drawRect(
        brush = Brush.verticalGradient(listOf(Color.Transparent, background), startY = -fade, endY = 0f),
        topLeft = Offset(0f, -fade),
        size = Size(size.width, fade),
    )
    drawRect(background, size = Size(size.width, PanelCorner.toPx()))
}

/** As high as [part] of its content. */
private fun Modifier.shownPart(part: () -> Float): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    layout(placeable.width, (placeable.height * part()).roundToInt()) { placeable.place(0, 0) }
}
