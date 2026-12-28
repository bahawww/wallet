package com.ivy.budgets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.benda.PaperInk
import com.ivy.ui.kit.benda.paperPad
import com.ivy.ui.kit.frame.KitSheet
import com.ivy.ui.kit.frame.LocalAmountsHidden
import com.ivy.ui.kit.frame.money

private val PadSide = 20.dp
private val PadEnd = 8.dp
private val PadEdges = 12.dp
private val RowBase = 34.dp
private val RowPerK = 16.dp
private val LineSize = 1.dp

/** "Hitungan": how the big number comes about. */
@Composable
internal fun CalculationSheet(
    calculation: Calculation,
    isWeekly: Boolean,
    currency: String,
    onDismiss: () -> Unit,
) {
    val isOver = calculation.left < 0 && !LocalAmountsHidden.current
    val from = if (isWeekly) {
        R.string.k3_budget_from_last_week
    } else {
        R.string.k3_budget_from_last_month
    }
    val rows = listOfNotNull(
        R.string.k3_budget_limit to calculation.limit,
        (from to calculation.carried).takeIf { calculation.carried > 0 },
        (R.string.k3_budget_split to calculation.split).takeIf { calculation.split > 0 },
        R.string.k3_budget_spent to calculation.spent,
        (if (isOver) R.string.k3_budget_over else R.string.k3_budget_left) to
            kotlin.math.abs(calculation.left),
    )
    val colors = Kit.colors
    KitSheet(title = stringResource(R.string.k3_common_math), onDismiss = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                // The edges of the pad below the first sheet
                .padding(bottom = PadEdges)
                .paperPad(PaperInk.of(colors.isDark, isInSheet = true))
                .padding(horizontal = PadSide, vertical = PadEnd)
        ) {
            rows.forEachIndexed { index, (label, value) ->
                val isLast = index == rows.lastIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = RowBase + RowPerK * Kit.type.k)
                        .drawBehind {
                            if (index > 0) {
                                val line = Size(size.width, LineSize.toPx())
                                drawRect(colors.ln, size = line)
                            }
                        }
                        .semantics(mergeDescendants = true) { },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(stringResource(label), style = Kit.type.body.copy(color = colors.on2))
                    BasicText(
                        text = money(value, currency),
                        style = (if (isLast) Kit.type.row else Kit.type.body).copy(
                            color = colors.on,
                            fontFeatureSettings = Kit.type.amount.fontFeatureSettings,
                        ),
                    )
                }
            }
        }
    }
}
