package com.ivy.ui.kit.input

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitHaptic
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.component.BigNumber
import com.ivy.ui.kit.component.BigPlace
import com.ivy.ui.kit.component.BigUnit
import com.ivy.ui.kit.component.KitPill
import com.ivy.ui.kit.component.KitPillSize
import com.ivy.ui.kit.component.kitPressScale
import com.ivy.ui.kit.frame.BarIcon
import com.ivy.ui.kit.frame.KitSheet
import com.ivy.ui.kit.frame.LocalAmountsHidden
import com.ivy.ui.kit.frame.LocalCalculatorOrder
import com.ivy.ui.kit.kitHaptic
import com.ivy.ui.kit.model.KitEntry

private val NumberTop = 6.dp
private val NumberBottom = 18.dp
private val ShortcutSpace = 14.dp
private val ShortcutGap = 8.dp
private val SignCircle = 40.dp
private val CalculatorIcon = 23.dp
private const val SignSize = 24

/** A pill below the number, "2.500": [onClick] saves at once. */
@Immutable
class AmountShortcut(val label: String, val onClick: () -> Unit)

/** What the title says in place of its own, as long as the number is [text]. */
@Immutable
private class Missing(@StringRes val message: Int, val text: String)

/**
 * [entry] = `rememberKitEntry(value, currency, decimals, replaces = true)`. [onSave] gets the value; nothing typed = the old one, unrounded.
 * [action] stands left of ± and the calculator: "Ambil", the trash of a rate. [above] = below the title (Segmented of a transaction),
 * [below] = below the number (free money of a goal, "Sisa GoPay"): with it the 18 below the number is gone, it brings its own space.
 * The sheet never closes itself: the page stops composing it after [onSave], or keeps it when the amount is too much. [isMissing] = title "Isi angkanya dulu", for a snapshot.
 */
@Composable
fun AmountSheet(
    title: String,
    entry: KitEntry,
    onSave: (Double) -> Unit,
    onDismiss: () -> Unit,
    ok: String = stringResource(R.string.k3_common_save),
    allowsZero: Boolean = false,
    allowsMinus: Boolean = false,
    shortcuts: List<AmountShortcut> = emptyList(),
    isMissing: Boolean = false,
    action: @Composable RowScope.() -> Unit = {},
    above: @Composable ColumnScope.() -> Unit = {},
    below: @Composable ColumnScope.() -> Unit = {},
) {
    val view = LocalView.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        keyboard?.hide()
        focusManager.clearFocus(force = true)
    }
    var missing by remember {
        mutableStateOf(if (isMissing) Missing(R.string.k3_input_need_number, entry.text) else null)
    }
    LaunchedEffect(entry.text) {
        if (missing?.text != entry.text) missing = null
    }
    fun ask(@StringRes message: Int) {
        missing = Missing(message, entry.text)
        view.kitHaptic(KitHaptic.Reject)
    }
    // The drafts of the kit and TalkBack know the sheet by this title
    val shown = missing?.let { stringResource(it.message) } ?: title
    KitSheet(
        title = shown,
        onDismiss = onDismiss,
        action = {
            action()
            if (allowsMinus) SignKey(entry)
            BarIcon(
                icon = R.drawable.kit_b_calc,
                description = stringResource(R.string.k3_input_calculator),
                onClick = { entry.toggleCalculator() },
                size = CalculatorIcon,
                isOn = entry.isCalculating,
            )
        },
    ) {
        above()
        SheetNumber(entry)
        // With pills 14 above them and 14 below, in the place of the 18
        BelowNumber(below, gap = if (shortcuts.isEmpty()) NumberBottom else ShortcutSpace)
        if (shortcuts.isNotEmpty()) Shortcuts(shortcuts)
        KeypadBody(
            entry = entry,
            keyHeight = keyHeight(isInSheet = true),
            isCalculatorOrder = LocalCalculatorOrder.current,
            hasUse = true,
            saveButton = ok,
            onSave = {
                val value = entry.value
                val error = entry.useError(allowsZero)
                if (value == null || error != null) {
                    ask(error ?: R.string.k3_input_calc_invalid)
                } else {
                    onSave(value)
                }
            },
            onUse = {
                val error = entry.useError(allowsZero)
                if (error != null) ask(error) else entry.calculate(false)
            },
        )
    }
}

/** The number without a label: BigNumber keeps room for one, which is cut off here. */
@Composable
private fun SheetNumber(entry: KitEntry) {
    val measurer = rememberTextMeasurer()
    val hero = Kit.type.hero
    val height = with(LocalDensity.current) { measurer.measure("0", hero, maxLines = 1).size.height.toDp() }
    // Hide saldo covers the old number until the first key
    val isCovered = LocalAmountsHidden.current && !entry.isTouched
    Box(
        Modifier
            .fillMaxWidth()
            .height(NumberTop + height)
            .clipToBounds()
    ) {
        BigNumber(
            value = entry.value ?: 0.0,
            label = "",
            modifier = Modifier.wrapContentHeight(Alignment.Top, unbounded = true),
            currency = entry.currency,
            unit = BigUnit.Symbol,
            place = BigPlace.Sheet,
            top = NumberTop,
            bottom = 0.dp,
            typed = entry.text.takeUnless { isCovered },
        )
    }
}

/** [gap] when nothing stands below the number. */
@Composable
private fun BelowNumber(content: @Composable ColumnScope.() -> Unit, gap: Dp) {
    Layout(content = { Column(Modifier.fillMaxWidth(), content = content) }) { measurables, constraints ->
        val placeable = measurables.single().measure(constraints.copy(minHeight = 0))
        val height = if (placeable.height == 0) gap.roundToPx() else placeable.height
        layout(placeable.width, height) { placeable.place(0, 0) }
    }
}

@Composable
private fun Shortcuts(shortcuts: List<AmountShortcut>) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ShortcutGap, Alignment.CenterHorizontally),
    ) {
        shortcuts.forEach { KitPill(it.label, it.onClick, size = KitPillSize.Big) }
    }
    Spacer(Modifier.height(ShortcutSpace))
}

/** ±: lit while the number is a minus. Its place stays during the calculator. */
@Composable
private fun SignKey(entry: KitEntry) {
    val colors = Kit.colors
    val name = stringResource(R.string.k3_input_sign)
    val interaction = remember { MutableInteractionSource() }
    val isShown = !entry.isCalculating
    Box(
        modifier = Modifier
            .size(KitSize.Touch)
            .alpha(if (isShown) 1f else 0f)
            .kitPressScale(interaction)
            .clickable(interaction, indication = null, enabled = isShown, role = Role.Button) { entry.flipSign() }
            .semantics {
                contentDescription = name
                selected = entry.isNegative
            },
        contentAlignment = Alignment.Center,
    ) {
        if (entry.isNegative) Box(Modifier.size(SignCircle).background(colors.sf, CircleShape))
        val type = Kit.type
        BasicText(
            text = "±",
            style = type.style(SignSize, type.kb, 1f, FontWeight.Medium, -.03f) // kit-ok: 24 key w500 of 04
                .copy(color = colors.on),
            maxLines = 1,
        )
    }
}
