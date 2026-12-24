package com.ivy.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ivy.design.system.AnimatedAmountText
import com.ivy.design.system.FitAmountText
import com.ivy.design.system.heroAccent
import com.ivy.design.system.onHero
import com.ivy.ui.R
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private const val TileAlpha = 0.12f
private const val TrackAlpha = 0.24f
private const val MinBarPart = 0.03f
private const val PERCENT = 100

/** Amounts that a bar has shown, so that it does not grow in again when its screen comes back. */
private val grownBars = mutableSetOf<Pair<Double, Double>>()

/**
 * How much of the [income] the [expenses] took, in words. It names the [CashflowBar] below it and
 * keeps its place while there is nothing to say.
 */
@Composable
fun SpentOfIncome(
    income: Double,
    expenses: Double,
    modifier: Modifier = Modifier,
) {
    val percent = spentPercent(income, expenses)
    Text(
        modifier = modifier,
        text = when {
            income <= 0 && expenses <= 0 -> ""
            percent == null -> stringResource(R.string.no_income_to_compare)
            percent == 0 && expenses > 0 ->
                stringResource(R.string.spent_under_one_percent_of_income)

            else -> stringResource(R.string.spent_of_income, percent)
        },
        style = MaterialTheme.typography.bodyMedium
    )
}

/** Null without income. It is 100 only when all of the income is spent. */
internal fun spentPercent(income: Double, expenses: Double): Int? = when {
    income <= 0 -> null
    expenses < income -> (expenses / income * PERCENT).roundToInt().coerceIn(0, PERCENT - 1)
    else -> (expenses / income * PERCENT).roundToInt()
}

/**
 * The [income] as one bar on a `hero` block, filled from the start with the [expenses] that it paid
 * for. [SpentOfIncome] is its label and the [CashflowTile]s below it are the legend.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CashflowBar(
    income: Double,
    expenses: Double,
    modifier: Modifier = Modifier,
) {
    val total = income + expenses
    val spentShare = when {
        expenses <= 0 -> 0f
        expenses >= income -> 1f
        else -> (expenses / income).toFloat().coerceIn(MinBarPart, 1f - MinBarPart)
    }
    val settled = LocalInspectionMode.current
    val grown = remember {
        Animatable(if (total > 0 && (settled || income to expenses in grownBars)) 1f else 0f)
    }
    val share = remember { Animatable(spentShare) }
    val spec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    LaunchedEffect(income, expenses) {
        if (total > 0) {
            grownBars.add(income to expenses)
            // Nothing to move from: the parts grow in with their final proportions
            if (grown.value == 0f) share.snapTo(spentShare)
            launch { share.animateTo(spentShare, spec) }
        }
        grown.animateTo(if (total > 0) 1f else 0f, spec)
    }
    val incomeColor = MaterialTheme.colorScheme.onHero
    val expensesColor = MaterialTheme.colorScheme.heroAccent
    val trackColor = incomeColor.copy(alpha = TrackAlpha)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(12.dp)
    ) {
        val growth = grown.value.coerceAtLeast(0f)
        val part = share.value.coerceIn(0f, 1f)
        // The gap closes together with a part that goes away
        val gap = 4.dp.toPx() * (minOf(part, 1f - part) / MinBarPart).coerceIn(0f, 1f)
        val spentWidth = (size.width - gap) * part
        fun bar(start: Float, width: Float, color: Color) {
            if (width <= 0f) return
            val left = if (layoutDirection == LayoutDirection.Rtl) {
                size.width - start - width
            } else {
                start
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(left, 0f),
                size = Size(width, size.height),
                cornerRadius = CornerRadius(size.height / 2)
            )
        }
        if (growth < 1f) bar(0f, size.width, trackColor)
        bar(0f, spentWidth * growth, expensesColor)
        bar((spentWidth + gap) * growth, (size.width - gap - spentWidth) * growth, incomeColor)
    }
}

/**
 * One side of the [CashflowBar]. [barColor] is the color of its part of the bar. Only the text of
 * the tile reads the [amount], so it can change on every frame.
 */
@Composable
fun CashflowTile(
    label: String,
    amount: () -> String,
    barColor: Color,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    onClick: (() -> Unit)? = null,
) {
    Tile(label, barColor, supporting, onClick, modifier) {
        FitAmountText(
            modifier = Modifier.testTag("amount_currency_b1"),
            text = amount(),
            style = amountStyle()
        )
    }
}

/** A [CashflowTile] whose amount runs to its new value. A [hidden] text takes its place. */
@Composable
fun CashflowTile(
    label: String,
    amount: Double,
    format: (Double) -> String,
    barColor: Color,
    modifier: Modifier = Modifier,
    hidden: String? = null,
    onClick: (() -> Unit)? = null,
) {
    Tile(label, barColor, supporting = null, onClick, modifier) {
        AnimatedAmountText(
            modifier = Modifier.testTag("amount_currency_b1"),
            amount = amount,
            format = format,
            hidden = hidden,
            style = amountStyle()
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun amountStyle(): TextStyle = MaterialTheme.typography.titleLargeEmphasized

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Tile(
    label: String,
    barColor: Color,
    supporting: String?,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    amount: @Composable () -> Unit,
) {
    val color = MaterialTheme.colorScheme.onHero.copy(alpha = TileAlpha)
    val contentColor = MaterialTheme.colorScheme.onHero
    val content: @Composable () -> Unit = {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(color = barColor, shape = CircleShape)
                )
                // Shrinks with large fonts instead of a break in the middle of the word
                FitAmountText(
                    text = label,
                    style = MaterialTheme.typography.labelLarge
                )
            }
            amount()
            if (supporting != null) {
                Text(
                    text = supporting,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
    if (onClick != null) {
        val interactionSource = remember { MutableInteractionSource() }
        Surface(
            onClick = onClick,
            modifier = modifier.semantics { role = Role.Button },
            shape = pressMorphShape(interactionSource, resting = 20.dp, pressed = 8.dp),
            color = color,
            contentColor = contentColor,
            interactionSource = interactionSource,
            content = content
        )
    } else {
        Surface(
            modifier = modifier,
            shape = MaterialTheme.shapes.largeIncreased,
            color = color,
            contentColor = contentColor,
            content = content
        )
    }
}
