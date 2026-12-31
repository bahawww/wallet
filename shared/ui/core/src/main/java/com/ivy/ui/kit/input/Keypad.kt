package com.ivy.ui.kit.input

import androidx.annotation.StringRes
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitHaptic
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.KitTime
import com.ivy.ui.kit.component.KitButtonBox
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalCalculatorOrder
import com.ivy.ui.kit.frame.LocalKitOverlay
import com.ivy.ui.kit.frame.LocalKitPane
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
private const val SwapMillis = KitTime.Swap
private const val ButtonLabelFade = KitTime.Fade
private const val PanelMove = 360
private const val PanelKeyFade = 200
private const val OperatorSize = 27
private const val DigitsRows = 4
private const val CalcRows = 5
private const val DigitsCols = 3
private const val CalcCols = 4
private const val DigitsOutEnd = .55f
private const val CalcInStart = .15f
private const val OnlyKeyMinScale = .85f

internal data class KeyFrame(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val alpha: Float,
    val scale: Float,
)

/** Total key-area height (keys + gap above the action button) at morph [progress] (0 = digits, 1 = calc). */
internal fun morphAreaHeight(
    digitsKeyHeight: Float,
    calcKeyHeight: Float,
    digitsBottomGap: Float,
    calcBottomGap: Float,
    progress: Float,
): Float = lerp(
    DigitsRows * digitsKeyHeight + digitsBottomGap,
    CalcRows * calcKeyHeight + calcBottomGap,
    progress,
)

/**
 * Matches Compose `Row(Arrangement.spacedBy(gap))` with equal `weight(1f)` columns to the exact pixel,
 * distributing remainder pixels to the first/last columns the same way `RowColumnMeasurementHelper` does.
 */
private fun rowColumnBounds(totalWidth: Float, gap: Float, cols: Int, col: Int): Pair<Float, Float> {
    val totalInt = totalWidth.roundToInt()
    val gapInt = gap.roundToInt()
    val available = (totalInt - (cols - 1) * gapInt).coerceAtLeast(0)
    val base = (available.toFloat() / cols).roundToInt()
    val remainder = available - base * cols
    fun colSize(index: Int): Int = when {
        remainder > 0 && index < remainder -> base + 1
        remainder < 0 && index < -remainder -> base - 1
        else -> base
    }
    var x = 0
    for (i in 0 until col) {
        x += colSize(i) + gapInt
    }
    return x.toFloat() to colSize(col).toFloat()
}

internal fun morphSharedKey(
    totalWidth: Float,
    gap: Float,
    digitsKeyHeight: Float,
    calcKeyHeight: Float,
    digitsRow: Int,
    digitsCol: Int,
    calcRow: Int,
    calcCol: Int,
    progress: Float,
): KeyFrame {
    val (dX, dW) = rowColumnBounds(totalWidth, gap, DigitsCols, digitsCol)
    val (cX, cW) = rowColumnBounds(totalWidth, gap, CalcCols, calcCol)
    val gridH = lerp(DigitsRows * digitsKeyHeight, CalcRows * calcKeyHeight, progress)
    val dFromBottom = (DigitsRows - digitsRow) * digitsKeyHeight
    val cFromBottom = (CalcRows - calcRow) * calcKeyHeight
    return KeyFrame(
        x = lerp(dX, cX, progress),
        y = gridH - lerp(dFromBottom, cFromBottom, progress),
        width = lerp(dW, cW, progress),
        height = lerp(digitsKeyHeight, calcKeyHeight, progress),
        alpha = 1f,
        scale = 1f,
    )
}

internal fun morphCalcOnlyKey(
    totalWidth: Float,
    gap: Float,
    digitsKeyHeight: Float,
    calcKeyHeight: Float,
    calcRow: Int,
    calcCol: Int,
    progress: Float,
): KeyFrame {
    val (cX, cW) = rowColumnBounds(totalWidth, gap, CalcCols, calcCol)
    val gridH = lerp(DigitsRows * digitsKeyHeight, CalcRows * calcKeyHeight, progress)
    return KeyFrame(
        x = cX,
        y = gridH - (CalcRows - calcRow) * calcKeyHeight,
        width = cW,
        height = calcKeyHeight,
        alpha = ((progress - CalcInStart) / (1f - CalcInStart)).coerceIn(0f, 1f),
        scale = lerp(OnlyKeyMinScale, 1f, progress),
    )
}

