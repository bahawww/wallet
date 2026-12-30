package com.ivy.reports

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ivy.legacy.ui.kit.toTimePeriod
import com.ivy.base.model.TransactionType
import com.ivy.navigation.EditTransactionScreen
import com.ivy.navigation.PaneDefault
import com.ivy.navigation.Screen
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.ui.kit.LocalInsightEnter
import com.ivy.ui.kit.insightEnter
import com.ivy.ui.kit.KitSign
import com.ivy.ui.kit.kitTween
import com.ivy.ui.kit.component.BigNumber
import com.ivy.ui.kit.component.BigPlace
import com.ivy.ui.kit.component.KitRow
import com.ivy.ui.kit.component.PlainTile
import com.ivy.ui.kit.filter.FilterChip
import com.ivy.ui.kit.filter.FilterChips
import com.ivy.ui.kit.filter.filterAmount
import com.ivy.ui.kit.filter.filterChips
import com.ivy.ui.kit.frame.BarIcon
import com.ivy.ui.kit.frame.HiddenDots
import com.ivy.ui.kit.frame.KitBar
import com.ivy.ui.kit.frame.KitPage
import com.ivy.ui.kit.frame.LocalAmountsHidden
import com.ivy.ui.kit.frame.LocalBaseCurrency
import com.ivy.ui.kit.frame.kitLocale
import com.ivy.ui.kit.frame.kitNow
import com.ivy.ui.kit.frame.money
import com.ivy.ui.kit.frame.rememberKitScroll
import com.ivy.ui.kit.input.periodName
import com.ivy.ui.kit.model.KitPeriod
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.first

private const val ShiftMillis = 420
private val UnderChips = 22.dp
private val UnderPaper = 36.dp

/** The text a number is as wide as while it loads. */
private const val LoadingNumber = "12.450.000"

/** Laporan, a page of the Insight tab. [pages] is the choice between Kategori, Tren and Laporan. */
@Composable
fun BoxWithConstraintsScope.ReportPage(pages: @Composable () -> Unit) {
    val viewModel: ReportViewModel = viewModel()
    val nav = navigation()
    val state = viewModel.uiState()
    val first = state.lines.filterIsInstance<ReportLine.Entry>().firstOrNull()?.row
    PaneDefault(
        screen = first?.screen(),
        emptyIcon = when {
            state.loading -> null
            first == null -> R.drawable.kit_bill
            else -> null
        },
    )
    ReportUi(
        state = state,
        pages = pages,
        onEvent = viewModel::onEvent,
        onOpen = { nav.navigateTo(it) },
    )
}

/** What the page shows of the applied filter. */
internal class ReportWords(
    val period: String,
    val chips: ImmutableList<FilterChip>,
    /** The chips with real amounts, for the PDF. */
    val pdfChips: ImmutableList<String>,
)

@Composable
fun ReportUi(
    state: ReportScreenState,
    pages: @Composable () -> Unit,
    onEvent: (ReportScreenEvent) -> Unit,
    onOpen: (Screen) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheets = remember { ReportSheetState() }
    // A tab change is still moving this page. The loaded report waits until that move ends.
    val enter = LocalInsightEnter.current
    var holdLoading by remember {
        mutableStateOf(state.loading && enter != null && enter.progress.value < 1f)
    }
    LaunchedEffect(enter) {
        if (!holdLoading || enter == null) return@LaunchedEffect
        snapshotFlow { enter.progress.value }.first { it >= 1f }
        holdLoading = false
    }
    val isFromTab = remember { enter != null && enter.progress.value < 1f }
    val shown = if (holdLoading) state.copy(loading = true) else state
    val words = reportWords(shown)
    val scroll = rememberKitScroll()
    ScrollToNewReceipt(shown.receipt, scroll)
    val turn = rememberPaperTurn(shown)
    val actions = PaperActions(
        onEvent = onEvent,
        onRow = { onOpen(it.screen()) },
        onSkipAll = { sheets.isSkippingAll = true },
    )
    val isNeverRecorded = !shown.hasTransactions && !shown.loading && !shown.failed

    BoxWithConstraints(modifier) {
        val width = maxWidth.value
        KitPage(
            bar = { ReportBar(shown, words.period, onEvent, sheets) },
            scroll = scroll,
        ) {
            item(key = "pages") { pages() }
            item(key = "number") {
                Box(Modifier.fillMaxWidth().insightEnter()) { ReportNumber(shown) }
            }
            if (words.chips.isNotEmpty() && !shown.failed && !shown.loading) {
                item(key = "chips") {
                    FilterChips(
                        words.chips,
                        { onEvent(ReportScreenEvent.OnRemoveChip(it.key)) },
                        Modifier.insightEnter(),
                    )
                }
            }
            item(key = "paper") {
                Box(
                    Modifier
                        .insightEnter()
                        // Chips that come or go move the printer, they don't make it jump
                        .animateItem(
                            fadeInSpec = null,
                            placementSpec = kitTween(ShiftMillis),
                            fadeOutSpec = null,
                        )
                        .padding(top = if (words.chips.isEmpty() || shown.failed) 0.dp else UnderChips)
                ) {
                    ReportPaper(shown, turn, width, words.chips.isNotEmpty(), actions, grows = isFromTab)
                }
            }
            if (isNeverRecorded) {
                item(key = "first") {
                    KitRow(
                        title = stringResource(R.string.k3_frame_first_transaction),
                        modifier = Modifier.insightEnter().padding(top = UnderPaper),
                        tile = { PlainTile(R.drawable.kit_plus) },
                        onClick = {
                            onOpen(EditTransactionScreen(initialTransactionId = null, type = TransactionType.EXPENSE))
                        },
                    )
                }
            }
        }
    }

    ReportSheets(state, words, onEvent, sheets, onOpen)
}

