package com.ivy.legacy.ui.component.transaction

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.design.system.FitAmountText
import com.ivy.design.system.income
import com.ivy.legacy.IvyWalletComponentPreview
import com.ivy.legacy.utils.dateNowLocal
import com.ivy.legacy.utils.format
import com.ivy.legacy.utils.formatLocal
import com.ivy.ui.R
import java.time.LocalDate

@Composable
fun HistoryDateDivider(
    date: LocalDate,
    baseCurrency: String,
    income: Double,
    expenses: Double,
    modifier: Modifier = Modifier,
) {
    val today = dateNowLocal()
    val dateText = date.formatLocal(if (today.year == date.year) "MMMM d" else "MMM d, yyyy")
    val dayText = when (date) {
        today -> stringResource(R.string.today)
        today.minusDays(1) -> stringResource(R.string.yesterday)
        today.plusDays(1) -> stringResource(R.string.tomorrow)
        else -> date.formatLocal("EEEE")
    }
    val cashflow = income - expenses

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 32.dp, top = 24.dp, end = 32.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            modifier = Modifier
                .alignByBaseline()
                .semantics { heading() },
            text = dayText,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1
        )
        Text(
            modifier = Modifier
                .weight(1f)
                .alignByBaseline(),
            text = dateText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        FitAmountText(
            modifier = Modifier.alignByBaseline(),
            text = "${if (cashflow > 0) "+" else ""}${cashflow.format(baseCurrency)} $baseCurrency",
            style = MaterialTheme.typography.labelMedium,
            color = if (cashflow > 0) {
                MaterialTheme.colorScheme.income
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
    }
}

@Preview
@Composable
private fun Preview_Today() {
    IvyWalletComponentPreview {
        HistoryDateDivider(
            date = dateNowLocal(),
            baseCurrency = "BGN",
            income = 13.50,
            expenses = 256.13
        )
    }
}

@Preview
@Composable
private fun Preview_Yesterday() {
    IvyWalletComponentPreview {
        HistoryDateDivider(
            date = dateNowLocal().minusDays(1),
            baseCurrency = "BGN",
            income = 13.50,
            expenses = 256.13
        )
    }
}

@Preview
@Composable
private fun Preview_OneYear_Ago() {
    IvyWalletComponentPreview {
        HistoryDateDivider(
            date = dateNowLocal().minusYears(1),
            baseCurrency = "BGN",
            income = 13.50,
            expenses = 256.13
        )
    }
}
