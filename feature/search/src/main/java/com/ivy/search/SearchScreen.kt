package com.ivy.search

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ivy.base.model.TransactionType
import com.ivy.legacy.ui.kit.rememberTxMenu
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.SearchScreen
import com.ivy.navigation.isPaneSelected
import com.ivy.navigation.navigation
import com.ivy.navigation.screenScopedViewModel
import com.ivy.ui.R
import com.ivy.ui.kit.Kit
import com.ivy.ui.kit.KitSign
import com.ivy.ui.kit.KitSize
import com.ivy.ui.kit.component.DayHeader
import com.ivy.ui.kit.component.KitPill
import com.ivy.ui.kit.component.KitPillSize
import com.ivy.ui.kit.component.KitRow
import com.ivy.ui.kit.component.PlainTile
import com.ivy.ui.kit.component.kitPressRow
import com.ivy.ui.kit.component.txDays
import com.ivy.ui.kit.frame.BarIcon
import com.ivy.ui.kit.frame.HoldAction
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.KitToast
import com.ivy.ui.kit.frame.LocalKitOverlay
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.frame.rememberKitScroll
import com.ivy.ui.kit.frame.spokenMoney
import com.ivy.ui.kit.input.SearchField
import com.ivy.ui.kit.model.TxUi
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Month
import java.time.format.TextStyle

private val BarStart = 8.dp
private val ContentTop = 12.dp
private val FirstDayTop = 18.dp
private val ChipGap = 8.dp
private val RecentHeight = 54.dp
private val HeaderTop = 30.dp
private val HeaderBottom = 6.dp
private val NotFoundTop = 64.dp
private val NotFoundBottom = 36.dp
private val MoreTop = 16.dp

/** Scrolled further than this, the keyboard closes. */
private val KeyboardAway = 8.dp

/** The count is said once the typing has stopped. */
private const val SayAfter = 700L

/** 14 on a line of 1,43. */
private const val CountLine = 1.43f

/** The field of Cari is tighter than the one in sheets, as drawn. */
private const val PlaceholderSpacing = -.02f

/** What the page does, apart from typing. */
data class SearchActions(
    val onBack: () -> Unit,
    /** A chip, a row of "Terakhir", the search key, a tap on a transaction: [query] goes into the history. */
    val onRemember: (query: String) -> Unit,
    val onForget: () -> Unit,
    val onMore: () -> Unit,
    val onOpen: (TxUi) -> Unit,
    val onFirst: () -> Unit,
)

@Composable
fun SearchScreen(screen: SearchScreen) {
    val viewModel: SearchViewModel = screenScopedViewModel()
    val state = viewModel.uiState()
    val nav = navigation()
    var query by rememberSaveable { mutableStateOf("") }

    val words = searchWords()
    LaunchedEffect(screen) { viewModel.onEvent(SearchEvent.Show(query, words)) }
    FailedToast(state.failures, onRetry = { viewModel.onEvent(SearchEvent.Retry) })

    SearchUi(
        query = query,
        state = state,
        onQuery = {
            query = it
            viewModel.onEvent(SearchEvent.Type(it))
        },
        actions = SearchActions(
            onBack = { nav.back() },
            onRemember = { viewModel.onEvent(SearchEvent.Remember(it)) },
            onForget = { viewModel.onEvent(SearchEvent.ForgetRecent) },
            onMore = { viewModel.onEvent(SearchEvent.ShowMore) },
            onOpen = { nav.navigateTo(EditTransactionScreen(initialTransactionId = it.id, type = it.type)) },
            onFirst = {
                nav.navigateTo(EditTransactionScreen(initialTransactionId = null, type = TransactionType.EXPENSE))
            },
        ),
        txMenu = rememberTxMenu(),
    )
}

@Composable
private fun searchWords(): SearchWords {
    val locale = kitLocale()
    return SearchWords(
        transfer = stringResource(R.string.k3_common_transfer),
        subscriptions = Month.entries
            .map { stringResource(R.string.k3_search_from_subscription, it.getDisplayName(TextStyle.FULL, locale)) }
            .toImmutableList(),
    )
}