internal fun morphDigitsOnlyKey(
    totalWidth: Float,
    gap: Float,
    digitsKeyHeight: Float,
    calcKeyHeight: Float,
    digitsRow: Int,
    digitsCol: Int,
    progress: Float,
): KeyFrame {
    val (dX, dW) = rowColumnBounds(totalWidth, gap, DigitsCols, digitsCol)
    val gridH = lerp(DigitsRows * digitsKeyHeight, CalcRows * calcKeyHeight, progress)
    return KeyFrame(
        x = dX,
        y = gridH - (DigitsRows - digitsRow) * digitsKeyHeight,
        width = dW,
        height = digitsKeyHeight,
        alpha = (1f - progress / DigitsOutEnd).coerceIn(0f, 1f),
        scale = lerp(1f, OnlyKeyMinScale, progress),
    )
}

internal enum class KeyKind { Shared, DigitsOnly, CalcOnly }

internal class MorphKeyCell(
    val key: String,
    val kind: KeyKind,
    val frame: KeyFrame,
    val enabled: Boolean,
)

private class MorphKeyDef(
    val id: String,
    val kind: KeyKind,
    val dRow: Int,
    val dCol: Int,
    val cRow: Int,
    val cCol: Int,
)

internal fun isMorphKeyIncluded(kind: KeyKind, includeDigitsOnly: Boolean, includeCalcOnly: Boolean): Boolean =
    when (kind) {
        KeyKind.Shared -> true
        KeyKind.DigitsOnly -> includeDigitsOnly
        KeyKind.CalcOnly -> includeCalcOnly
    }

internal fun isMorphKeyEnabled(kind: KeyKind, isCalculating: Boolean, isInteractive: Boolean): Boolean =
    isInteractive && when (kind) {
        KeyKind.Shared -> true
        KeyKind.DigitsOnly -> !isCalculating
        KeyKind.CalcOnly -> isCalculating
    }

