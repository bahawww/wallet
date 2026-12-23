package com.ivy.search

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.node.Ref
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ivy.base.legacy.Theme
import com.ivy.base.legacy.Transaction
import com.ivy.base.model.TransactionType
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.data.AppBaseData
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.ui.component.listItemMotion
import com.ivy.legacy.ui.component.transaction.transactions
import com.ivy.legacy.utils.FocusOnStart
import com.ivy.navigation.SearchScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.component.EmptyState
import com.ivy.ui.rememberScrollPositionListState
import com.ivy.wallet.domain.data.TransactionHistoryDateDivider
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.drop

@Composable
fun SearchScreen(screen: SearchScreen) {
    val viewModel: SearchViewModel = screenScopedViewModel()
    val uiState = viewModel.uiState()

    // Leaving clears the query, and the closing screen must keep showing the results
    val nav = navigation()
    val shown = remember { Ref<SearchState>() }
    if (nav.currentScreen == screen) shown.value = uiState

    SearchUi(
        uiState = shown.value ?: uiState,
        onEvent = viewModel::onEvent
    )
}

@Composable
private fun SearchUi(
    uiState: SearchState,
    onEvent: (SearchEvent) -> Unit
) {
    val nav = navigation()
    // The view model outlives the screen, so leaving it has to clear the query for the next visit
    val leave = {
        onEvent(SearchEvent.Search(""))
        nav.back()
        Unit
    }
    // A screen that closes must not take the back press of the one below
    BackHandler(enabled = nav.currentScreen == SearchScreen, onBack = leave)

    val listState = rememberScrollPositionListState(key = "search")
    var shownTransactions by remember { mutableStateOf(uiState.transactions) }
    LaunchedEffect(uiState.transactions) {
        // Only new results start at the top. Coming back from a transaction keeps the place
        if (uiState.transactions != shownTransactions) {
            shownTransactions = uiState.transactions
            listState.scrollToItem(0)
        }
    }

    Scaffold(
        contentWindowInsets = ScaffoldDefaults.contentWindowInsets.union(WindowInsets.ime),
        topBar = {
            SearchField(
                initialQuery = uiState.searchQuery,
                onSearch = { onEvent(SearchEvent.Search(it)) },
                onBack = leave
            )
        }
    ) { innerPadding ->
        val emptyStateTitle = stringResource(R.string.no_transactions)
        val emptyStateText = stringResource(
            R.string.no_transactions_for_query,
            uiState.searchQuery.trim()
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = innerPadding
        ) {
            if (uiState.searchQuery.isBlank()) {
                item(key = "search_hint") {
                    Box(listItemMotion()) {
                        EmptyState(
                            icon = R.drawable.ic_search,
                            title = stringResource(R.string.search_transactions),
                            text = stringResource(R.string.search_transactions_hint)
                        )
                    }
                }
            } else {
                transactions(
                    baseData = AppBaseData(
                        baseCurrency = uiState.baseCurrency,
                        accounts = uiState.accounts,
                        categories = uiState.categories
                    ),
                    upcoming = null,
                    setUpcomingExpanded = { },
                    overdue = null,
                    setOverdueExpanded = { },
                    history = uiState.transactions,
                    onPayOrGet = { },
                    emptyStateTitle = emptyStateTitle,
                    emptyStateText = emptyStateText,
                    lastItemSpacer = 24.dp,
                    shouldShowAccountSpecificColorInTransactions = uiState.shouldShowAccountSpecificColorInTransactions
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SearchField(
    initialQuery: String,
    onSearch: (String) -> Unit,
    onBack: () -> Unit,
) {
    val query = rememberTextFieldState(initialQuery)
    val latestOnSearch by rememberUpdatedState(onSearch)
    LaunchedEffect(query) {
        // The first value is the one that the view model already has
        snapshotFlow { query.text.toString() }.drop(1).collect { latestOnSearch(it) }
    }

    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    // The keyboard would cover the results when the user comes back to them
    FocusOnStart(focusRequester, enabled = initialQuery.isEmpty())

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Surface(
            shape = SearchBarDefaults.inputFieldShape,
            color = MaterialTheme.colorScheme.surfaceContainerHighest
        ) {
            SearchBarDefaults.InputField(
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
                state = query,
                onSearch = { focusManager.clearFocus() },
                expanded = true,
                onExpandedChange = { },
                placeholder = {
                    Text(
                        text = stringResource(R.string.search_transactions),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    IconButton(onClick = onBack, shapes = IconButtonDefaults.shapes()) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                },
                trailingIcon = if (query.text.isNotEmpty()) {
                    {
                        IconButton(
                            onClick = {
                                query.clearText()
                                focusRequester.requestFocus()
                            },
                            shapes = IconButtonDefaults.shapes()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.clear_search)
                            )
                        }
                    }
                } else {
                    null
                }
            )
        }
    }
}

@Composable
private fun SearchPreviewContent(query: String, found: Boolean) {
    val account = Account(
        name = "Cash",
        color = MaterialTheme.colorScheme.tertiary.toArgb(),
        id = UUID(0L, 1L)
    )
    fun transaction(id: Long, date: String, amount: Long) = Transaction(
        id = UUID(1L, id),
        accountId = account.id,
        type = TransactionType.EXPENSE,
        amount = BigDecimal.valueOf(amount),
        title = "Weekly shopping",
        dateTime = Instant.parse(date)
    )
    SearchUi(
        uiState = SearchState(
            searchQuery = query,
            transactions = if (found) {
                persistentListOf(
                    TransactionHistoryDateDivider(LocalDate.of(2023, 1, 12), 0.0, 450_000.0),
                    transaction(1L, "2023-01-12T09:00:00Z", 450_000L),
                    TransactionHistoryDateDivider(LocalDate.of(2023, 1, 5), 0.0, 380_000.0),
                    transaction(2L, "2023-01-05T09:00:00Z", 380_000L),
                )
            } else {
                persistentListOf()
            },
            baseCurrency = "IDR",
            accounts = persistentListOf(account),
            categories = persistentListOf(),
            shouldShowAccountSpecificColorInTransactions = false
        ),
        onEvent = {}
    )
}

@Preview
@Composable
private fun PreviewStart(theme: Theme = Theme.LIGHT) {
    IvyWalletPreview(theme) { SearchPreviewContent(query = "", found = false) }
}

@Preview
@Composable
private fun PreviewResults(theme: Theme = Theme.LIGHT) {
    IvyWalletPreview(theme) { SearchPreviewContent(query = "shopping", found = true) }
}

@Preview
@Composable
private fun PreviewNoMatch(theme: Theme = Theme.LIGHT) {
    IvyWalletPreview(theme) { SearchPreviewContent(query = "netflix", found = false) }
}

/** For screenshot testing */
@Composable
fun SearchUiTest(isDark: Boolean) {
    PreviewStart(if (isDark) Theme.DARK else Theme.LIGHT)
}

/** For screenshot testing */
@Composable
fun SearchResultsUiTest(isDark: Boolean) {
    PreviewResults(if (isDark) Theme.DARK else Theme.LIGHT)
}

/** For screenshot testing */
@Composable
fun SearchNoMatchUiTest(isDark: Boolean) {
    PreviewNoMatch(if (isDark) Theme.DARK else Theme.LIGHT)
}
