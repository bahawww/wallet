package com.ivy.wallet.ui.theme.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.legacy.IvyWalletComponentPreview
import com.ivy.legacy.ui.SearchInput
import com.ivy.ui.R
import com.ivy.ui.component.EmptyState
import com.ivy.ui.component.GroupTitle
import com.ivy.ui.component.GroupedListArrangement
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.component.groupedListItemColors
import com.ivy.wallet.domain.data.IvyCurrency

private val PopularCurrencies =
    listOf("USD", "EUR", "GBP", "JPY", "CNY", "INR", "IDR", "AUD", "CAD", "CHF")

@Suppress("ParameterNaming")
@Composable
fun CurrencyPicker(
    selected: IvyCurrency,
    onSelect: (IvyCurrency) -> Unit,
    modifier: Modifier = Modifier,
    rowColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
) {
    val cryptoLabel = stringResource(R.string.crypto)
    val popularLabel = stringResource(R.string.popular)
    val all = remember {
        IvyCurrency.getAvailable().sortedWith(compareBy({ it.isCrypto }, { it.code }))
    }
    // The currency that was selected first stays on top, so the list does not jump on a tap
    val popular = remember {
        (listOf(selected.code) + PopularCurrencies).distinct().mapNotNull(IvyCurrency::fromCode)
    }
    var search by remember { mutableStateOf(TextFieldValue("")) }
    val query = search.text.trim()
    val groups = remember(query, cryptoLabel, popularLabel) {
        all.filter { it.matches(query) }
            .groupBy { if (it.isCrypto) cryptoLabel else it.code.take(1) }
            .toList()
            .let { if (query.isEmpty()) listOf(popularLabel to popular) + it else it }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(query) {
        listState.scrollToItem(0)
    }

    Column(modifier = modifier) {
        SearchInput(
            searchQueryTextFieldValue = search,
            hint = stringResource(R.string.search_currency),
            focus = false,
            onSetSearchQueryTextField = { search = it }
        )

        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = GroupedListArrangement
        ) {
            if (groups.isEmpty()) {
                item {
                    EmptyState(
                        icon = R.drawable.ic_search,
                        title = stringResource(R.string.no_matches),
                        text = stringResource(R.string.no_matches_description)
                    )
                }
            }
            groups.forEach { (title, currencies) ->
                currencyGroup(
                    title = title,
                    currencies = currencies,
                    selected = selected,
                    rowColor = rowColor,
                    onSelect = onSelect
                )
            }
        }
    }
}

private fun IvyCurrency.matches(query: String): Boolean =
    code.startsWith(query, ignoreCase = true) || name.contains(query, ignoreCase = true)

private fun LazyListScope.currencyGroup(
    title: String,
    currencies: List<IvyCurrency>,
    selected: IvyCurrency,
    rowColor: Color,
    onSelect: (IvyCurrency) -> Unit
) {
    item(key = "title_$title") {
        GroupTitle(text = title)
    }
    itemsIndexed(currencies, key = { _, it -> "${title}_${it.code}" }) { index, currency ->
        CurrencyItem(
            index = index,
            count = currencies.size,
            currency = currency,
            selected = currency.code == selected.code,
            rowColor = rowColor,
            onClick = { onSelect(currency) }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CurrencyItem(
    index: Int,
    count: Int,
    currency: IvyCurrency,
    selected: Boolean,
    rowColor: Color,
    onClick: () -> Unit,
) {
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    GroupedListItem(
        modifier = Modifier.semantics {
            role = Role.RadioButton
            this.selected = selected
        },
        index = index,
        count = count,
        onClick = onClick,
        colors = groupedListItemColors(
            if (selected) MaterialTheme.colorScheme.primaryContainer else rowColor
        ),
        supporting = {
            Text(
                text = currency.name,
                color = if (selected) contentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        trailing = if (selected) {
            {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    tint = contentColor
                )
            }
        } else {
            null
        }
    ) {
        Text(
            text = currency.code,
            style = MaterialTheme.typography.bodyLargeEmphasized,
            color = contentColor
        )
    }
}

@Preview
@Composable
private fun Preview() {
    IvyWalletComponentPreview {
        CurrencyPicker(
            selected = IvyCurrency.getDefault(),
            onSelect = {}
        )
    }
}
