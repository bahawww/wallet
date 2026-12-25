package com.ivy.search

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.node.Ref
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ivy.base.legacy.Theme
import com.ivy.base.legacy.Transaction
import com.ivy.base.model.TransactionType
import com.ivy.data.model.Category
import com.ivy.data.model.CategoryId
import com.ivy.data.model.primitive.ColorInt
import com.ivy.data.model.primitive.IconAsset
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.design.system.rowTitle
import com.ivy.legacy.IvyWalletPreview
import com.ivy.legacy.data.AppBaseData
import com.ivy.legacy.datamodel.Account
import com.ivy.legacy.ui.component.transaction.transactions
import com.ivy.legacy.utils.FocusOnStart
import com.ivy.navigation.SearchScreen
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.component.BackButton
import com.ivy.ui.component.SearchField
import com.ivy.ui.component.TopBar
import com.ivy.ui.component.isScrolledPast
import com.ivy.ui.motion.backdropSource
import com.ivy.ui.motion.rememberBackdrop
import com.ivy.ui.rememberScrollPositionListState
import com.ivy.wallet.domain.data.TransactionHistoryDateDivider
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import kotlinx.collections.immutable.persistentListOf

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

    val backdrop = rememberBackdrop()
    Scaffold(
        contentWindowInsets = ScaffoldDefaults.contentWindowInsets.union(WindowInsets.ime),
        topBar = {
            TopBar(backdrop = backdrop, isScrolled = listState.isScrolledPast(ScrimFrom)) {
                BackButton(onClick = leave)
                QueryField(
                    initialQuery = uiState.searchQuery,
                    onSearch = { onEvent(SearchEvent.Search(it)) }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .backdropSource(backdrop)
                .background(MaterialTheme.colorScheme.surface)
        ) {
            Results(uiState = uiState, listState = listState, innerPadding = innerPadding)
        }
    }
}

/** Nothing before the user types, the field says what to do. */
@Composable
private fun Results(
    uiState: SearchState,
    listState: LazyListState,
    innerPadding: PaddingValues
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        contentPadding = innerPadding
    ) {
        when {
            uiState.searchQuery.isBlank() -> Unit
            uiState.transactions.isEmpty() -> item(key = "no_matches") { NoMatches() }
            else -> transactions(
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
                showDetails = true,
                onPayOrGet = { },
                emptyStateText = "",
                lastItemSpacer = 24.dp,
                shouldShowAccountSpecificColorInTransactions = uiState.shouldShowAccountSpecificColorInTransactions
            )
        }
    }
}

@Composable
private fun NoMatches() {
    Text(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 28.dp, top = 72.dp, end = 28.dp)
            .semantics {
                heading()
                liveRegion = LiveRegionMode.Polite
            },
        text = stringResource(R.string.no_transactions),
        style = MaterialTheme.typography.rowTitle.copy(
            fontSize = 18.sp,
            lineHeight = 24.sp,
            fontWeight = FontWeight.SemiBold
        ),
        textAlign = TextAlign.Center
    )
}

/** Keeps the text itself, because the view model answers too late for a cursor. */
@Composable
private fun RowScope.QueryField(initialQuery: String, onSearch: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf(initialQuery) }
    val focusRequester = remember { FocusRequester() }
    // The keyboard would cover the results when the user comes back to them
    FocusOnStart(focusRequester, enabled = initialQuery.isEmpty())

    SearchField(
        modifier = Modifier
            .weight(1f)
            .focusRequester(focusRequester),
        query = query,
        placeholder = stringResource(R.string.search_transactions),
        onQueryChange = {
            query = it
            onSearch(it)
        }
    )
}

private val ScrimFrom = 24.dp

@Composable
private fun SearchPreviewContent(query: String, found: Boolean) {
    val account = Account(name = "GoPay", color = 0, icon = "account", id = UUID(0L, 1L))
    val category = Category(
        name = NotBlankTrimmedString.unsafe("Makan"),
        color = ColorInt(0),
        icon = IconAsset.unsafe("restaurant"),
        id = CategoryId(UUID(0L, 2L)),
        orderNum = 0.0
    )
    fun transaction(id: Long, title: String, date: String, amount: Long) = Transaction(
        id = UUID(1L, id),
        accountId = account.id,
        categoryId = category.id.value,
        type = TransactionType.EXPENSE,
        amount = BigDecimal.valueOf(amount),
        title = title,
        dateTime = Instant.parse(date)
    )
    SearchUi(
        uiState = SearchState(
            searchQuery = query,
            transactions = if (found) {
                persistentListOf(
                    TransactionHistoryDateDivider(LocalDate.of(2020, 12, 24), 0.0, 45_000.0),
                    transaction(1L, "Kopi Kenangan", "2020-12-24T05:00:00Z", 45_000L),
                    TransactionHistoryDateDivider(LocalDate.of(2020, 12, 21), 0.0, 77_000.0),
                    transaction(2L, "Kopi Tuku", "2020-12-21T09:00:00Z", 22_000L),
                    transaction(3L, "Kopi Kenangan", "2020-12-21T03:00:00Z", 55_000L),
                )
            } else {
                persistentListOf()
            },
            baseCurrency = "IDR",
            accounts = persistentListOf(account),
            categories = persistentListOf(category),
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
    IvyWalletPreview(theme) { SearchPreviewContent(query = "kopi", found = true) }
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
