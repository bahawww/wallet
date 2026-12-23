package com.ivy.planned.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.design.api.LocalTimeFormatter
import com.ivy.design.api.LocalTimeProvider
import com.ivy.design.system.FitAmountText
import com.ivy.design.system.income
import com.ivy.design.system.warning
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.datamodel.PlannedPaymentRule
import com.ivy.legacy.forDisplay
import com.ivy.legacy.ui.component.transaction.TransactionIcon
import com.ivy.legacy.ui.component.transaction.label
import com.ivy.legacy.utils.format
import com.ivy.ui.R
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.motion.containerTransform
import com.ivy.ui.time.TimeFormatter
import java.time.Instant

/** A planned payment as a row of a connected group: what, how much, when next and how often. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlannedPaymentCard(
    index: Int,
    count: Int,
    baseCurrency: String,
    category: Category?,
    account: Account?,
    plannedPayment: PlannedPaymentRule,
    nextDueDate: Instant?,
    modifier: Modifier = Modifier,
    containerKey: String? = null,
    onClick: () -> Unit,
) {
    val currency = account?.currency ?: baseCurrency
    val isIncome = plannedPayment.type == TransactionType.INCOME

    GroupedListItem(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .containerTransform(containerKey, ListItemDefaults.segmentedShapes(index, count).shape)
            .testTag("planned_payment_card"),
        index = index,
        count = count,
        onClick = {
            if (account != null) {
                onClick()
            }
        },
        leading = { TransactionIcon(plannedPayment.type, category) },
        supporting = {
            Column {
                val accountName = account?.name ?: stringResource(R.string.deleted)
                Text(
                    text = category?.let { "${it.name.value} \u00B7 $accountName" } ?: accountName,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Schedule(plannedPayment, nextDueDate)
            }
        }
    ) {
        // The amount shares only the first line, so the schedule has the whole width
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                modifier = Modifier.weight(1f),
                text = plannedPayment.title?.takeIf { it.isNotBlank() }
                    ?: category?.name?.value
                    ?: stringResource(plannedPayment.type.label()),
                style = MaterialTheme.typography.bodyLargeEmphasized,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            FitAmountText(
                modifier = Modifier
                    .widthIn(max = 180.dp)
                    .testTag("amount_currency_b1"),
                text = "${if (isIncome) "+" else ""}${plannedPayment.amount.format(currency)} $currency",
                style = MaterialTheme.typography.bodyLargeEmphasized,
                color = if (isIncome) {
                    MaterialTheme.colorScheme.income
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
        }
    }
}

@Composable
private fun Schedule(
    plannedPayment: PlannedPaymentRule,
    nextDueDate: Instant?,
) {
    val intervalN = plannedPayment.intervalN
    val intervalType = plannedPayment.intervalType
    if (!plannedPayment.oneTime && intervalN != null && intervalType != null) {
        Text(
            text = stringResource(
                R.string.planned_repeats_every,
                intervalN,
                intervalType.forDisplay(intervalN)
            ),
            style = MaterialTheme.typography.bodyMedium
        )
    }
    if (nextDueDate != null) {
        val date = with(LocalTimeFormatter.current) {
            nextDueDate.formatLocal(TimeFormatter.Style.DateOnly(includeWeekDay = true))
        }
        Text(
            text = stringResource(R.string.due_on, date),
            style = MaterialTheme.typography.labelMedium,
            color = if (nextDueDate.isAfter(LocalTimeProvider.current.utcNow())) {
                MaterialTheme.colorScheme.warning
            } else {
                MaterialTheme.colorScheme.error
            }
        )
    }
}