@Composable
private fun FailedToast(failures: Int, onRetry: () -> Unit) {
    val overlay = LocalKitOverlay.current
    val failed = stringResource(R.string.k3_search_failed)
    val retry = stringResource(R.string.k3_common_retry)
    val again by rememberUpdatedState(onRetry)
    // A failure of an earlier visit is not told again
    var told by remember { mutableIntStateOf(failures) }
    LaunchedEffect(failures) {
        if (failures > told) overlay.show(KitToast(failed, action = retry, isError = true, onAction = { again() }))
        told = failures
    }
}

@Composable
fun SearchUi(
    query: String,
    state: SearchState,
    onQuery: (String) -> Unit,
    actions: SearchActions,
    modifier: Modifier = Modifier,
    scroll: LazyListState = rememberKitScroll(),
    txMenu: (TxUi) -> List<HoldAction> = { emptyList() },
) {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val field = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    CloseKeyboardOnScroll(scroll)

    // The keyboard opens for a new search, not when the user comes back from a detail
    var opened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!opened) field.requestFocus()
        opened = true
    }

    val type = { typed: String ->
        onQuery(typed)
        scope.launch { scroll.scrollToItem(0) }
        if (typed.isEmpty()) {
            field.requestFocus()
            keyboard?.show()
        }
    }
    val pick = { picked: String ->
        type(picked)
        actions.onRemember(picked)
        focus.clearFocus()
    }
    val found = state.result?.takeIf { query.isNotBlank() }

    KitPage(
        modifier = modifier,
        scroll = scroll,
        bar = {
            SearchBar(
                query = query,
                onQuery = type,
                onBack = actions.onBack,
                onSearch = {
                    actions.onRemember(query)
                    focus.clearFocus()
                },
                field = field,
            )
        },
    ) {
        when {
            state.isNewApp -> firstRow(actions.onFirst)
            found == null -> {
                chips(state.chips, pick)
                recent(state.recent, pick, actions.onForget)
            }
            found.count == 0 -> {
                notFound()
                val others = state.recent.filterNot { it.equals(query.trim(), ignoreCase = true) }
                recent(others.toImmutableList(), pick, actions.onForget)
            }
            else -> results(
                found = found,
                currency = state.baseCurrency,
                onOpen = {
                    actions.onRemember(query)
                    focus.clearFocus()
                    actions.onOpen(it)
                },
                onMore = actions.onMore,
                txMenu = txMenu,
            )
        }
    }
}

@Composable
private fun CloseKeyboardOnScroll(scroll: LazyListState) {
    val focus = LocalFocusManager.current
    val line = with(LocalDensity.current) { KeyboardAway.roundToPx() }
    LaunchedEffect(scroll, focus, line) {
        snapshotFlow {
            scroll.isScrollInProgress &&
                (scroll.firstVisibleItemIndex > 0 || scroll.firstVisibleItemScrollOffset > line)
        }.collect { isAway -> if (isAway) focus.clearFocus() }
    }
}

@Composable
private fun SearchBar(
    query: String,
    onQuery: (String) -> Unit,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    field: FocusRequester,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(KitSize.Bar)
            .padding(start = BarStart, end = KitSize.Side),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BarIcon(R.drawable.kit_left, stringResource(R.string.k3_common_back), onBack)
        SearchField(
            value = query,
            onChange = onQuery,
            placeholder = stringResource(R.string.k3_search_hint),
            modifier = Modifier
                .weight(1f)
                .focusRequester(field),
            hasIcon = false,
            spacing = PlaceholderSpacing,
            onSearch = onSearch,
        )
    }
}

private fun LazyListScope.firstRow(onFirst: () -> Unit) {
    item(key = "first") {
        KitRow(
            title = stringResource(R.string.k3_frame_first_transaction),
            tile = { PlainTile(R.drawable.kit_plus) },
            onClick = onFirst,
        )
    }
}

private fun LazyListScope.chips(names: ImmutableList<String>?, onPick: (String) -> Unit) {
    if (names == null) return
    item(key = "chips") {
        val group = stringResource(R.string.k3_common_category)
        val transfer = stringResource(R.string.k3_common_transfer)
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = ContentTop)
                .semantics {
                    isTraversalGroup = true
                    contentDescription = group
                },
            horizontalArrangement = Arrangement.spacedBy(ChipGap),
            verticalArrangement = Arrangement.spacedBy(ChipGap),
        ) {
            (names + transfer).forEach { name ->
                KitPill(text = name, onClick = { onPick(name) }, size = KitPillSize.Big)
            }
        }
    }
}

