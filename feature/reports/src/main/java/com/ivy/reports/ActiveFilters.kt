package com.ivy.reports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.data.model.Tag
import com.ivy.design.api.LocalTimeConverter
import com.ivy.design.api.LocalTimeFormatter
import com.ivy.design.api.LocalTimeProvider
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.ivyWalletCtx
import com.ivy.legacy.utils.capitalizeLocal
import com.ivy.legacy.utils.format
import com.ivy.ui.R
import com.ivy.ui.component.OutlinedChip
import com.ivy.ui.component.RemovableChip
import com.ivy.wallet.ui.theme.components.ItemIconSDefaultIcon
import kotlinx.collections.immutable.ImmutableList

/** The period, and everything that limits the report. The row scrolls from edge to edge. */
@Composable
internal fun ActiveFilters(
    period: TimePeriod?,
    parts: ImmutableList<FilterPart>,
    currency: String,
    tags: ImmutableList<Tag>,
    onPeriodClick: () -> Unit,
    onRemove: (FilterPart) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (period != null) {
            item(key = "period") {
                OutlinedChip(
                    text = periodText(period),
                    icon = R.drawable.ic_calendar_line,
                    onClick = onPeriodClick
                )
            }
        }
        items(items = parts, key = { it.key() }) { part ->
            RemovableChip(
                text = part.text(currency, tags),
                removeLabel = stringResource(R.string.remove),
                icon = part.icon(MaterialTheme.colorScheme.onSurfaceVariant),
                onRemove = { onRemove(part) }
            )
        }
    }
}

@Composable
private fun periodText(period: TimePeriod): String = period.toDisplayLong(
    startDateOfMonth = ivyWalletCtx().startDayOfMonth,
    timeProvider = LocalTimeProvider.current,
    timeConverter = LocalTimeConverter.current,
    timeFormatter = LocalTimeFormatter.current,
).capitalizeLocal()

private fun FilterPart.key(): String = when (this) {
    is FilterPart.OfType -> "type_$type"
    is FilterPart.InCategory -> "category_${category.id.value}"
    is FilterPart.InAccount -> "account_${account.id}"
    is FilterPart.MinAmount -> "min"
    is FilterPart.MaxAmount -> "max"
    is FilterPart.Keyword -> "keyword_${excluded}_$text"
    is FilterPart.Tagged -> "tag_${excluded}_${tag.value}"
    FilterPart.CountedTransfers -> "transfers"
}

@Composable
internal fun FilterPart.text(currency: String, tags: ImmutableList<Tag>): String = when (this) {
    is FilterPart.OfType -> stringResource(
        when (type) {
            TransactionType.INCOME -> R.string.income
            TransactionType.EXPENSE -> R.string.expenses
            TransactionType.TRANSFER -> R.string.transfer
        }
    )

    is FilterPart.InCategory -> category.name.value
    is FilterPart.InAccount -> account.name
    is FilterPart.MinAmount -> "${stringResource(R.string.filter_min_amount)} ${amount.format(currency)}"
    is FilterPart.MaxAmount -> "${stringResource(R.string.filter_max_amount)} ${amount.format(currency)}"
    is FilterPart.Keyword -> if (excluded) stringResource(R.string.filter_without, text) else text
    is FilterPart.Tagged -> {
        val name = tags.find { it.id == tag }?.name?.value ?: stringResource(R.string.deleted)
        if (excluded) stringResource(R.string.filter_without, "#$name") else "#$name"
    }

    FilterPart.CountedTransfers -> stringResource(R.string.filter_count_transfers)
}

/** Only what has an icon of its own shows one. */
internal fun FilterPart.icon(tint: Color): (@Composable () -> Unit)? {
    val (name, default) = when (this) {
        is FilterPart.InCategory -> category.icon?.id to R.drawable.ic_custom_category
        is FilterPart.InAccount -> account.icon to R.drawable.ic_custom_account
        else -> return null
    }
    return {
        ItemIconSDefaultIcon(
            modifier = Modifier.size(20.dp),
            iconName = name,
            defaultIcon = default,
            tint = tint
        )
    }
}
