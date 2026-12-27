package com.ivy.ui.kit.input

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.frame.LocalCalculatorOrder
import com.ivy.ui.kit.model.KitEntry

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
    TODO("04 Keypad")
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
        androidx.compose.runtime.SideEffect { saved.value = state.isUp }
    }
}

/** Keys and button at the bottom of a form, with the fade of 24 above them: `KitPage(bottom = { KeypadPanel(...) })`. [button] null = Kurs, which has none. */
@Composable
fun KeypadPanel(
    entry: KitEntry,
    state: KeypadState,
    button: String?,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isCalculatorOrder: Boolean = LocalCalculatorOrder.current,
) {
    TODO("04 Keypad")
}