private fun LazyListScope.recent(queries: ImmutableList<String>, onPick: (String) -> Unit, onForget: () -> Unit) {
    if (queries.isEmpty()) return
    item(key = "recent") {
        // Not the end of DayHeader: there the title stands at the top of the pill
        Row(verticalAlignment = Alignment.CenterVertically) {
            DayHeader(
                title = stringResource(R.string.k3_search_recent),
                modifier = Modifier.weight(1f),
                top = HeaderTop,
                bottom = HeaderBottom,
                minHeight = KitSize.Pill,
            )
            KitPill(
                text = stringResource(R.string.k3_common_delete),
                onClick = onForget,
                modifier = Modifier.padding(top = HeaderTop, bottom = HeaderBottom),
            )
        }
    }
    queries.forEach { query ->
        item(key = "recent-$query") { RecentRow(query, onClick = { onPick(query) }) }
    }
}

@Composable
private fun RecentRow(query: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxWidth()
            .kitPressRow(interaction)
            .clickable(interaction, indication = null, role = Role.Button, onClick = onClick)
            .heightIn(min = RecentHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(R.drawable.kit_search),
            contentDescription = null,
            modifier = Modifier.size(KitSize.IconMid),
            colorFilter = ColorFilter.tint(Kit.colors.on2),
        )
        Spacer(Modifier.width(KitSize.RowGap))
        BasicText(query, style = Kit.type.body.copy(color = Kit.colors.on))
    }
}

private fun LazyListScope.notFound() {
    item(key = "not-found") {
        val text = stringResource(R.string.k3_common_not_found)
        val said = saidLater(text)
        BasicText(
            text = text,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = NotFoundTop, bottom = NotFoundBottom)
                .semantics {
                    heading()
                    liveRegion = LiveRegionMode.Polite
                    contentDescription = said
                },
            style = Kit.type.section.copy(color = Kit.colors.on, textAlign = TextAlign.Center),
        )
    }
}

private fun LazyListScope.results(
    found: SearchResult,
    currency: String,
    onOpen: (TxUi) -> Unit,
    onMore: () -> Unit,
    txMenu: (TxUi) -> List<HoldAction>,
) {
    item(key = "count") { Summary(found, currency) }
    txDays(
        days = found.days,
        onClick = onOpen,
        actions = { txMenu(it) },
        firstTop = FirstDayTop,
        words = found.words,
        note = { found.notes[it.id] },
        selected = { tx ->
            isPaneSelected { it is EditTransactionScreen && it.initialTransactionId == tx.id }
        },
    )
    if (found.hasMore) {
        item(key = "more") {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(top = MoreTop),
                contentAlignment = Alignment.Center,
            ) {
                KitPill(text = stringResource(R.string.k3_common_show_more), onClick = onMore)
            }
        }
    }
}

/** "83 transaksi" and what they are together. The sum goes to a second line when it does not fit. */
@Composable
private fun Summary(found: SearchResult, currency: String) {
    val count = pluralStringResource(R.plurals.k3_common_count_transactions, found.count, found.count)
    val total = money(
        value = found.total,
        currency = currency,
        sign = if (found.isTransfersOnly) KitSign.None else KitSign.Both,
        isIncome = !found.isTransfersOnly && found.total > 0,
    )
    val said = saidLater(count)
    val spoken = spokenMoney(total)
    val meta = Kit.type.meta
    val style = meta.copy(color = Kit.colors.on2, lineHeight = meta.fontSize * CountLine) // kit-ok: line of cari.md
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = ContentTop),
        horizontalArrangement = Arrangement.spacedBy(KitSize.RowGap),
    ) {
        BasicText(
            text = count,
            modifier = Modifier.semantics {
                liveRegion = LiveRegionMode.Polite
                contentDescription = said
            },
            style = style,
        )
        BasicText(
            text = total,
            modifier = Modifier
                .weight(1f)
                .semantics { contentDescription = spoken },
            style = style.copy(textAlign = TextAlign.End),
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** [text] once it has not changed for a while: TalkBack must not read it after every letter. */
@Composable
private fun saidLater(text: String): String {
    var said by remember { mutableStateOf("") }
    LaunchedEffect(text) {
        delay(SayAfter)
        said = text
    }
    return said
}
