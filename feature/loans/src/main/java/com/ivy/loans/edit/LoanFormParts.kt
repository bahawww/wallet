package com.ivy.loans.edit

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.kit.component.BigNumber
import com.ivy.ui.kit.component.BigPlace
import com.ivy.ui.kit.component.BigUnit
import com.ivy.ui.kit.component.bottom
import com.ivy.ui.kit.component.top
import com.ivy.ui.kit.frame.BarIcon
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalAmountsHidden
import com.ivy.ui.kit.frame.LocalKitOverlay
import com.ivy.ui.kit.input.KeypadPanel
import com.ivy.ui.kit.input.KeypadState
import com.ivy.ui.kit.input.keyHeight
import com.ivy.ui.kit.input.toggleCalculator
import com.ivy.ui.kit.model.KitEntry
import com.ivy.ui.kit.model.KitKey

/** Names of MissingField. */
internal const val MissingAmount = "amount"
internal const val MissingName = "name"
internal const val MissingAccount = "account"

internal val FormRowHeight = 54.dp
private val CalculatorIcon = 23.dp
private val ScrollToLower = 14.dp
private const val KeyRows = 4
private val KeySpaces = 32.dp

/** A form of a loan: the bar with the calculator, the rows and the keys with "Simpan". */
@Composable
internal fun LoanFormPage(
    title: String,
    entry: KitEntry,
    keypad: KeypadState,
    scroll: LazyListState,
    onBack: () -> Unit,
    onSave: () -> Unit,
    /** "Hapus catatan" of a saved record. */
    onDelete: (() -> Unit)?,
    content: LazyListScope.() -> Unit,
) {
    val keysHeight = keyHeight(isInSheet = false) * KeyRows + KeySpaces
    KitPage(
        bar = {
            KitBar(title = title, onBack = onBack) {
                BarIcon(
                    icon = R.drawable.kit_b_calc,
                    description = stringResource(R.string.k3_input_calculator),
                    onClick = {
                        keypad.isUp = true
                        entry.toggleCalculator()
                    },
                    size = CalculatorIcon,
                    isOn = entry.isCalculating,
                )
                if (onDelete != null) {
                    BarIcon(
                        icon = R.drawable.kit_b_trash,
                        description = stringResource(R.string.k3_loan_record_delete_a11y),
                        onClick = onDelete,
                        size = CalculatorIcon,
                    )
                }
            }
        },
        modifier = hardwareKeys(entry, keypad, onSave).then(lowerOnDrag(keypad)),
        scroll = scroll,
        bottom = {
            KeypadPanel(
                entry = entry,
                state = keypad,
                button = stringResource(R.string.k3_common_save),
                onSave = onSave,
            )
        },
    ) {
        content()
        // The page does not jump when the keys go down: what they leave free can still be scrolled
        item(key = "end") { Spacer(Modifier.height(if (keypad.isUp) 0.dp else keysHeight)) }
    }
}

/** The number of the form. [isCovered] = it came filled and Hide saldo is on. */
@Composable
internal fun FormAmount(
    entry: KitEntry,
    keypad: KeypadState,
    label: String,
    place: BigPlace,
    isStrong: Boolean,
    isFilled: Boolean,
) {
    // A number that came filled stays covered until the first key
    val isCovered = LocalAmountsHidden.current && !entry.isTouched && isFilled
    val typed = entry.text.takeUnless { isCovered }
    Box(
        Modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { keypad.isUp = true }
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
    ) {
        BigNumber(
            value = entry.value ?: 0.0,
            label = label,
            currency = entry.currency,
            unit = BigUnit.Code,
            place = place,
            top = place.top(),
            bottom = place.bottom(),
            typed = typed,
            hasCursor = typed != null && keypad.isUp,
            isStrong = isStrong,
        )
    }
}

/** "Belum kesimpan" with "Coba lagi". */
@Composable
internal fun rememberNotSaved(): (retry: () -> Unit) -> Unit {
    val overlay = LocalKitOverlay.current
    val notSaved = stringResource(R.string.k3_common_not_saved)
    val retry = stringResource(R.string.k3_common_retry)
    return remember(overlay, notSaved, retry) {
        fun(again: () -> Unit) {
            overlay.show(KitToast(notSaved, retry, isError = true) { again() })
        }
    }
}

/** Scrolling the content on by more than 14 lowers the keypad. */
@Composable
private fun lowerOnDrag(keypad: KeypadState): Modifier {
    val line = with(LocalDensity.current) { ScrollToLower.toPx() }
    val connection = remember(keypad, line) {
        object : NestedScrollConnection {
            private var dragged = 0f

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) {
                    dragged = (dragged - available.y).coerceAtLeast(0f)
                    if (dragged > line) keypad.isUp = false
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                dragged = 0f
                return Velocity.Zero
            }
        }
    }
    return Modifier.nestedScroll(connection)
}

/** A keyboard on the phone types the number too, while the keys are up: digits, comma, Backspace, Enter. */
@Composable
private fun hardwareKeys(entry: KitEntry, keypad: KeypadState, onSave: () -> Unit): Modifier {
    val focus = remember { FocusRequester() }
    LaunchedEffect(focus) { focus.requestFocus() }
    return Modifier
        .focusRequester(focus)
        .onKeyEvent { event ->
            val isDown = event.type == KeyEventType.KeyDown
            val char = event.utf16CodePoint.toChar()
            val press: KitKey? = when {
                event.key == Key.Backspace -> KitKey.Backspace
                char.isDigit() -> KitKey.Digits(char.toString())
                char == ',' || char == '.' -> KitKey.Decimal
                else -> null
            }
            val isEnter = event.key == Key.Enter || event.key == Key.NumPadEnter
            val isKey = keypad.isUp && (press != null || isEnter)
            if (isKey && isDown) {
                if (press != null) entry.press(press)
                if (isEnter) onSave()
            }
            isKey
        }
        .focusable()
}
