package com.ivy.exchangerates

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.base.legacy.Theme
import com.ivy.exchangerates.component.RateItem
import com.ivy.exchangerates.data.RateUi
import com.ivy.exchangerates.modal.AddRateModal
import com.ivy.legacy.IvyWalletPreview
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.component.ActionChip
import com.ivy.ui.component.EmptyState
import com.ivy.ui.component.GroupTitle
import com.ivy.ui.component.GroupedListArrangement
import com.ivy.ui.component.SearchField
import com.ivy.ui.component.WalletScaffold
import com.ivy.wallet.ui.theme.modal.edit.AmountModal
import java.util.UUID
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Composable
fun BoxWithConstraintsScope.ExchangeRatesScreen() {
    val viewModel: ExchangeRatesViewModel = screenScopedViewModel()
    val state = viewModel.uiState()

    UI(
        state = state,
        onEvent = viewModel::onEvent,
    )
}

@Composable
private fun BoxWithConstraintsScope.UI(
    state: RatesState,
    onEvent: (RatesEvent) -> Unit,
) {
    val nav = navigation()
    var amountModalVisible by remember {
        mutableStateOf(false)
    }
    var rateToUpdate by remember {
        mutableStateOf<RateUi?>(null)
    }
    var amountModalId by remember {
        mutableStateOf(UUID.randomUUID())
    }
    var addRateModalVisible by remember {
        mutableStateOf(false)
    }
    val onRateClick = { rate: RateUi ->
        rateToUpdate = rate
        amountModalId = UUID.randomUUID()
        amountModalVisible = true
    }

    var query by rememberSaveable { mutableStateOf("") }

    WalletScaffold(
        title = stringResource(R.string.exchange_rates),
        onBack = { nav.back() },
        actions = {
            ActionChip(
                text = stringResource(R.string.add),
                icon = R.drawable.ic_add,
                onClick = { addRateModalVisible = true }
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            contentPadding = innerPadding + PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = GroupedListArrangement,
        ) {
            item(key = "search") {
                SearchField(
                    query = query,
                    placeholder = stringResource(R.string.search_currency),
                    onQueryChange = {
                        query = it
                        onEvent(RatesEvent.Search(it))
                    },
                )
            }
            val noRates = state.manual.isEmpty() && state.automatic.isEmpty()
            if (noRates && state.isLoading) return@LazyColumn
            if (noRates && query.isBlank()) {
                item(key = "empty") {
                    EmptyState(
                        icon = R.drawable.ic_currency,
                        title = stringResource(R.string.no_exchange_rates),
                        text = "",
                    )
                }
            } else if (noRates) {
                item(key = "no_match") {
                    EmptyState(
                        icon = R.drawable.ic_currency,
                        title = stringResource(R.string.no_matching_currency),
                        text = query,
                    )
                }
            } else {
                // A group without rates is left out
                rates(
                    title = R.string.manual,
                    rates = state.manual,
                    onDelete = { onEvent(RatesEvent.RemoveOverride(it)) },
                    onRateClick = onRateClick,
                )
                rates(
                    title = R.string.automatic,
                    rates = state.automatic,
                    onDelete = null,
                    onRateClick = onRateClick,
                )
            }
        }
    }

    AddRateModal(
        visible = addRateModalVisible,
        baseCurrency = state.baseCurrency,
        dismiss = {
            addRateModalVisible = false
        },
        onAdd = onEvent
    )

    AmountModal(
        id = amountModalId,
        visible = amountModalVisible,
        currency = "",
        initialAmount = rateToUpdate?.rate,
        dismiss = {
            amountModalVisible = false
        },
        decimalCountMax = 12,
        Header = {
            rateToUpdate?.let {
                Spacer(Modifier.height(24.dp))
                Text(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    text = "${it.from}-${it.to}",
                    style = MaterialTheme.typography.titleLarge.copy(
                        textAlign = TextAlign.Center,
                    ),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        },
        onAmountChanged = { newRate ->
            rateToUpdate?.let {
                onEvent(RatesEvent.UpdateRate(it, newRate))
            }
        }
    )
}

private fun LazyListScope.rates(
    @StringRes title: Int,
    rates: ImmutableList<RateUi>,
    onDelete: ((RateUi) -> Unit)?,
    onRateClick: (RateUi) -> Unit,
) {
    if (rates.isEmpty()) return
    item(key = "header_$title") {
        GroupTitle(stringResource(title))
    }
    itemsIndexed(
        items = rates,
        key = { _, rate -> "$title ${rate.from} ${rate.to}" }
    ) { index, rate ->
        RateItem(
            modifier = Modifier.animateItem(),
            index = index,
            count = rates.size,
            rate = rate,
            onDelete = onDelete?.let { { it(rate) } },
            onClick = { onRateClick(rate) }
        )
    }
}

@Preview
@Composable
private fun Preview(theme: Theme = Theme.LIGHT, empty: Boolean = false) {
    IvyWalletPreview(theme) {
        UI(
            state = RatesState(
                baseCurrency = "BGN",
                manual = if (empty) {
                    persistentListOf()
                } else {
                    persistentListOf(
                        RateUi("BGN", "USD", 0.5555),
                        RateUi("BGN", "BTC", 0.0000061234),
                    )
                },
                automatic = if (empty) {
                    persistentListOf()
                } else {
                    persistentListOf(
                        RateUi("BGN", "EUR", 0.51129),
                        RateUi("BGN", "GBP", 0.43012),
                        RateUi("BGN", "IDR", 9123456.5),
                        RateUi("BGN", "JPY", 84.21),
                    )
                }
            ),
            onEvent = {}
        )
    }
}

/** For screenshot testing */
@Composable
fun ExchangeRatesScreenUiTest(isDark: Boolean, empty: Boolean = false) {
    val theme = when (isDark) {
        true -> Theme.DARK
        false -> Theme.LIGHT
    }
    Preview(theme, empty)
}