@Suppress("LongParameterList")
internal fun morphKeyFrames(
    totalWidth: Float,
    gap: Float,
    digitsKeyHeight: Float,
    calcKeyHeight: Float,
    isCalculatorOrder: Boolean,
    hasDecimals: Boolean,
    isCalculating: Boolean,
    progress: Float,
    isInteractive: Boolean = true,
    isRtl: Boolean = false,
): List<MorphKeyCell> {
    val includeDigitsOnly = !isCalculating || progress < 1f
    val includeCalcOnly = isCalculating || progress > 0f
    val rows = digitRows(isCalculatorOrder)
    val defs = buildList {
        add(MorphKeyDef("clear", KeyKind.CalcOnly, 0, 0, 0, 0))
        add(MorphKeyDef("open", KeyKind.CalcOnly, 0, 0, 0, 1))
        add(MorphKeyDef("close", KeyKind.CalcOnly, 0, 0, 0, 2))
        add(MorphKeyDef("div", KeyKind.CalcOnly, 0, 0, 0, 3))
        rows.forEachIndexed { r, row ->
            row.forEachIndexed { c, digit ->
                add(MorphKeyDef("digit-$digit", KeyKind.Shared, r, c, r + 1, c))
            }
        }
        add(MorphKeyDef("op-×", KeyKind.CalcOnly, 0, 0, 1, 3))
        add(MorphKeyDef("op-\u2212", KeyKind.CalcOnly, 0, 0, 2, 3))
        add(MorphKeyDef("op-+", KeyKind.CalcOnly, 0, 0, 3, 3))
        if (hasDecimals) {
            add(MorphKeyDef("mark", KeyKind.Shared, 3, 0, 4, 0))
        } else {
            add(MorphKeyDef("000", KeyKind.DigitsOnly, 3, 0, 4, 0))
            add(MorphKeyDef("mark-calc", KeyKind.CalcOnly, 0, 0, 4, 0))
        }
        add(MorphKeyDef("digit-0", KeyKind.Shared, 3, 1, 4, 1))
        add(MorphKeyDef("bksp", KeyKind.Shared, 3, 2, 4, 2))
        add(MorphKeyDef("eq", KeyKind.CalcOnly, 0, 0, 4, 3))
    }
    return defs
        .filter { isMorphKeyIncluded(it.kind, includeDigitsOnly, includeCalcOnly) }
        .map { def ->
            val raw = when (def.kind) {
                KeyKind.Shared -> morphSharedKey(
                    totalWidth = totalWidth,
                    gap = gap,
                    digitsKeyHeight = digitsKeyHeight,
                    calcKeyHeight = calcKeyHeight,
                    digitsRow = def.dRow,
                    digitsCol = def.dCol,
                    calcRow = def.cRow,
                    calcCol = def.cCol,
                    progress = progress,
                )
                KeyKind.DigitsOnly -> morphDigitsOnlyKey(
                    totalWidth = totalWidth,
                    gap = gap,
                    digitsKeyHeight = digitsKeyHeight,
                    calcKeyHeight = calcKeyHeight,
                    digitsRow = def.dRow,
                    digitsCol = def.dCol,
                    progress = progress,
                )
                KeyKind.CalcOnly -> morphCalcOnlyKey(
                    totalWidth = totalWidth,
                    gap = gap,
                    digitsKeyHeight = digitsKeyHeight,
                    calcKeyHeight = calcKeyHeight,
                    calcRow = def.cRow,
                    calcCol = def.cCol,
                    progress = progress,
                )
            }
            val x = if (isRtl) totalWidth - raw.x - raw.width else raw.x
            MorphKeyCell(
                key = def.id,
                kind = def.kind,
                frame = raw.copy(x = x),
                enabled = isMorphKeyEnabled(def.kind, isCalculating, isInteractive),
            )
        }
}

private class MorphKeySpec(
    val id: String,
    val kind: KeyKind,
    val digitsRow: Int,
    val digitsCol: Int,
    val calcRow: Int,
    val calcCol: Int,
    val onClick: () -> Unit,
    val onHold: (() -> Unit)? = null,
    val name: String? = null,
    val isOperator: Boolean = false,
    val content: @Composable () -> Unit,
) {
    fun frame(
        totalWidth: Float,
        gap: Float,
        digitsKeyHeight: Float,
        calcKeyHeight: Float,
        progress: Float,
    ): KeyFrame = when (kind) {
        KeyKind.Shared -> morphSharedKey(
            totalWidth = totalWidth,
            gap = gap,
            digitsKeyHeight = digitsKeyHeight,
            calcKeyHeight = calcKeyHeight,
            digitsRow = digitsRow,
            digitsCol = digitsCol,
            calcRow = calcRow,
            calcCol = calcCol,
            progress = progress,
        )
        KeyKind.DigitsOnly -> morphDigitsOnlyKey(
            totalWidth = totalWidth,
            gap = gap,
            digitsKeyHeight = digitsKeyHeight,
            calcKeyHeight = calcKeyHeight,
            digitsRow = digitsRow,
            digitsCol = digitsCol,
            progress = progress,
        )
        KeyKind.CalcOnly -> morphCalcOnlyKey(
            totalWidth = totalWidth,
            gap = gap,
            digitsKeyHeight = digitsKeyHeight,
            calcKeyHeight = calcKeyHeight,
            calcRow = calcRow,
            calcCol = calcCol,
            progress = progress,
        )
    }

    fun isEnabled(isCalculating: Boolean, isInteractive: Boolean): Boolean =
        isMorphKeyEnabled(kind, isCalculating, isInteractive)
}

