package com.ivy.planned.list

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.design.api.LocalTimeConverter
import com.ivy.design.api.LocalTimeProvider
import com.ivy.design.system.FitAmountText
import com.ivy.design.system.income
import com.ivy.design.system.rowAmount
import com.ivy.design.system.rowDetail
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.datamodel.PlannedPaymentRule
import com.ivy.legacy.forDisplay
import com.ivy.legacy.ui.component.transaction.Minus
import com.ivy.legacy.ui.component.transaction.TransactionIcon
import com.ivy.legacy.ui.component.transaction.label
import com.ivy.legacy.ui.component.transaction.shortDate
import com.ivy.legacy.utils.format
import com.ivy.ui.R
import com.ivy.ui.component.GroupedListItem
import java.time.Instant

/** A planned payment as a row of a card: what and when next, how much and from which account. */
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
    onClick: () -> Unit,
) {
    GroupedListItem(
        modifier = modifier
            .testTag("planned_payment_card"),
        index = index,
        count = count,
        onClick = {
            if (account != null) {
                onClick()
            }
        },
        leading = { TransactionIcon(plannedPayment.type, category) },
        supporting = { Schedule(plannedPayment, nextDueDate) },
        trailing = { AmountAndAccount(plannedPayment, account, baseCurrency) }
    ) {
        Text(
            text = plannedPayment.title?.takeIf { it.isNotBlank() }
                ?: category?.name?.value
                ?: stringResource(plannedPayment.type.label()),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AmountAndAccount(
    plannedPayment: PlannedPaymentRule,
    account: Account?,
    baseCurrency: String,
) {
    val currency = account?.currency ?: baseCurrency
    val isIncome = plannedPayment.type == TransactionType.INCOME
    val amount = plannedPayment.amount.format(currency)
    // The code is only news when it is not the currency of the screen
    val code = if (currency == baseCurrency) "" else " $currency"

    Column(
        modifier = Modifier.widthIn(max = AmountMaxWidth),
        horizontalAlignment = Alignment.End
    ) {
        FitAmountText(
            modifier = Modifier.testTag("amount_currency_b1"),
            text = (if (isIncome) "+" else Minus) + amount + code,
            style = MaterialTheme.typography.rowAmount,
            color = if (isIncome) {
                MaterialTheme.colorScheme.income
            } else {
                MaterialTheme.colorScheme.onSurface
            }
        )
        Text(
            text = account?.name ?: stringResource(R.string.deleted),
            style = MaterialTheme.typography.rowDetail,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * The next date first, so that a long line cuts off how often and not when. A small screen with large
 * text has room for one of them.
 */
@Composable
private fun Schedule(
    plannedPayment: PlannedPaymentRule,
    nextDueDate: Instant?,
) {
    val today = LocalTimeProvider.current.localDateNow()
    val dueDay = nextDueDate?.let { with(LocalTimeConverter.current) { it.toLocalDate() } }
    val isOverdue = dueDay != null && dueDay.isBefore(today)
    val date = when (dueDay) {
        null -> null
        today -> stringResource(R.string.today)
        else -> dueDay.format(shortDate(year = dueDay.year != today.year))
    }
    val intervalN = plannedPayment.intervalN
    val intervalType = plannedPayment.intervalType
    val repeats = if (plannedPayment.oneTime || intervalN == null || intervalType == null) {
        null
    } else if (intervalN == 1) {
        stringResource(R.string.planned_every_one, intervalType.forDisplay(intervalN))
    } else {
        stringResource(R.string.planned_every, intervalN, intervalType.forDisplay(intervalN))
    }
    val overdue = stringResource(R.string.overdue).takeIf { isOverdue }
    val parts = when {
        isNarrowWithLargeText() -> listOfNotNull(overdue ?: date ?: repeats)
        // How often matters less than that it is late
        isOverdue -> listOfNotNull(overdue, date)
        else -> listOfNotNull(date, repeats)
    }
    val text = parts.joinToString(" \u00B7 ")

    if (text.isNotEmpty()) {
        Text(
            text = text,
            color = if (isOverdue) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private val AmountMaxWidth = 148.dp
