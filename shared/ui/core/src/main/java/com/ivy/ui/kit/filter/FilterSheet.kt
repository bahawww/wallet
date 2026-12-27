package com.ivy.ui.kit.filter

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import com.ivy.domain.money.TransactionFilter
import com.ivy.ui.kit.frame.KitLayer
import com.ivy.ui.kit.frame.KitLayerKind
import com.ivy.ui.kit.model.AccountUi
import com.ivy.ui.kit.model.CategoryUi
import com.ivy.ui.kit.model.FixedEntry
import com.ivy.ui.kit.model.KitEntry
import com.ivy.ui.kit.model.TagUi

/** The inner parts of [FilterSheet]. */
enum class FilterPage { All, Amount, Words, Tags }

/** What can be chosen, in the order of the user. The sheet adds "Tanpa kategori" at the end of [categories] itself. No [tags] = no row for them. */
@Immutable
class FilterChoices(
    val categories: List<CategoryUi>,
    val accounts: List<AccountUi>,
    val tags: List<TagUi> = emptyList(),
)

/**
 * The rows that only Laporan has. [period] = its name, [onPeriod] opens PeriodSheet in the place of this sheet. [from] and [to] = the two
 * amounts, `rememberKitEntry(draft id, value, currency, replaces = true)` of the page; the sheet presses them and writes each result through `onChange`.
 */
@Immutable
class ReportRows(
    val period: String,
    val onPeriod: () -> Unit,
    val countsTransfers: Boolean,
    val onCountsTransfers: (Boolean) -> Unit,
    val from: KitEntry = FixedEntry(),
    val to: KitEntry = FixedEntry(),
)

/**
 * [filter] = the draft, kept by the ViewModel: every change comes through [onChange], [onUse] applies it, [onDismiss] throws it away.
 * Its `range` is not used here. [report] null = Kategori and Tren: only categories and accounts.
 * [button] = "Lihat 28 transaksi", "Nggak ketemu" ([canUse] false) or "Pakai". [page] = open on an inner part, for a snapshot.
 */
@Composable
fun FilterSheet(
    filter: TransactionFilter,
    choices: FilterChoices,
    button: String,
    onChange: (TransactionFilter) -> Unit,
    onUse: () -> Unit,
    onDismiss: () -> Unit,
    canUse: Boolean = true,
    report: ReportRows? = null,
    page: FilterPage = FilterPage.All,
) {
    KitLayer(KitLayerKind.Sheet, onDismiss) { TODO("filter-export 1.") }
}

/** One chip below the number. [key] says to the ViewModel what goes when the chip is tapped. */
@Immutable
class FilterChip(val text: String, val key: Any)

/** Row 44 from edge to edge, 8 closer to the number, pills with an x. Empty = nothing. For Kategori, Tren and Laporan. */
@Composable
fun FilterChips(chips: List<FilterChip>, onRemove: (FilterChip) -> Unit, modifier: Modifier = Modifier) {
    TODO("filter-export 1.")
}

/** What feature/analysis gives to Kategori and to Tren. The sheets and the popup stay in feature/analysis. */
@Immutable
class InsightActions(
    val chips: List<FilterChip> = emptyList(),
    val onRemoveChip: (FilterChip) -> Unit = {},
    val onFilter: () -> Unit = {},
    val onExport: () -> Unit = {},
)
