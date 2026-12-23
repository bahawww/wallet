package com.ivy.ui.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.ivy.design.system.FitAmountText
import com.ivy.design.system.heroAccent
import com.ivy.design.system.onHero

private const val TileAlpha = 0.12f
private const val TrackAlpha = 0.24f
private const val MinBarPart = 0.03f

/**
 * Income and expenses as parts of one bar on a `hero` block. The [CashflowTile]s below it are the
 * legend.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CashflowBar(
    income: Double,
    expenses: Double,
    modifier: Modifier = Modifier,
) {
    val total = income + expenses
    val incomePart by animateFloatAsState(
        targetValue = if (total > 0) (income / total).toFloat() else 0f,
        animationSpec = MaterialTheme.motionScheme.slowEffectsSpec(),
        label = "Income part"
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(12.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (total <= 0) {
            BarPart(1f, MaterialTheme.colorScheme.onHero.copy(alpha = TrackAlpha))
        } else {
            if (income > 0) {
                BarPart(incomePart.coerceAtLeast(MinBarPart), MaterialTheme.colorScheme.onHero)
            }
            if (expenses > 0) {
                BarPart(
                    (1f - incomePart).coerceAtLeast(MinBarPart),
                    MaterialTheme.colorScheme.heroAccent
                )
            }
        }
    }
}

@Composable
private fun RowScope.BarPart(weight: Float, color: Color) {
    Box(
        modifier = Modifier
            .weight(weight)
            .height(12.dp)
            .background(color = color, shape = CircleShape)
    )
}

/** One side of the [CashflowBar]. [barColor] is the color of its part of the bar. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CashflowTile(
    label: String,
    amount: String,
    barColor: Color,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val shape = MaterialTheme.shapes.largeIncreased
    Surface(
        modifier = if (onClick != null) {
            modifier
                .clip(shape)
                .clickable(role = Role.Button, onClick = onClick)
        } else {
            modifier
        },
        shape = shape,
        color = MaterialTheme.colorScheme.onHero.copy(alpha = TileAlpha),
        contentColor = MaterialTheme.colorScheme.onHero,
    ) {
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
            FitAmountText(
                modifier = Modifier.testTag("amount_currency_b1"),
                text = amount,
                style = MaterialTheme.typography.titleLargeEmphasized
            )
            if (supporting != null) {
                Text(
                    text = supporting,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