private fun ReportRow.screen(): Screen = EditTransactionScreen(
    initialTransactionId = id,
    type = when {
        isTransfer -> TransactionType.TRANSFER
        isIncome -> TransactionType.INCOME
        else -> TransactionType.EXPENSE
    },
)

@Composable
private fun reportWords(state: ReportScreenState): ReportWords {
    val resources = LocalContext.current.resources
    val locale = kitLocale()
    val isHidden = LocalAmountsHidden.current
    val currency = state.baseCurrency.ifEmpty { LocalBaseCurrency.current }
    val period = periodName(state.period, state.startDay, kitNow().toLocalDate(), locale)
    val filter = state.filter
        ?.toDraft(state.accounts, state.categories)
        ?.toTransactionFilter(range = null, unspecified = state.unspecified)
    fun chips(amount: (java.math.BigDecimal) -> String): List<FilterChip> = filter
        ?.let { filterChips(resources, it, state.choices, state.filter.countsTransfers, amount) }
        .orEmpty()
    val real = chips { filterAmount(it, currency, locale) }
    val shown = if (isHidden) chips { HiddenDots } else real
    return ReportWords(
        period = period,
        chips = shown.toImmutableList(),
        pdfChips = real.map { it.text }.toImmutableList(),
    )
}

/** A receipt of another filter or period is read from its top. */
@Composable
private fun ScrollToNewReceipt(receipt: Int, scroll: LazyListState) {
    var seen by rememberSaveable { mutableIntStateOf(receipt) }
    LaunchedEffect(receipt) {
        if (receipt != seen) {
            seen = receipt
            scroll.animateScrollToItem(0)
        }
    }
}

@Composable
private fun ReportBar(
    state: ReportScreenState,
    period: String,
    onEvent: (ReportScreenEvent) -> Unit,
    sheets: ReportSheetState,
) {
    val canUse = state.hasTransactions && !state.failed || state.loading
    val month = state.period as? KitPeriod.Month
    KitBar(
        title = period,
        left = {
            BarIcon(
                icon = R.drawable.kit_filter,
                description = stringResource(R.string.k3_common_filter),
                onClick = { onEvent(ReportScreenEvent.OnFilterSheetVisible(true)) },
                enabled = canUse,
            )
        },
        // Without Rp: the currency of the app
        mini = if (state.loading || state.failed) {
            null
        } else {
            money(state.total.amount, sign = state.total.sign(), isIncome = state.total.isIncome())
        },
        onTitle = { sheets.isPickingPeriod = true },
        onSwipeTitle = month?.let { shown ->
            fun(isNext: Boolean) {
                val next = KitPeriod.Month(shown.name.plusMonths(if (isNext) 1 else -1))
                onEvent(ReportScreenEvent.OnPeriod(next.toTimePeriod(state.startDay)))
            }
        },
        right = {
            BarIcon(
                icon = R.drawable.kit_export,
                description = stringResource(R.string.k3_common_export),
                onClick = { if (!state.loading) sheets.isExporting = true },
                enabled = canUse,
            )
        },
    )
}

@Composable
private fun ReportNumber(state: ReportScreenState) {
    val kind = if (state.failed) ReportTotal.Kind.Nothing else state.total.kind
    // Before the first entry it is the number of Pengeluaran, which is what gets recorded first
    val isNeverRecorded = !state.hasTransactions && !state.failed && !state.loading
    val label = if (isNeverRecorded && kind == ReportTotal.Kind.Nothing) {
        R.string.k3_common_expense
    } else {
        kind.label()
    }
    BigNumber(
        value = when {
            state.loading -> null
            state.failed -> 0.0
            else -> state.total.amount
        },
        label = stringResource(if (state.loading) R.string.k3_report_total else label),
        modifier = if (state.receipt > 0) {
            Modifier.semantics { liveRegion = LiveRegionMode.Polite }
        } else {
            Modifier
        },
        currency = state.baseCurrency.ifEmpty { LocalBaseCurrency.current },
        sign = if (state.failed) KitSign.None else state.total.sign(),
        isIncome = state.total.isIncome(),
        place = BigPlace.UnderSegment,
        loadingText = LoadingNumber,
        loadingWaits = LocalInsightEnter.current == null,
    )
}

/** Only a difference says which way it goes. */
internal fun ReportTotal.sign(): KitSign =
    if (kind == ReportTotal.Kind.Difference) KitSign.Both else KitSign.None

internal fun ReportTotal.isIncome(): Boolean = kind == ReportTotal.Kind.Income
