package com.ivy.design.system

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Counts from the old amount to the new one. The first amount shows at once, and so does an amount
 * with another [unit] (a currency), because a count between two units means nothing. Read the value
 * in a small composable: it changes on every frame of the count.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun animateAmountAsState(amount: Double, unit: Any?): State<Double> {
    val counter = remember(unit) { AmountCounter(amount) }
    val spec = MaterialTheme.motionScheme.slowEffectsSpec<Float>()
    LaunchedEffect(counter, amount) { counter.countTo(amount, spec) }
    return counter
}

@Stable
private class AmountCounter(initial: Double) : State<Double> {
    private var from by mutableDoubleStateOf(initial)
    private var to by mutableDoubleStateOf(initial)
    private val progress = Animatable(1f)

    override val value: Double get() = amountBetween(from, to, progress.value)

    suspend fun countTo(amount: Double, spec: AnimationSpec<Float>) {
        if (amount != to) {
            val shown = value
            progress.snapTo(0f)
            from = shown
            to = amount
        }
        progress.animateTo(1f, spec)
    }
}

/** Has no more decimals than the two amounts, so whole amounts do not flicker with cents. */
internal fun amountBetween(from: Double, to: Double, progress: Float): Double = when {
    progress >= 1f || !from.isFinite() || !to.isFinite() -> to
    progress <= 0f -> from
    else -> BigDecimal(from + (to - from) * progress)
        .setScale(maxOf(from.decimals(), to.decimals()), RoundingMode.HALF_UP)
        .toDouble()
}

private fun Double.decimals(): Int =
    BigDecimal.valueOf(this).stripTrailingZeros().scale().coerceAtLeast(0)
