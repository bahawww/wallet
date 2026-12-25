package com.ivy.legacy.ui.component.transaction

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.design.system.LocalAmountsHidden
import com.ivy.design.system.income
import com.ivy.design.system.tabularNumbers
import com.ivy.design.system.warning
import com.ivy.legacy.IvyWalletComponentPreview
import com.ivy.legacy.utils.format
import com.ivy.ui.R

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SectionDivider(
    expanded: Boolean,
    title: String,
    titleColor: Color,
    baseCurrency: String,
    income: Double,
    expenses: Double,
    modifier: Modifier = Modifier,

    /** What the amounts are for, such as "per month" */
    amountNote: String? = null,

    setExpanded: (Boolean) -> Unit
) {
    val arrowRotation = animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "Section arrow"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, top = 16.dp, end = 16.dp)
            .clip(MaterialTheme.shapes.large)
            .clickable(role = Role.Button) { setExpanded(!expanded) }
            .semantics {
                heading()
                if (expanded) {
                    collapse { setExpanded(false); true }
                } else {
                    expand { setExpanded(true); true }
                }
            }
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                modifier = Modifier.testTag("upcoming_title"),
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = titleColor
            )
            SectionIncomeExpense(
                income = income,
                expenses = expenses,
                currency = baseCurrency,
                amountNote = amountNote
            )
        }
        Icon(
            modifier = Modifier.graphicsLayer { rotationZ = arrowRotation.value },
            painter = painterResource(R.drawable.ic_expandarrow),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SectionIncomeExpense(
    income: Double,
    expenses: Double,
    currency: String,
    amountNote: String?
) {
    if (LocalAmountsHidden.current) return
    val note = amountNote?.let { " $it" }.orEmpty()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (expenses > 0) {
            Text(
                modifier = Modifier.testTag("upcoming_expense"),
                text = "${expenses.format(currency)} $currency " +
                    stringResource(R.string.expenses_lowercase) + note,
                style = MaterialTheme.typography.bodyMedium.tabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (income > 0) {
            Text(
                modifier = Modifier.testTag("upcoming_income"),
                text = "+${income.format(currency)} $currency " +
                    stringResource(R.string.income_lowercase) + note,
                style = MaterialTheme.typography.bodyMedium.tabularNumbers(),
                color = MaterialTheme.colorScheme.income
            )
        }
    }
}

@Preview
@Composable
private fun Preview_Income_Expenses() {
    IvyWalletComponentPreview {
        SectionDivider(
            expanded = true,
            title = "Upcoming",
            titleColor = MaterialTheme.colorScheme.warning,
            baseCurrency = "BGN",
            income = 8043.23,
            expenses = 923.87
        ) {
        }
    }
}

@Preview
@Composable
private fun Preview_Expenses() {
    IvyWalletComponentPreview {
        SectionDivider(
            expanded = true,
            title = "Overdue",
            titleColor = MaterialTheme.colorScheme.error,
            baseCurrency = "BGN",
            income = 0.0,
            expenses = 923.87
        ) {
        }
    }
}

@Preview
@Composable
private fun Preview_Income() {
    IvyWalletComponentPreview {
        SectionDivider(
            expanded = true,
            title = "Upcoming",
            titleColor = MaterialTheme.colorScheme.warning,
            baseCurrency = "BGN",
            income = 8043.23,
            expenses = 0.0
        ) {
        }
    }
}