/**
 * The keys of [entry]; while it calculates, the calculator in the same place and height with "Pakai" ([onUse]).
 * [hasUse] false = without it (Filter): each result counts at once.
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
    KeypadBody(
        entry = entry,
        modifier = modifier,
        keyHeight = keyHeight,
        twoColumn = twoColumn,
        isCalculatorOrder = isCalculatorOrder,
        hasUse = hasUse,
        onUse = rememberUseAction(entry, onUse),
    )
}

@Composable
private fun rememberUseAction(entry: KitEntry, onUse: () -> Unit): () -> Unit {
    val overlay = LocalKitOverlay.current
    val invalid = stringResource(R.string.k3_input_calc_invalid)
    val empty = stringResource(R.string.k3_input_need_number)
    return {
        when (entry.useError(allowsZero = false)) {
            R.string.k3_input_calc_invalid -> overlay.show(KitToast(invalid, isError = true))
            R.string.k3_input_need_number -> overlay.show(KitToast(empty, isError = true))
            else -> if (entry.calculate(false)) onUse()
        }
    }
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

private fun calculatorKeyHeight(keyHeight: Dp, twoColumn: Boolean, isLow: Boolean): Dp = when {
    // The dialog of a tablet sends its own height: five rows in the place of four
    twoColumn -> keyHeight * .8f
    isLow -> CalculatorKeyLow
    else -> CalculatorKey
}

/** [onUse] decides itself what happens with the result. [saveButton] keeps one button whose label fades to "Pakai". */
@Composable
internal fun KeypadBody(
    entry: KitEntry,
    keyHeight: Dp,
    isCalculatorOrder: Boolean,
    hasUse: Boolean,
    onUse: () -> Unit,
    modifier: Modifier = Modifier,
    buttonModifier: Modifier = Modifier,
    twoColumn: Boolean = false,
    saveButton: String? = null,
    onSave: () -> Unit = {},
    saveEnabled: Boolean = true,
    saveGap: Dp = KeyGap,
    calcGap: Dp = UseGap,
) {
    val calcKeyHeight = calculatorKeyHeight(keyHeight, twoColumn, Kit.window.rendah)
    val progress = animateFloatAsState(
        targetValue = if (entry.isCalculating) 1f else 0f,
        animationSpec = if (Kit.calm) snap() else kitTween(SwapMillis),
        label = "keypadMorph",
    )
    val hasButton = saveButton != null
    val hasUseButton = hasButton && hasUse
    KitHoldTime {
        Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            KeypadMorphGrid(
                entry = entry,
                keyHeight = keyHeight,
                calcKeyHeight = calcKeyHeight,
                isCalculatorOrder = isCalculatorOrder,
                bottomGap = if (hasButton) saveGap else 0.dp,
                calcBottomGap = if (hasUseButton) calcGap else 0.dp,
                progress = { progress.value },
            )
            if (hasButton) {
                KeypadActionButton(
                    isCalculating = entry.isCalculating,
                    saveLabel = saveButton,
                    useLabel = stringResource(R.string.k3_common_use),
                    saveEnabled = saveEnabled,
                    onSave = onSave,
                    onUse = onUse,
                    modifier = buttonModifier,
                )
            }
        }
    }
}

