package com.ivy.reports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.data.model.Tag
import com.ivy.data.model.TagId
import com.ivy.design.api.LocalTimeConverter
import com.ivy.design.api.LocalTimeFormatter
import com.ivy.design.api.LocalTimeProvider
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.ivyWalletCtx
import com.ivy.legacy.utils.format
import com.ivy.ui.R

private data class ActiveFilter(val label: String, val without: ReportFilter)

/** The period, and a chip for each part of the filter that hides something. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ActiveFilters(
    filter: ReportFilter,
    accounts: List<Account>,
    categories: List<Category>,
    allTags: List<Tag>,
    onPeriodClick: () -> Unit,
    onSetFilter: (ReportFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    val active = activeFilters(filter, accounts, categories, allTags)
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        filter.period?.let { period ->
            item {
                FilledTonalButton(
                    onClick = onPeriodClick,
                    shapes = ButtonDefaults.shapes(),
                    contentPadding = ButtonDefaults.ButtonWithIconContentPadding
                ) {
                    Icon(
                        modifier = Modifier.size(ButtonDefaults.IconSize),
                        painter = painterResource(R.drawable.ic_calendar),
                        contentDescription = null
                    )
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text(periodText(period))
                }
            }
        }
        items(active) { item ->
            InputChip(
                selected = true,
                onClick = { onSetFilter(item.without) },
                label = {
                    Text(
                        modifier = Modifier.widthIn(max = 200.dp),
                        text = item.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                trailingIcon = {
                    Icon(
                        modifier = Modifier.size(InputChipDefaults.IconSize),
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.remove)
                    )
                }
            )
        }
    }
}

@Composable
internal fun periodText(period: TimePeriod): String = period.toDisplayLong(
    startDateOfMonth = ivyWalletCtx().startDayOfMonth,
    timeProvider = LocalTimeProvider.current,
    timeConverter = LocalTimeConverter.current,
    timeFormatter = LocalTimeFormatter.current,
)

internal val TypeLabels = listOf(
    TransactionType.INCOME to R.string.income,
    TransactionType.EXPENSE to R.string.expenses,
    TransactionType.TRANSFER to R.string.account_transfers,
)

@Composable
private fun activeFilters(
    filter: ReportFilter,
    accounts: List<Account>,
    categories: List<Category>,
    allTags: List<Tag>
): List<ActiveFilter> {
    val excludes = stringResource(R.string.excludes)
    val tagName = { id: TagId -> allTags.find { it.id == id }?.name?.value.orEmpty() }
    return buildList {
        if (filter.trnTypes.size < TypeLabels.size) {
            val names = TypeLabels.filter { (type, _) -> type in filter.trnTypes }
                .map { (_, label) -> stringResource(label) }
            add(
                ActiveFilter(
                    label = names.joinToString(),
                    without = filter.copy(trnTypes = TypeLabels.map { (type, _) -> type })
                )
            )
        }
        val accountIds = filter.accounts.map { it.id }.toSet()
        if (accounts.any { it.id !in accountIds }) {
            add(
                ActiveFilter(
                    label = filter.accounts.singleOrNull()?.name
                        ?: stringResource(R.string.accounts_number, filter.accounts.size),
                    without = filter.copy(accounts = accounts)
                )
            )
        }
        val categoryIds = filter.categories.map { it.id }.toSet()
        if (categories.any { it.id !in categoryIds }) {
            add(
                ActiveFilter(
                    label = filter.categories.singleOrNull()?.name?.value
                        ?: stringResource(R.string.categories_number, filter.categories.size),
                    without = filter.copy(categories = categories)
                )
            )
        }
        filter.minAmount?.let {
            add(
                ActiveFilter(
                    label = stringResource(R.string.from_date, amountText(it, filter.currency)),
                    without = filter.copy(minAmount = null)
                )
            )
        }
        filter.maxAmount?.let {
            add(
                ActiveFilter(
                    label = stringResource(R.string.to_date, amountText(it, filter.currency)),
                    without = filter.copy(maxAmount = null)
                )
            )
        }
        filter.includeKeywords.forEach {
            add(ActiveFilter(it, filter.copy(includeKeywords = filter.includeKeywords - it)))
        }
        filter.excludeKeywords.forEach {
            add(
                ActiveFilter(
                    label = "$excludes: $it",
                    without = filter.copy(excludeKeywords = filter.excludeKeywords - it)
                )
            )
        }
        filter.includedTags.forEach {
            add(
                ActiveFilter(
                    label = "#${tagName(it)}",
                    without = filter.copy(includedTags = filter.includedTags - it)
                )
            )
        }
        filter.excludedTags.forEach {
            add(
                ActiveFilter(
                    label = "$excludes: #${tagName(it)}",
                    without = filter.copy(excludedTags = filter.excludedTags - it)
                )
            )
        }
    }
}

internal fun amountText(amount: Double, currency: String): String =
    "${amount.format(currency)} $currency"
