package com.ivy.legacy.ui.component.edit

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ivy.data.model.Category
import com.ivy.design.api.LocalTimeConverter
import com.ivy.design.api.LocalTimeFormatter
import com.ivy.design.api.LocalTimeProvider
import com.ivy.design.system.rowAmount
import com.ivy.design.system.rowDetail
import com.ivy.design.system.rowTitle
import com.ivy.design.system.rowValue
import com.ivy.design.system.tabularNumbers
import com.ivy.legacy.R as LegacyR
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.ui.component.AccountIcon
import com.ivy.legacy.ui.component.CategoryIcon
import com.ivy.legacy.ui.component.transaction.shortDate
import com.ivy.legacy.utils.format
import com.ivy.legacy.utils.formatRate
import com.ivy.ui.R
import com.ivy.ui.component.IconCircle
import com.ivy.ui.component.cardBackground
import com.ivy.ui.component.rowDivider
import java.time.Instant
import java.time.LocalDate

/** A row that gets its place in the card. */
typealias EntryRow = @Composable (index: Int, count: Int) -> Unit

/** Everything that an entry has besides its amount, in one card. */
@Composable
fun EntryRows(rows: List<EntryRow>, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        rows.forEachIndexed { index, row -> row(index, rows.size) }
    }
}

/**
 * One detail of an entry. The whole row changes it. Without a [value] the row invites to add one.
 *
 * @param isKnown false while the entry loads. Then the row has its place already, but no value.
 */