@Composable
private fun KeypadActionButton(
    isCalculating: Boolean,
    saveLabel: String,
    useLabel: String,
    saveEnabled: Boolean,
    onSave: () -> Unit,
    onUse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val labelProgress = animateFloatAsState(
        targetValue = if (isCalculating) 1f else 0f,
        animationSpec = if (Kit.calm) snap() else kitFade(ButtonLabelFade),
        label = "keypadButtonLabel",
    )
    KitButtonBox(
        onClick = { if (isCalculating) onUse() else onSave() },
        modifier = modifier,
        enabled = if (isCalculating) true else saveEnabled,
    ) { ink ->
        val style = Kit.type.button.copy(color = ink, textAlign = TextAlign.Center)
        Box(contentAlignment = Alignment.Center) {
            BasicText(
                text = saveLabel,
                modifier = Modifier
                    .graphicsLayer { alpha = (1f - labelProgress.value).coerceIn(0f, 1f) }
                    .then(if (isCalculating) Modifier.clearAndSetSemantics {} else Modifier),
                style = style,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            BasicText(
                text = useLabel,
                modifier = Modifier
                    .graphicsLayer { alpha = labelProgress.value.coerceIn(0f, 1f) }
                    .then(if (isCalculating) Modifier else Modifier.clearAndSetSemantics {}),
                style = style,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun KeypadMorphGrid(
    entry: KitEntry,
    keyHeight: Dp,
    calcKeyHeight: Dp,
    isCalculatorOrder: Boolean,
    bottomGap: Dp,
    calcBottomGap: Dp,
    progress: () -> Float,
    modifier: Modifier = Modifier,
    isInteractive: Boolean = true,
) {
    val specs = rememberMorphKeys(entry, isCalculatorOrder)
    val isCalculating = entry.isCalculating
    val includeDigitsOnly by remember(isCalculating, progress) {
        derivedStateOf { !isCalculating || progress() < 1f }
    }
    val includeCalcOnly by remember(isCalculating, progress) {
        derivedStateOf { isCalculating || progress() > 0f }
    }
    val visibleSpecs = specs.filter { isMorphKeyIncluded(it.kind, includeDigitsOnly, includeCalcOnly) }
    Layout(
        modifier = modifier.fillMaxWidth().clipToBounds(),
        content = {
            visibleSpecs.forEach { spec ->
                key(spec.id) {
                    val enabled = spec.isEnabled(isCalculating, isInteractive)
                    val z = when {
                        !enabled -> 0f
                        spec.kind == KeyKind.Shared -> 2f
                        else -> 1f
                    }
                    Key(
                        onClick = spec.onClick,
                        modifier = Modifier.zIndex(z),
                        visualModifier = Modifier.graphicsLayer {
                            val p = progress()
                            val alpha = when (spec.kind) {
                                KeyKind.Shared -> 1f
                                KeyKind.DigitsOnly -> (1f - p / DigitsOutEnd).coerceIn(0f, 1f)
                                KeyKind.CalcOnly -> ((p - CalcInStart) / (1f - CalcInStart)).coerceIn(0f, 1f)
                            }
                            val scale = when (spec.kind) {
                                KeyKind.Shared -> 1f
                                KeyKind.DigitsOnly -> lerp(1f, OnlyKeyMinScale, p)
                                KeyKind.CalcOnly -> lerp(OnlyKeyMinScale, 1f, p)
                            }
                            this.alpha = alpha
                            this.scaleX = scale
                            this.scaleY = scale
                        },
                        onHold = spec.onHold,
                        name = spec.name,
                        isOperator = spec.isOperator,
                        enabled = enabled,
                        content = spec.content,
                    )
                }
            }
        },
    ) { measurables, constraints ->
        val p = progress()
        val width = constraints.maxWidth
        val gap = KeyGap.toPx()
        val dH = keyHeight.toPx()
        val cH = calcKeyHeight.toPx()
        val areaH = morphAreaHeight(dH, cH, bottomGap.toPx(), calcBottomGap.toPx(), p).roundToInt()
        val frames = visibleSpecs.map { it.frame(width.toFloat(), gap, dH, cH, p) }
        val placeables = measurables.mapIndexed { index, measurable ->
            val f = frames[index]
            val w = f.width.roundToInt().coerceAtLeast(0)
            val h = f.height.roundToInt().coerceAtLeast(0)
            measurable.measure(Constraints.fixed(w, h))
        }
        layout(width, areaH) {
            placeables.forEachIndexed { index, placeable ->
                val f = frames[index]
                val x = if (layoutDirection == LayoutDirection.Rtl) {
                    (width - f.x - f.width).roundToInt()
                } else {
                    f.x.roundToInt()
                }
                placeable.place(x, f.y.roundToInt())
            }
        }
    }
}

@Composable
private fun rememberMorphKeys(entry: KitEntry, isCalculatorOrder: Boolean): List<MorphKeySpec> {
    val mark = decimalMark()
    val deleteName = stringResource(R.string.k3_input_key_delete)
    val decimalName = stringResource(R.string.k3_input_key_decimal)
    val openName = stringResource(R.string.k3_input_calc_open)
    val closeName = stringResource(R.string.k3_input_calc_close)
    val divideName = stringResource(R.string.k3_input_calc_divide)
    val multiplyName = stringResource(R.string.k3_input_calc_multiply)
    val minusName = stringResource(R.string.k3_input_calc_minus)
    val plusName = stringResource(R.string.k3_input_calc_plus)
    val equalsName = stringResource(R.string.k3_input_calc_equals)
    val hasDecimals = entry.hasDecimals
    val rows = digitRows(isCalculatorOrder)
    val signs = listOf(
        Triple('×', multiplyName, 1),
        Triple('\u2212', minusName, 2),
        Triple('+', plusName, 3),
    )
    return buildList {
        // Calculator top row
        add(calcKey("clear", 0, 0, { entry.press(KitKey.Clear) }) { KeyText("C") })
        add(calcKey("open", 0, 1, { entry.press(KitKey.Operator('(')) }, openName) { KeyText("(") })
        add(calcKey("close", 0, 2, { entry.press(KitKey.Operator(')')) }, closeName) { KeyText(")") })
        add(operatorSpec("div", 0, 3, entry, '÷', divideName))
        // Shared digits 1..9 and right-side operators
        rows.forEachIndexed { r, row ->
            row.forEachIndexed { c, digit ->
                add(
                    MorphKeySpec(
                        id = "digit-$digit",
                        kind = KeyKind.Shared,
                        digitsRow = r,
                        digitsCol = c,
                        calcRow = r + 1,
                        calcCol = c,
                        onClick = { entry.press(KitKey.Digits(digit)) },
                        content = { KeyText(digit) },
                    )
                )
            }
        }
        signs.forEach { (sign, name, calcRow) ->
            add(operatorSpec("op-$sign", calcRow, 3, entry, sign, name))
        }
        // Bottom-left: shared decimal mark when entry has decimals, otherwise "000" fades out and mark fades in
        if (hasDecimals) {
            add(
                MorphKeySpec(
                    id = "mark",
                    kind = KeyKind.Shared,
                    digitsRow = 3,
                    digitsCol = 0,
                    calcRow = 4,
                    calcCol = 0,
                    onClick = { entry.press(KitKey.Decimal) },
                    name = decimalName,
                    content = { KeyText(mark) },
                )
            )
        } else {
            add(
                MorphKeySpec(
                    id = "000",
                    kind = KeyKind.DigitsOnly,
                    digitsRow = 3,
                    digitsCol = 0,
                    calcRow = 4,
                    calcCol = 0,
                    onClick = { entry.press(KitKey.Digits("000")) },
                    onHold = { entry.press(KitKey.Decimal) },
                    content = { KeyText("000") },
                )
            )
            add(calcKey("mark-calc", 4, 0, { entry.press(KitKey.Decimal) }, decimalName) { KeyText(mark) })
        }
        // Bottom shared 0 and backspace
        add(
            MorphKeySpec(
                id = "digit-0",
                kind = KeyKind.Shared,
                digitsRow = 3,
                digitsCol = 1,
                calcRow = 4,
                calcCol = 1,
                onClick = { entry.press(KitKey.Digits("0")) },
                content = { KeyText("0") },
            )
        )
        add(
            MorphKeySpec(
                id = "bksp",
                kind = KeyKind.Shared,
                digitsRow = 3,
                digitsCol = 2,
                calcRow = 4,
                calcCol = 2,
                onClick = { entry.press(KitKey.Backspace) },
                onHold = { entry.press(KitKey.Clear) },
                name = deleteName,
                content = { BackspaceIcon() },
            )
        )
        // Bottom-right equals
        add(
            calcKey("eq", 4, 3, { entry.press(KitKey.Equals) }, equalsName, isOperator = true) {
                OperatorText("=")
            }
        )
    }
}

private fun calcKey(
    id: String,
    row: Int,
    col: Int,
    onClick: () -> Unit,
    name: String? = null,
    isOperator: Boolean = false,
    content: @Composable () -> Unit,
): MorphKeySpec = MorphKeySpec(
    id = id,
    kind = KeyKind.CalcOnly,
    digitsRow = 0,
    digitsCol = 0,
    calcRow = row,
    calcCol = col,
    onClick = onClick,
    name = name,
    isOperator = isOperator,
    content = content,
)

private fun operatorSpec(
    id: String,
    row: Int,
    col: Int,
    entry: KitEntry,
    sign: Char,
    name: String,
): MorphKeySpec = calcKey(id, row, col, { entry.press(KitKey.Operator(sign)) }, name, isOperator = true) {
    OperatorText(sign.toString())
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
                    Key({ onDigit(digit.toInt()) }, Modifier.weight(1f).height(height)) { KeyText(digit) }
                }
            }
        }
        KeyRow {
            Spacer(Modifier.weight(1f))
            Key({ onDigit(0) }, Modifier.weight(1f).height(height)) { KeyText("0") }
            Key(
                onClick = onDelete,
                modifier = Modifier.weight(1f).height(height),
                name = stringResource(R.string.k3_input_key_delete),
            ) {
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
private fun KeyRow(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(KeyGap), content = content)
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
    modifier: Modifier = Modifier,
    visualModifier: Modifier = Modifier,
    onHold: (() -> Unit)? = null,
    name: String? = null,
    isOperator: Boolean = false,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colors = Kit.colors
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val rawPressed by interaction.collectIsPressedAsState()
    val isPressed = enabled && rawPressed
    val pressed = animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = if (isPressed) snap() else kitFade(PressFade),
        label = "key",
    )
    // Leaving keys have no combinedClickable node at all so they never capture touches, focus, or TalkBack stops.
    val hitModifier = if (enabled) {
        Modifier
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                enabled = true,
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
    } else {
        Modifier.clearAndSetSemantics {}
    }
    Box(
        modifier = modifier.then(hitModifier),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = visualModifier
                .matchParentSize()
                .padding(vertical = if (isOperator) 2.dp else 1.dp)
                .drawBehind {
                    val shape = if (isOperator) OperatorShape else KeyShape
                    val outline = shape.createOutline(size, layoutDirection, this)
                    if (isOperator) {
                        val fillAlpha = if (colors.isDark) OperatorFillDark else OperatorFill
                        drawOutline(outline, colors.on.copy(alpha = fillAlpha))
                    }
                    if (pressed.value > 0f) drawOutline(outline, colors.on.copy(alpha = Pressed * pressed.value))
                },
            contentAlignment = Alignment.Center,
        ) { content() }
    }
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
    private var _isUp: Boolean by mutableStateOf(isUp)
    internal var onRaise: (() -> Unit)? = null

    var isUp: Boolean
        get() = _isUp
        set(value) {
            _isUp = value
            if (value) onRaise?.invoke()
        }
}

/**
 * Bottom inset space for [KeypadPanel] when the phone keyboard ([imePx]) and keypad ([keysPx]) trade places.
 * Never double-stacks IME and keypad height and never leaves an empty gap beneath the panel.
 */
internal fun keypadPanelBottomPadding(
    navigationPx: Int,
    imePx: Int,
    keysPx: Int,
): Int = maxOf(navigationPx, imePx - keysPx)

/** [isUp] is also false when the form opens again at a scroll > 0. */
@Composable
fun rememberKeypadState(isUp: Boolean = true): KeypadState {
    val saved = rememberSaveable { mutableStateOf(isUp) }
    return remember { KeypadState(saved.value) }.also { state ->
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
    val ime = WindowInsets.ime
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    DisposableEffect(state, focusManager, keyboard) {
        state.onRaise = {
            keyboard?.hide()
            focusManager.clearFocus(force = true)
        }
        onDispose { state.onRaise = null }
    }
    if (LocalKitPane.current?.isTwoColumn == true) {
        KeypadColumn(entry, button, onSave, modifier.kitFlush(), enabled, isCalculatorOrder)
        return
    }
    val wasUp = remember { mutableStateOf(isUp) }
    LaunchedEffect(isUp) {
        if (isUp && !wasUp.value) {
            keyboard?.hide()
            focusManager.clearFocus(force = true)
        }
        wasUp.value = isUp
    }
    val up = animateFloatAsState(if (isUp) 1f else 0f, if (calm) snap() else kitTween(PanelMove), label = "panel")
    val shown = animateFloatAsState(if (isUp) 1f else 0f, if (calm) snap() else kitFade(PanelKeyFade), label = "keys")
    val morph = animateFloatAsState(
        targetValue = if (entry.isCalculating) 1f else 0f,
        animationSpec = if (calm) snap() else kitTween(SwapMillis),
        label = "keypadMorph",
    )
    val hasButton = button != null
    val keyH = keyHeight(isInSheet = false)
    val calcH = calculatorKeyHeight(keyH, twoColumn = false, isLow = Kit.window.rendah)
    val onUse = rememberUseAction(entry) {}
    KitHoldTime {
        Layout(
            modifier = modifier
                .kitFlush()
                .fillMaxWidth()
                .drawBehind { if (hasFade) panelFade(colors.bg) }
                .background(colors.sf, PanelShape)
                .padding(start = KitSize.Side, top = PanelTop, end = KitSize.Side),
            content = {
                KeypadMorphGrid(
                    entry = entry,
                    keyHeight = keyH,
                    calcKeyHeight = calcH,
                    isCalculatorOrder = isCalculatorOrder,
                    bottomGap = if (hasButton) KeyGap else 0.dp,
                    calcBottomGap = if (hasButton) UseGap else 0.dp,
                    progress = { morph.value },
                    isInteractive = isUp,
                    modifier = Modifier
                        .shownPart { up.value }
                        .clipToBounds()
                        .graphicsLayer { alpha = shown.value }
                        .then(if (isUp) Modifier else Modifier.clearAndSetSemantics {}),
                )
                if (hasButton) {
                    KeypadActionButton(
                        isCalculating = entry.isCalculating,
                        saveLabel = button,
                        useLabel = stringResource(R.string.k3_common_use),
                        saveEnabled = enabled,
                        onSave = onSave,
                        onUse = onUse,
                    )
                }
            },
        ) { measurables, constraints ->
            val keysPlaceable = measurables[0].measure(constraints.copy(minHeight = 0))
            val buttonPlaceable = measurables.getOrNull(1)?.measure(constraints.copy(minHeight = 0))
            val buttonH = buttonPlaceable?.height ?: 0
            val padBottom = PanelTop.roundToPx() + keypadPanelBottomPadding(
                navigationPx = navigation.roundToPx(),
                imePx = ime.getBottom(this),
                keysPx = keysPlaceable.height,
            )
            val totalH = keysPlaceable.height + buttonH + padBottom
            layout(constraints.maxWidth, totalH) {
                if (keysPlaceable.height > 0) keysPlaceable.place(0, 0)
                buttonPlaceable?.place(0, keysPlaceable.height)
            }
        }
    }
}

/** The keys in their own column of a dialog: they are always up, on the ground that the column has. */
@Composable
private fun KeypadColumn(
    entry: KitEntry,
    button: String?,
    onSave: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    isCalculatorOrder: Boolean,
) {
    val height = if (Kit.window.size.height < SidewaysWindow) {
        ColumnKeyMin
    } else {
        ((Kit.window.size.height - ColumnTaken) / KeyRowCount).coerceIn(ColumnKeyMin, ColumnKeyMax)
    }
    KeypadBody(
        entry = entry,
        keyHeight = height,
        isCalculatorOrder = isCalculatorOrder,
        hasUse = true,
        onUse = rememberUseAction(entry) {},
        modifier = modifier.fillMaxWidth(),
        twoColumn = true,
        saveButton = button,
        onSave = onSave,
        saveEnabled = enabled,
        saveGap = ColumnGap,
        calcGap = ColumnGap,
        buttonModifier = Modifier.widthIn(max = KitSize.MaxButton),
    )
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

/** As high as [part] of its content. Skips placing when 0 so hidden keys take no space or draw cost. */
private fun Modifier.shownPart(part: () -> Float): Modifier = layout { measurable, constraints ->
    val p = part()
    val placeable = measurable.measure(constraints)
    val height = (placeable.height * p).roundToInt()
    layout(placeable.width, height) { if (height > 0) placeable.place(0, 0) }
}
