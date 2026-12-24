package com.ivy.design.system

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import kotlin.math.floor

private const val RunMillis = 500
private const val MinSize = 10

/**
 * An amount on one line. The digits get smaller when a long amount does not fit. [fitText] sizes the
 * digits in place of [text], so that a changing text keeps one size.
 */
@Composable
fun FitAmountText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    textAlign: TextAlign? = null,
    fitText: String = text,
) {
    val tabular = style.tabularNumbers()
    val measurer = rememberTextMeasurer()
    Text(
        modifier = modifier,
        text = text,
        style = tabular,
        color = color,
        textAlign = textAlign,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        autoSize = if (fitText == text) {
            FullSizeFirst(style.fontSize)
        } else {
            FitOtherText(measurer, fitText, tabular)
        }
    )
}

/**
 * [TextAutoSize.StepBased] lays the text out four to seven times to find its size. Most amounts fit
 * at the largest size that it can return, so that is tried first.
 */
private data class FullSizeFirst(val full: TextUnit) : TextAutoSize {
    private val smaller = TextAutoSize.StepBased(
        minFontSize = MinSize.sp,
        maxFontSize = full,
        stepSize = 1.sp
    )

    override fun TextAutoSizeLayoutScope.getFontSize(
        constraints: Constraints,
        text: AnnotatedString
    ): TextUnit {
        val min = MinSize.sp.toPx()
        val step = 1.sp.toPx()
        val largest = (min + floor((full.toPx() - min) / step) * step).toSp()
        val layout = performLayout(constraints, text, largest)
        val fits = layout.lineCount == 0 || !layout.isLineEllipsized(layout.lineCount - 1)
        return if (fits) largest else with(smaller) { getFontSize(constraints, text) }
    }
}

/**
 * The size at which [text] fits. [TextAutoSize.StepBased] can't do this: the layout that it asks for
 * always has the text that is on the screen.
 */
private data class FitOtherText(
    val measurer: TextMeasurer,
    val text: String,
    val style: TextStyle,
) : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(
        constraints: Constraints,
        text: AnnotatedString
    ): TextUnit {
        fun width(size: Float) = measurer.measure(
            text = this@FitOtherText.text,
            style = style.copy(fontSize = size.sp),
            maxLines = 1,
            softWrap = false
        ).size.width

        val max = style.fontSize.value
        val fullWidth = width(max)
        // Without a bound the max width is Int.MAX_VALUE
        if (fullWidth <= constraints.maxWidth) return style.fontSize
        var size = floor(max * constraints.maxWidth / fullWidth)
        while (size > MinSize && width(size) > constraints.maxWidth) size--
        return size.coerceAtLeast(MinSize.toFloat()).sp
    }
}

/**
 * A [FitAmountText] whose number runs to the new [amount] when it changes. A [hidden] text takes the
 * place of the number. Screen readers get only the new amount.
 */
@Composable
fun AnimatedAmountText(
    amount: Double,
    format: (Double) -> String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    textAlign: TextAlign? = null,
    hidden: String? = null,
) {
    var from by remember { mutableDoubleStateOf(amount) }
    var to by remember { mutableDoubleStateOf(amount) }
    val progress = remember { Animatable(1f) }
    val isHidden = hidden != null
    LaunchedEffect(amount, isHidden) {
        if (!isHidden && amount != to) {
            from = amountBetween(from, to, progress.value)
            to = amount
            progress.snapTo(0f)
            progress.animateTo(1f, tween(RunMillis, easing = FastOutSlowInEasing))
        }
        from = amount
        to = amount
    }

    // Hiding and showing swap the text at once and fade it in
    val alpha = remember { Animatable(1f) }
    var fadedHidden by remember { mutableStateOf(isHidden) }
    val fade = tween<Float>(RunMillis / 2)
    LaunchedEffect(isHidden) {
        if (fadedHidden != isHidden) {
            alpha.snapTo(0f)
            fadedHidden = isHidden
        }
        alpha.animateTo(1f, fade)
    }

    // Formatted again only when the amounts change, not on every frame of the run
    val target by remember(format, hidden) { derivedStateOf { hidden ?: format(to) } }
    val widest by remember(format, hidden) {
        derivedStateOf { hidden ?: maxOf(format(from), target, compareBy { it.length }) }
    }
    val text = hidden ?: format(amountBetween(from, to, progress.value))
    FitAmountText(
        modifier = modifier
            .graphicsLayer { this.alpha = if (fadedHidden != isHidden) 0f else alpha.value }
            .clearAndSetSemantics { this.text = AnnotatedString(target) },
        text = text,
        style = style,
        color = color,
        textAlign = textAlign,
        fitText = widest
    )
}

@Preview
@Composable
private fun PreviewLongAmount() {
    IvyMaterial3Theme(isTrueBlack = false, dark = false) {
        FitAmountText(
            text = "3,000,000,000,000.00 IDR",
            style = MaterialTheme.typography.displaySmall
        )
    }
}