@Suppress("LongParameterList")
@Composable
fun ValueRow(
    index: Int,
    count: Int,
    label: String,
    value: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isKnown: Boolean = true,
    placeholder: String = stringResource(R.string.add),
    supporting: String? = null,
    maxLines: Int = 1,
    leading: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Row(
        modifier = modifier
            .fillMaxWidth()
            .cardBackground(index, count)
            .then(if (index == 0) Modifier else Modifier.rowDivider(start = 72.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 70.dp)
            .padding(start = 14.dp, top = 13.dp, end = 12.dp, bottom = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        leading()
        Column(
            modifier = Modifier
                // The value is more important than the detail below the label
                .then(if (supporting != null) Modifier.weight(1f) else Modifier)
                .padding(start = 14.dp)
        ) {
            Text(text = label, style = typography.rowTitle, maxLines = 1)
            supporting?.let {
                Text(
                    text = it,
                    style = typography.rowDetail.tabularNumbers(),
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Text(
            modifier = Modifier
                .then(if (supporting != null) Modifier else Modifier.weight(1f))
                .padding(start = 12.dp),
            text = value ?: if (isKnown) placeholder else "",
            style = if (value != null) {
                typography.rowValue.copy(fontWeight = FontWeight.SemiBold).tabularNumbers()
            } else {
                typography.rowValue
            },
            color = if (value != null) colors.onSurface else colors.onSurfaceVariant,
            textAlign = TextAlign.End,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis
        )
        Icon(
            modifier = Modifier
                .padding(start = 6.dp)
                .size(18.dp),
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = colors.onSurfaceVariant
        )
    }
}

@Composable
private fun IconValueRow(
    index: Int,
    count: Int,
    @DrawableRes icon: Int,
    label: String,
    value: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isKnown: Boolean = true,
    maxLines: Int = 1,
) {
    ValueRow(
        index = index,
        count = count,
        label = label,
        value = value,
        onClick = onClick,
        modifier = modifier,
        isKnown = isKnown,
        maxLines = maxLines
    ) {
        IconCircle(icon)
    }
}

/** @param label tells the two accounts of a transfer apart. */
@Composable
fun AccountRow(
    index: Int,
    count: Int,
    account: Account?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String = stringResource(R.string.account),
    isKnown: Boolean = true,
) {
    ValueRow(
        modifier = modifier.testTag("trn_account"),
        index = index,
        count = count,
        label = label,
        value = account?.name,
        isKnown = isKnown,
        placeholder = stringResource(R.string.choose),
        onClick = onClick
    ) {
        AccountIcon(iconName = account?.icon)
    }
}

@Composable
fun CategoryRow(
    index: Int,
    count: Int,
    category: Category?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isKnown: Boolean = true,
) {
    ValueRow(
        modifier = modifier.testTag("trn_category"),
        index = index,
        count = count,
        label = stringResource(R.string.csv_col_category),
        value = category?.name?.value,
        isKnown = isKnown,
        onClick = onClick
    ) {
        CategoryIcon(iconName = category?.icon?.id)
    }
}

@Composable
fun NameRow(
    index: Int,
    count: Int,
    name: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconValueRow(
        modifier = modifier.testTag("trn_name"),
        index = index,
        count = count,
        icon = LegacyR.drawable.ic_entry_name,
        label = stringResource(R.string.your_name),
        value = name?.trim()?.ifEmpty { null },
        onClick = onClick
    )
}

/** @param dateTime null is now, for an entry that has no date yet. */
@Composable
fun DateRow(
    index: Int,
    count: Int,
    dateTime: Instant?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isKnown: Boolean = true,
) {
    val local = with(LocalTimeConverter.current) {
        (dateTime ?: LocalTimeProvider.current.utcNow()).toLocalDateTime()
    }
    val time = with(LocalTimeFormatter.current) { local.toLocalTime().format() }
    val today = LocalTimeProvider.current.localDateNow()
    IconValueRow(
        modifier = modifier.testTag("trn_date"),
        index = index,
        count = count,
        icon = R.drawable.ic_custom_calendar,
        label = stringResource(R.string.csv_col_date),
        value = when (local.toLocalDate()) {
            today -> stringResource(R.string.today_date, time)
            today.minusDays(1) -> stringResource(R.string.yesterday_date, time)
            else -> {
                val format = shortDate(year = local.year != today.year)
                "${local.format(format)}, $time"
            }
        }.takeIf { isKnown },
        isKnown = isKnown,
        // Large text has to show the time too
        maxLines = 2,
        onClick = onClick
    )
}

/** A day without a time, such as the day that a payment is due. */
@Composable
fun DayRow(
    index: Int,
    count: Int,
    date: LocalDate?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String = stringResource(R.string.csv_col_date),
) {
    val today = LocalTimeProvider.current.localDateNow()
    IconValueRow(
        modifier = modifier.testTag("trn_day"),
        index = index,
        count = count,
        icon = R.drawable.ic_custom_calendar,
        label = label,
        value = when (date) {
            null -> null
            today -> stringResource(R.string.today)
            today.plusDays(1) -> stringResource(R.string.tomorrow)
            today.minusDays(1) -> stringResource(R.string.yesterday)
            else -> date.format(shortDate(year = date.year != today.year))
        },
        onClick = onClick
    )
}

@Composable
fun NoteRow(
    index: Int,
    count: Int,
    note: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isKnown: Boolean = true,
) {
    IconValueRow(
        modifier = modifier.testTag("trn_description"),
        index = index,
        count = count,
        icon = LegacyR.drawable.ic_entry_note,
        label = stringResource(R.string.note),
        value = note?.trim()?.ifEmpty { null },
        isKnown = isKnown,
        onClick = onClick
    )
}

@Composable
fun TagsRow(
    index: Int,
    count: Int,
    tags: List<String>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isKnown: Boolean = true,
) {
    IconValueRow(
        modifier = modifier.testTag("trn_tags"),
        index = index,
        count = count,
        icon = R.drawable.ic_custom_label,
        label = stringResource(R.string.tags),
        value = tags.joinToString().ifEmpty { null },
        isKnown = isKnown,
        onClick = onClick
    )
}

/** What the bank charges on top of the amount. */
@Composable
fun FeeRow(
    index: Int,
    count: Int,
    fee: Double?,
    currency: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconValueRow(
        modifier = modifier.testTag("trn_fee"),
        index = index,
        count = count,
        icon = R.drawable.ic_custom_bills,
        label = stringResource(R.string.admin_fee),
        value = fee?.format(currency),
        onClick = onClick
    )
}

/** The rate of a transfer between two currencies, and the amount that arrives with it. */
@Suppress("LongParameterList")
@Composable
fun ExchangeRateRow(
    index: Int,
    count: Int,
    fromCurrency: String,
    toCurrency: String,
    rate: Double,
    amount: () -> Double,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ValueRow(
        modifier = modifier.testTag("trn_rate"),
        index = index,
        count = count,
        label = stringResource(R.string.exchange_rate),
        supporting = "1 $fromCurrency = ${rate.formatRate()} $toCurrency",
        value = "${(amount() * rate).format(toCurrency)} $toCurrency",
        onClick = onClick
    ) {
        IconCircle(R.drawable.ic_custom_transfer)
    }
}

/** Turns an entry into a payment that is planned for later. */
@Composable
fun PlanRow(index: Int, count: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconValueRow(
        modifier = modifier.testTag("trn_plan"),
        index = index,
        count = count,
        icon = R.drawable.ic_planned_payments,
        label = stringResource(R.string.planned_payments_inline),
        value = null,
        onClick = onClick
    )
}

/** Another entry in a list that only needs the day and the amount. */
@Composable
fun DayAmountRow(
    index: Int,
    count: Int,
    date: LocalDate,
    amount: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = LocalTimeProvider.current.localDateNow()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .cardBackground(index, count)
            .then(if (index == 0) Modifier else Modifier.rowDivider(start = 16.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            modifier = Modifier.weight(1f),
            text = when (date) {
                today -> stringResource(R.string.today)
                today.minusDays(1) -> stringResource(R.string.yesterday)
                else -> date.format(shortDate(weekday = true, year = date.year != today.year))
            },
            style = MaterialTheme.typography.rowTitle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = amount,
            style = MaterialTheme.typography.rowAmount.tabularNumbers(),
            maxLines = 1
        )
    }
}
