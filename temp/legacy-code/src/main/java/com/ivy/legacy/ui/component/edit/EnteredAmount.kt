package com.ivy.legacy.ui.component.edit

import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.ivy.design.system.FitAmountText
import com.ivy.design.system.tabularNumbers
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private const val BlinkMillis = 550L

// Of the size of the digits
private const val CaretHeight = 0.78f
private const val CaretBelowBaseline = 0.04f
private val CaretWidth = 2.5.dp
private val CaretGap = 5.dp

/** The number above a keypad. It is the only thing that follows the keys. */
@Composable
internal fun EnteredAmount(
    entry: AmountEntry,
    amount: Double,
    currency: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    /** After the number, where the currency is needed to understand it */
    suffix: String = "",
) {
    val text = entry.text(amount, currency)
    val shown = text.ifEmpty { "0" }
    val caret = MaterialTheme.colorScheme.primary
    val isCaretVisible = rememberBlink(text)
    // The digits of a long number are smaller, and the caret follows them
    val measurer = rememberTextMeasurer(cacheSize = 1)
    val digits = style.tabularNumbers()
    val fullWidth = remember(shown, digits, measurer) {
        measurer.measure(text = shown, style = digits, maxLines = 1, softWrap = false).size.width
    }
    Layout(
        modifier = modifier,
        content = {
            FitAmountText(
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                text = shown,
                style = style,
                color = if (text.isEmpty()) {
                    MaterialTheme.colorScheme.emptyNumber
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
            Caret(caret, isCaretVisible)
        }
    ) { (numberMeasurable, caretMeasurable), constraints ->
        val gap = CaretGap.roundToPx()
        val caretWidth = CaretWidth.toPx().roundToInt()
        val number = numberMeasurable.measure(
            Constraints(maxWidth = (constraints.maxWidth - gap - caretWidth).coerceAtLeast(0))
        )
        val size = style.fontSize.toPx() * (number.width.toFloat() / fullWidth).coerceAtMost(1f)
        val line = caretMeasurable.measure(
            Constraints.fixed(caretWidth, (size * CaretHeight).roundToInt())
        )
        val baseline = number[FirstBaseline]
        layout(number.width + gap + caretWidth, number.height, mapOf(FirstBaseline to baseline)) {
            // Digits run to the right in every language
            number.place(0, 0)
            line.place(
                x = number.width + gap,
                y = baseline + (size * CaretBelowBaseline).roundToInt() - line.height
            )
        }
    }
}

@Composable
private fun Caret(color: Color, isVisible: State<Boolean>) {
    Spacer(
        Modifier.drawBehind {
            if (isVisible.value) drawRoundRect(color, cornerRadius = CornerRadius(2.dp.toPx()))
        }
    )
}

/** On and off like the cursor of a text field. A key starts it again with the caret on. */
@Composable
private fun rememberBlink(text: String): State<Boolean> {
    val isVisible = remember { mutableStateOf(true) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    // A screenshot always has the caret
    if (LocalInspectionMode.current) return isVisible
    LaunchedEffect(text, lifecycle) {
        isVisible.value = true
        if (coroutineContext[MotionDurationScale]?.scaleFactor == 0f) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            isVisible.value = true
            while (true) {
                delay(BlinkMillis)
                isVisible.value = !isVisible.value
            }
        }
    }
    return isVisible
}
